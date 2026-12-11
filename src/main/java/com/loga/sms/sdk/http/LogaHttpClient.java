package com.loga.sms.sdk.http;

import com.loga.sms.sdk.exception.LogaSmsException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import javax.net.ssl.SSLException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * @author Sékou Sallah Sow <sowsekou@hotmail.com>
 */
public final class LogaHttpClient {

    private static final Logger log = LoggerFactory.getLogger(LogaHttpClient.class);
    private static final int DEFAULT_CONNECT_TIMEOUT_MS = 10_000;
    private static final int DEFAULT_READ_TIMEOUT_MS = 30_000;
    private static final String USER_AGENT = "LogaSMS-Java-SDK/2.0";

    private static final String IDEMPOTENCY_KEY_HEADER = "Idempotency-Key";

    private final int connectTimeoutMs;
    private final int readTimeoutMs;
    private final RetryPolicy retryPolicy;

    public LogaHttpClient() {
        this(DEFAULT_CONNECT_TIMEOUT_MS, DEFAULT_READ_TIMEOUT_MS);
    }

    public LogaHttpClient(int connectTimeoutMs, int readTimeoutMs) {
        this(connectTimeoutMs, readTimeoutMs, RetryPolicy.defaults());
    }

    public LogaHttpClient(int connectTimeoutMs, int readTimeoutMs, RetryPolicy retryPolicy) {
        this.connectTimeoutMs = connectTimeoutMs;
        this.readTimeoutMs = readTimeoutMs;
        this.retryPolicy = retryPolicy == null ? RetryPolicy.none() : retryPolicy;
    }

    /**
     * Creates a client with the timeouts and retry settings of the given properties.
     */
    public static LogaHttpClient fromProperties(com.loga.sms.sdk.config.LogaSmsProperties properties) {
        RetryPolicy retryPolicy = new RetryPolicy(properties.getMaxRetries(), properties.getRetryBackoffMs(),
                RetryPolicy.DEFAULT_MAX_BACKOFF_MS);
        return new LogaHttpClient(properties.getConnectTimeoutMs(), properties.getReadTimeoutMs(), retryPolicy);
    }

    public RetryPolicy getRetryPolicy() {
        return retryPolicy;
    }

    /**
     * Sends a POST request with a JSON body. It is replayed on transient errors only when it carries an
     * {@code Idempotency-Key} header.
     */
    public HttpResponse postJson(String url, String jsonBody, Map<String, String> headers) {
        return postJson(url, jsonBody, headers, headers != null && headers.containsKey(IDEMPOTENCY_KEY_HEADER));
    }

    /**
     * Sends a POST request with a JSON body; {@code replaySafe} tells whether the server deduplicates it.
     */
    public HttpResponse postJson(String url, String jsonBody, Map<String, String> headers, boolean replaySafe) {
        return execute("POST", url, jsonBody, "application/json", headers, replaySafe);
    }

    /**
     * Sends a POST request with a form-urlencoded body (OAuth token requests, safe to replay).
     */
    public HttpResponse postForm(String url, String formBody, Map<String, String> headers) {
        return execute("POST", url, formBody, "application/x-www-form-urlencoded", headers, true);
    }

    /**
     * Sends a GET request.
     */
    public HttpResponse get(String url, Map<String, String> headers) {
        return execute("GET", url, null, null, headers, true);
    }

    private HttpResponse execute(String method, String url, String body, String contentType,
                                 Map<String, String> headers, boolean replaySafe) {
        int maxRetries = retryPolicy.getMaxRetries();
        for (int attempt = 1; ; attempt++) {
            int retry = attempt;
            try {
                HttpResponse response = executeOnce(method, url, body, contentType, headers);
                if (!replaySafe || attempt > maxRetries || !RetryPolicy.isRetryableStatus(response.getStatusCode())) {
                    return response;
                }
                long delay = retryPolicy.delayMs(retry, response.getHeader("Retry-After"));
                if (delay < 0) {
                    return response;
                }
                log.warn("HTTP {} {} returned {}, retry {}/{} in {} ms", method, url, response.getStatusCode(), retry, maxRetries, delay);
                sleep(delay);
            } catch (TransientFailure failure) {
                boolean retryable = failure.beforeSend || replaySafe;
                if (!retryable || attempt > maxRetries) {
                    log.error("HTTP {} {} failed: {}", method, url, failure.cause.getMessage());
                    throw new LogaSmsException("HTTP request failed: " + failure.cause.getMessage(), failure.cause);
                }
                long delay = retryPolicy.delayMs(retry, null);
                log.warn("HTTP {} {} failed ({}), retry {}/{} in {} ms", method, url, failure.cause.getMessage(), retry, maxRetries, delay);
                sleep(delay);
            }
        }
    }

    private HttpResponse executeOnce(String method, String url, String body, String contentType, Map<String, String> headers) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setRequestMethod(method);
            conn.setConnectTimeout(connectTimeoutMs);
            conn.setReadTimeout(readTimeoutMs);
            conn.setRequestProperty("User-Agent", USER_AGENT);
            conn.setRequestProperty("Accept", "application/json");

            if (headers != null) {
                for (Map.Entry<String, String> entry : headers.entrySet()) {
                    conn.setRequestProperty(entry.getKey(), entry.getValue());
                }
            }

            byte[] payload = null;
            if (body != null && !body.isEmpty()) {
                conn.setDoOutput(true);
                if (contentType != null) {
                    conn.setRequestProperty("Content-Type", contentType + "; charset=utf-8");
                }
                payload = body.getBytes(StandardCharsets.UTF_8);
                conn.setFixedLengthStreamingMode(payload.length);
            }

            try {
                conn.connect();
            } catch (SSLException e) {
                throw e;
            } catch (IOException e) {
                throw new TransientFailure(e, true);
            }

            if (payload != null) {
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(payload);
                    os.flush();
                }
            }

            int statusCode = conn.getResponseCode();
            InputStream stream = (statusCode >= 200 && statusCode < 300)
                    ? conn.getInputStream()
                    : conn.getErrorStream();

            String responseBody = readStream(stream);

            log.debug("HTTP {} {} → {} ({}B)", method, url, statusCode, responseBody != null ? responseBody.length() : 0);

            return new HttpResponse(statusCode, responseBody, responseHeaders(conn));

        } catch (SSLException e) {
            log.error("HTTP {} {} failed: {}", method, url, e.getMessage());
            throw new LogaSmsException("HTTP request failed: " + e.getMessage(), e);
        } catch (IOException e) {
            throw new TransientFailure(e, false);
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private static void sleep(long delayMs) {
        try {
            Thread.sleep(delayMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new LogaSmsException("HTTP retry interrupted", e);
        }
    }

    private static final class TransientFailure extends RuntimeException {
        private final IOException cause;
        private final boolean beforeSend;

        private TransientFailure(IOException cause, boolean beforeSend) {
            super(cause.getMessage(), cause, false, false);
            this.cause = cause;
            this.beforeSend = beforeSend;
        }
    }

    private static Map<String, String> responseHeaders(HttpURLConnection conn) {
        Map<String, String> headers = new TreeMap<String, String>(String.CASE_INSENSITIVE_ORDER);
        for (Map.Entry<String, List<String>> entry : conn.getHeaderFields().entrySet()) {
            if (entry.getKey() != null && entry.getValue() != null && !entry.getValue().isEmpty()) {
                headers.put(entry.getKey(), entry.getValue().get(0));
            }
        }
        return headers;
    }

    private static String readStream(InputStream stream) throws IOException {
        if (stream == null) {
            return "";
        }
        try (InputStream is = stream) {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream(1024);
            byte[] chunk = new byte[4096];
            int bytesRead;
            while ((bytesRead = is.read(chunk)) != -1) {
                buffer.write(chunk, 0, bytesRead);
            }
            return buffer.toString("UTF-8");
        }
    }

    /**
     * Simple value object for HTTP responses.
     */
    public static final class HttpResponse {
        private final int statusCode;
        private final String body;
        private final Map<String, String> headers;

        public HttpResponse(int statusCode, String body) {
            this(statusCode, body, Collections.<String, String>emptyMap());
        }

        public HttpResponse(int statusCode, String body, Map<String, String> headers) {
            this.statusCode = statusCode;
            this.body = body;
            Map<String, String> copy = new TreeMap<String, String>(String.CASE_INSENSITIVE_ORDER);
            copy.putAll(headers);
            this.headers = Collections.unmodifiableMap(copy);
        }

        public String getHeader(String name) {
            return headers.get(name);
        }

        public int getStatusCode() {
            return statusCode;
        }

        public String getBody() {
            return body;
        }

        public boolean isSuccessful() {
            return statusCode >= 200 && statusCode < 300;
        }
    }
}
