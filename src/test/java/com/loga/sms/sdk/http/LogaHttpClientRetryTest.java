package com.loga.sms.sdk.http;

import com.loga.sms.sdk.exception.LogaSmsException;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * @author Sékou Sallah Sow <sowsekou@hotmail.com>
 */
class LogaHttpClientRetryTest {

    private HttpServer server;

    @AfterEach
    void stop() {
        if (server != null) server.stop(0);
    }

    private String serve(int... statuses) throws IOException {
        AtomicInteger calls = new AtomicInteger();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            int index = Math.min(calls.getAndIncrement(), statuses.length - 1);
            byte[] body = ("{\"call\":" + calls.get() + "}").getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(statuses[index], body.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(body);
            }
        });
        server.start();
        return "http://127.0.0.1:" + server.getAddress().getPort() + "/";
    }

    private static int closedPort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }

    private static LogaHttpClient client(int maxRetries) {
        return new LogaHttpClient(1_000, 2_000, new RetryPolicy(maxRetries, 10, 20));
    }

    @Test
    void connectionRefusedIsRetriedThenReported() throws IOException {
        String url = "http://127.0.0.1:" + closedPort() + "/";
        long start = System.nanoTime();
        LogaSmsException error = assertThrows(LogaSmsException.class,
                () -> client(2).postJson(url, "{}", Collections.<String, String>emptyMap()));
        assertTrue(error.getMessage().startsWith("HTTP request failed"));
        assertTrue(System.nanoTime() - start >= 10_000_000L, "at least one backoff must have elapsed");
    }

    @Test
    void unavailableIsRetriedWhenReplaySafe() throws IOException {
        String url = serve(503, 502, 200);
        LogaHttpClient.HttpResponse response = client(2).get(url, null);
        assertEquals(200, response.getStatusCode());
        assertEquals("{\"call\":3}", response.getBody());
    }

    @Test
    void unavailableIsReturnedWhenNotReplaySafe() throws IOException {
        String url = serve(503, 200);
        LogaHttpClient.HttpResponse response = client(2).postJson(url, "{}", Collections.<String, String>emptyMap());
        assertEquals(503, response.getStatusCode());
    }

    @Test
    void sendWithIdempotencyKeyIsReplaySafe() throws IOException {
        String url = serve(504, 200);
        LogaHttpClient.HttpResponse response = client(2).postJson(url, "{}",
                Collections.singletonMap("Idempotency-Key", "k-1"));
        assertEquals(200, response.getStatusCode());
    }

    @Test
    void retriesStopAtTheConfiguredLimit() throws IOException {
        String url = serve(503, 503, 503, 200);
        assertEquals(503, client(2).get(url, null).getStatusCode());
    }

    @Test
    void zeroRetriesDisablesRetrying() throws IOException {
        String url = serve(503, 200);
        assertEquals(503, client(0).get(url, null).getStatusCode());
    }

    @Test
    void clientErrorsAreNeverRetried() throws IOException {
        String url = serve(400, 200);
        assertEquals(400, client(2).get(url, null).getStatusCode());
    }

    @Test
    void retryAfterBeyondTheLimitIsNotWaited() {
        RetryPolicy policy = RetryPolicy.defaults();
        assertEquals(-1, policy.delayMs(1, "60"));
        assertEquals(2_000, policy.delayMs(1, "2"));
        long delay = policy.delayMs(2, null);
        assertTrue(delay >= 500 && delay <= 1_000, "second retry waits between 0.5 s and 1 s, got " + delay);
    }
}
