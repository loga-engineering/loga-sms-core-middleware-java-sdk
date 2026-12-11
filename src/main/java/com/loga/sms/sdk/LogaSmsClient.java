package com.loga.sms.sdk;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.loga.sms.sdk.config.LogaSmsProperties;
import com.loga.sms.sdk.exception.LogaSmsApiException;
import com.loga.sms.sdk.exception.LogaSmsException;
import com.loga.sms.sdk.http.LogaHttpClient;
import com.loga.sms.sdk.http.TokenManager;
import com.loga.sms.sdk.model.SMSSendRequest;
import com.loga.sms.sdk.model.SMSSendResponse;
import com.loga.sms.sdk.model.SmsPriority;
import com.loga.sms.sdk.model.SmsStatusResponse;
import com.loga.sms.sdk.model.v2.Account;
import com.loga.sms.sdk.model.v2.ApiProblem;
import com.loga.sms.sdk.model.v2.BatchMessage;
import com.loga.sms.sdk.model.v2.BatchSendResponse;
import com.loga.sms.sdk.model.v2.Message;
import com.loga.sms.sdk.model.v2.MessagePage;
import com.loga.sms.sdk.model.v2.MessageSearch;
import com.loga.sms.sdk.model.v2.SendMessageRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

/**
 * Official Java SDK client for the Loga SMS Core Middleware API.
 *
 * <h3>Usage with application.properties (Spring Boot / Quarkus / Micronaut):</h3>
 * <pre>{@code
 * LogaSmsClient client = LogaSmsClient.create();
 * SMSSendResponse response = client.send("+22370000000", "Hello from Loga!");
 * }</pre>
 *
 * <h3>Usage with explicit builder (plain Java):</h3>
 * <pre>{@code
 * LogaSmsClient client = LogaSmsClient.builder()
 *     .tokenUrl("https://api.sms.loga-apps.com/oauth/v1/token")
 *     .clientId("my-client-id")
 *     .clientSecret("my-secret")
 *     .apiKey("my-api-key")
 *     .apiBaseUrl("https://api.sms.loga-apps.com")
 *     .defaultSenderName("MyApp")
 *     .build();
 *
 * SMSSendResponse response = client.send("+22370000000", "Hello!");
 * }</pre>
 *
 * <p>This client is <strong>thread-safe</strong>. Create one instance and share it
 * across your application.</p>
 *
 * @author Loga Engineering
 */
public final class LogaSmsClient {

    private static final Logger log = LoggerFactory.getLogger(LogaSmsClient.class);
    private static final String SMS_SEND_PATH = "/api/smsmessaging/v1/outbound/send";
    private static final String SMS_STATUS_PATH = "/api/smsmessaging/v1/status";
    private static final String SMS_V2_PATH = "/api/smsmessaging/v2";
    private static final String IDEMPOTENCY_KEY_HEADER = "Idempotency-Key";
    private static final String IDEMPOTENCY_REPLAYED_HEADER = "Idempotency-Replayed";

    private final LogaSmsProperties properties;
    private final LogaHttpClient httpClient;
    private final TokenManager tokenManager;
    private final ObjectMapper objectMapper;

    private LogaSmsClient(LogaSmsProperties properties, LogaHttpClient httpClient) {
        this.properties = properties;
        this.httpClient = httpClient;
        this.objectMapper = new ObjectMapper()
                .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

        String tokenUrl = properties.getTokenUrl();
        if (tokenUrl == null || tokenUrl.trim().isEmpty()) {
            // Derive token URL from apiBaseUrl if not explicitly set
            tokenUrl = properties.getApiBaseUrl() + "/oauth/v2/token";
        }

        this.tokenManager = new TokenManager(
                tokenUrl,
                properties.getClientId(),
                properties.getClientSecret(),
                properties.getGrantType(),
                httpClient
        );
    }

    // ──────────────────────────────────────────────────────────────
    // Factory Methods
    // ──────────────────────────────────────────────────────────────

    /**
     * Creates a client by auto-loading configuration from {@code application.properties},
     * system properties, or environment variables.
     *
     * @return a ready-to-use {@link LogaSmsClient}
     * @throws IllegalArgumentException if required properties are missing
     */
    public static LogaSmsClient create() {
        LogaSmsProperties props = LogaSmsProperties.loadFromClasspath();
        props.validate();
        return new LogaSmsClient(props, LogaHttpClient.fromProperties(props));
    }

    /**
     * Creates a client from a pre-built {@link LogaSmsProperties} instance.
     * Useful for framework integrations (Spring Boot, Quarkus, etc.)
     * that bind properties from their own configuration system.
     *
     * @param properties a fully populated configuration
     * @return a ready-to-use {@link LogaSmsClient}
     * @throws IllegalArgumentException if required properties are missing
     */
    public static LogaSmsClient create(LogaSmsProperties properties) {
        properties.validate();
        return new LogaSmsClient(properties, LogaHttpClient.fromProperties(properties));
    }

    /**
     * Returns a new {@link Builder} for programmatic configuration.
     */
    public static Builder builder() {
        return new Builder();
    }

    // ──────────────────────────────────────────────────────────────
    // SMS Send Methods
    // ──────────────────────────────────────────────────────────────

    /**
     * Sends an SMS using the configured {@code default-sender-name} and {@code callback-url}.
     *
     * @param receiverAddress phone number in international format (e.g. "+22370000000")
     * @param message         the SMS body
     * @return the send response with external reference number and status
     * @throws LogaSmsException on any communication or authentication error
     */
    public SMSSendResponse send(String receiverAddress, String message) {
        return send(receiverAddress, message, SmsPriority.QUEUED);
    }

    /**
     * Sends an SMS using the configured {@code default-sender-name} and {@code callback-url}
     * with a specific priority.
     *
     * @param receiverAddress phone number in international format
     * @param message         the SMS body
     * @param priority        the delivery priority
     * @return the send response
     */
    public SMSSendResponse send(String receiverAddress, String message, SmsPriority priority) {
        return send(receiverAddress, message, properties.getDefaultSenderName(), properties.getCallbackUrl(), priority);
    }

    /**
     * Sends an SMS using the configured {@code default-sender-name} with a custom callback URL.
     *
     * @param receiverAddress phone number in international format
     * @param message         the SMS body
     * @param callbackUrl     the per-request callback URL
     * @return the send response
     */
    public SMSSendResponse sendWithCallback(String receiverAddress, String message, String callbackUrl) {
        return send(receiverAddress, message, properties.getDefaultSenderName(), callbackUrl, SmsPriority.QUEUED);
    }

    /**
     * Sends an SMS with a custom sender name, using the configured {@code callback-url}.
     *
     * @param receiverAddress phone number in international format
     * @param message         the SMS body
     * @param senderName      custom sender name for this message
     * @return the send response
     */
    public SMSSendResponse sendWithSenderName(String receiverAddress, String message, String senderName) {
        return send(receiverAddress, message, senderName, properties.getCallbackUrl(), SmsPriority.QUEUED);
    }

    /**
     * Full-control send: specify all parameters explicitly.
     *
     * @param receiverAddress phone number in international format
     * @param message         the SMS body
     * @param senderName      the sender name (may be null to use default)
     * @param callbackUrl     the callback URL (may be null to use default)
     * @param priority        the delivery priority
     * @return the send response
     * @throws LogaSmsException on any communication or authentication error
     */
    public SMSSendResponse send(String receiverAddress, String message, String senderName, String callbackUrl, SmsPriority priority) {
        return send(receiverAddress, message, senderName, callbackUrl, priority, null);
    }

    /**
     * Full-control send with an explicit idempotency key.
     * If idempotencyKey is null or empty, a random UUID is generated automatically.
     *
     * @param receiverAddress phone number in international format
     * @param message         the SMS body
     * @param senderName      the sender name (may be null to use default)
     * @param callbackUrl     the callback URL (may be null to use default)
     * @param priority        the delivery priority
     * @param idempotencyKey  a unique idempotency key (null/empty = auto-generated)
     * @return the send response
     * @throws LogaSmsException on any communication or authentication error
     */
    public SMSSendResponse send(String receiverAddress, String message, String senderName, String callbackUrl, SmsPriority priority, String idempotencyKey) {
        if (receiverAddress == null || receiverAddress.trim().isEmpty()) {
            throw new IllegalArgumentException("receiverAddress cannot be null or empty");
        }
        if (message == null || message.trim().isEmpty()) {
            throw new IllegalArgumentException("message cannot be null or empty");
        }
        if (priority == null) {
            priority = SmsPriority.QUEUED;
        }
        if (senderName == null || senderName.trim().isEmpty()) {
            senderName = properties.getDefaultSenderName();
        }
        if (callbackUrl == null || callbackUrl.trim().isEmpty()) {
            callbackUrl = properties.getCallbackUrl();
        }
        if (idempotencyKey == null || idempotencyKey.trim().isEmpty()) {
            idempotencyKey = UUID.randomUUID().toString();
        }

        SMSSendRequest request = new SMSSendRequest(receiverAddress, message, senderName, callbackUrl, priority);

        try {
            String jsonBody = objectMapper.writeValueAsString(request);
            String url = properties.getApiBaseUrl() + SMS_SEND_PATH;

            final String key = idempotencyKey;

            log.debug("Sending SMS via {} with Idempotency-Key: {}", url, key);

            LogaHttpClient.HttpResponse httpResponse = authorized(headers ->
                    httpClient.postJson(url, jsonBody, withHeader(headers, IDEMPOTENCY_KEY_HEADER, key)));

            if (!httpResponse.isSuccessful()) {
                throw failure("SMS send failed", httpResponse);
            }

            return objectMapper.readValue(httpResponse.getBody(), SMSSendResponse.class);

        } catch (LogaSmsException e) {
            throw e;
        } catch (Exception e) {
            throw new LogaSmsException("Failed to send SMS: " + e.getMessage(), e);
        }
    }

    /**
     * Sends an SMS with an explicit idempotency key, using defaults for sender and callback.
     *
     * @param receiverAddress phone number in international format
     * @param message         the SMS body
     * @param idempotencyKey  a unique idempotency key (null/empty = auto-generated)
     * @return the send response
     */
    public SMSSendResponse send(String receiverAddress, String message, String idempotencyKey) {
        return send(receiverAddress, message, properties.getDefaultSenderName(), properties.getCallbackUrl(), SmsPriority.QUEUED, idempotencyKey);
    }

    /**
     * Sends an SMS with an explicit idempotency key and priority.
     *
     * @param receiverAddress phone number in international format
     * @param message         the SMS body
     * @param priority        the delivery priority
     * @param idempotencyKey  a unique idempotency key (null/empty = auto-generated)
     * @return the send response
     */
    public SMSSendResponse send(String receiverAddress, String message, SmsPriority priority, String idempotencyKey) {
        return send(receiverAddress, message, properties.getDefaultSenderName(), properties.getCallbackUrl(), priority, idempotencyKey);
    }

    /**
     * Sends an SMS with a custom callback URL and explicit idempotency key.
     *
     * @param receiverAddress phone number in international format
     * @param message         the SMS body
     * @param callbackUrl     the per-request callback URL
     * @param idempotencyKey  a unique idempotency key (null/empty = auto-generated)
     * @return the send response
     */
    public SMSSendResponse sendWithCallback(String receiverAddress, String message, String callbackUrl, String idempotencyKey) {
        return send(receiverAddress, message, properties.getDefaultSenderName(), callbackUrl, SmsPriority.QUEUED, idempotencyKey);
    }

    /**
     * Sends an SMS with a custom sender name and explicit idempotency key.
     *
     * @param receiverAddress phone number in international format
     * @param message         the SMS body
     * @param senderName      custom sender name for this message
     * @param idempotencyKey  a unique idempotency key (null/empty = auto-generated)
     * @return the send response
     */
    public SMSSendResponse sendWithSenderName(String receiverAddress, String message, String senderName, String idempotencyKey) {
        return send(receiverAddress, message, senderName, properties.getCallbackUrl(), SmsPriority.QUEUED, idempotencyKey);
    }

    // ──────────────────────────────────────────────────────────────
    // SMS Status
    // ──────────────────────────────────────────────────────────────

    /**
     * Checks the delivery status of a previously submitted SMS.
     *
     * @param externalRefNo the external reference number returned by {@link #send}
     * @return the status response
     * @throws LogaSmsException on any communication or authentication error
     */
    public SmsStatusResponse status(String externalRefNo) {
        return status(externalRefNo, null);
    }

    public SmsStatusResponse statusByKey(String idempotencyKey) {
        return status(null, idempotencyKey);
    }

    public SmsStatusResponse status(String externalRefNo, String idempotencyKey) {
        if ((externalRefNo == null || externalRefNo.trim().isEmpty()) && (idempotencyKey == null || idempotencyKey.trim().isEmpty())) {
            throw new IllegalArgumentException("Either externalRefNo or idempotencyKey is required");
        }

        try {
            String query = externalRefNo != null && !externalRefNo.trim().isEmpty()
                    ? "?externalRefNo=" + encode(externalRefNo)
                    : "?idempotencyKey=" + encode(idempotencyKey);
            String url = properties.getApiBaseUrl() + SMS_STATUS_PATH + query;

            LogaHttpClient.HttpResponse httpResponse = authorized(headers -> httpClient.get(url, headers));

            if (!httpResponse.isSuccessful()) {
                throw failure("SMS status check failed", httpResponse);
            }

            return objectMapper.readValue(httpResponse.getBody(), SmsStatusResponse.class);

        } catch (LogaSmsException e) {
            throw e;
        } catch (Exception e) {
            throw new LogaSmsException("Failed to check SMS status: " + e.getMessage(), e);
        }
    }

    // ──────────────────────────────────────────────────────────────
    // API V2
    // ──────────────────────────────────────────────────────────────

    public Message sendMessage(SendMessageRequest request) {
        return sendMessage(request, null);
    }

    public Message sendMessage(SendMessageRequest request, String idempotencyKey) {
        if (request == null) {
            throw new IllegalArgumentException("request cannot be null");
        }
        String key = idempotencyKey == null || idempotencyKey.trim().isEmpty() ? UUID.randomUUID().toString() : idempotencyKey;
        String body = toJson(withDefaults(request));
        String url = properties.getApiBaseUrl() + SMS_V2_PATH + "/messages";
        LogaHttpClient.HttpResponse response = authorized(headers ->
                httpClient.postJson(url, body, withHeader(headers, IDEMPOTENCY_KEY_HEADER, key)));
        Message message = readV2(response, Message.class);
        message.setReplayed(Boolean.parseBoolean(response.getHeader(IDEMPOTENCY_REPLAYED_HEADER)));
        return message;
    }

    public BatchSendResponse sendBatch(List<BatchMessage> messages) {
        if (messages == null || messages.isEmpty()) {
            throw new IllegalArgumentException("messages cannot be null or empty");
        }
        Map<String, Object> payload = Collections.<String, Object>singletonMap("messages", messages);
        String body = toJson(payload);
        String url = properties.getApiBaseUrl() + SMS_V2_PATH + "/messages/batch";
        return readV2(authorized(headers -> httpClient.postJson(url, body, headers, true)), BatchSendResponse.class);
    }

    public Message getMessage(String messageId) {
        if (messageId == null || messageId.trim().isEmpty()) {
            throw new IllegalArgumentException("messageId cannot be null or empty");
        }
        String url = properties.getApiBaseUrl() + SMS_V2_PATH + "/messages/" + encode(messageId.trim());
        return readV2(authorized(headers -> httpClient.get(url, headers)), Message.class);
    }

    public MessagePage searchMessages(MessageSearch search) {
        String query = search == null ? "" : search.toQueryString();
        String url = properties.getApiBaseUrl() + SMS_V2_PATH + "/messages" + query;
        return readV2(authorized(headers -> httpClient.get(url, headers)), MessagePage.class);
    }

    public Account getAccount() {
        String url = properties.getApiBaseUrl() + SMS_V2_PATH + "/account";
        return readV2(authorized(headers -> httpClient.get(url, headers)), Account.class);
    }

    // ──────────────────────────────────────────────────────────────
    // Internal helpers
    // ──────────────────────────────────────────────────────────────

    private LogaHttpClient.HttpResponse authorized(Function<Map<String, String>, LogaHttpClient.HttpResponse> call) {
        LogaHttpClient.HttpResponse response = call.apply(buildAuthHeaders());
        if (response.getStatusCode() != 401) {
            return response;
        }
        log.info("Received 401, refreshing token and retrying once");
        tokenManager.invalidate();
        return call.apply(buildAuthHeaders());
    }

    private Map<String, String> buildAuthHeaders() {
        Map<String, String> headers = new HashMap<String, String>();
        headers.put("Authorization", "Bearer " + tokenManager.getAccessToken());
        headers.put("X-API-KEY", properties.getApiKey());
        return headers;
    }

    private static Map<String, String> withHeader(Map<String, String> headers, String name, String value) {
        headers.put(name, value);
        return headers;
    }

    private SendMessageRequest withDefaults(SendMessageRequest request) {
        boolean missingSender = request.getSenderName() == null && properties.getDefaultSenderName() != null;
        boolean missingCallback = request.getCallbackUrl() == null && properties.getCallbackUrl() != null;
        if (!missingSender && !missingCallback) {
            return request;
        }
        SendMessageRequest.Builder builder = request.toBuilder();
        if (missingSender) {
            builder.senderName(properties.getDefaultSenderName());
        }
        if (missingCallback) {
            builder.callbackUrl(properties.getCallbackUrl());
        }
        return builder.build();
    }

    private <T> T readV2(LogaHttpClient.HttpResponse response, Class<T> type) {
        if (!response.isSuccessful()) {
            throw failure("Loga SMS API call failed", response);
        }
        try {
            return objectMapper.readValue(response.getBody(), type);
        } catch (Exception e) {
            throw new LogaSmsException("Unreadable response from Loga SMS API: " + e.getMessage(), e);
        }
    }

    private LogaSmsException failure(String context, LogaHttpClient.HttpResponse response) {
        ApiProblem problem = problemOf(response.getBody());
        if (problem != null) {
            return new LogaSmsApiException(response.getStatusCode(), response.getBody(), problem, retryAfter(response));
        }
        return new LogaSmsException(context + " with HTTP " + response.getStatusCode() + ": " + response.getBody(),
                response.getStatusCode(), response.getBody());
    }

    private ApiProblem problemOf(String body) {
        if (body == null || body.isEmpty()) {
            return null;
        }
        try {
            JsonNode node = objectMapper.readTree(body);
            return node != null && node.hasNonNull("code") && node.hasNonNull("status")
                    ? objectMapper.treeToValue(node, ApiProblem.class)
                    : null;
        } catch (Exception e) {
            return null;
        }
    }

    private static Long retryAfter(LogaHttpClient.HttpResponse response) {
        String value = response.getHeader("Retry-After");
        if (value == null) {
            return null;
        }
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new LogaSmsException("Unable to serialize request: " + e.getMessage(), e);
        }
    }

    private static String encode(String value) {
        try {
            return URLEncoder.encode(value, "UTF-8").replace("+", "%20");
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }

    // ──────────────────────────────────────────────────────────────
    // Builder
    // ──────────────────────────────────────────────────────────────

    /**
     * Fluent builder for constructing a {@link LogaSmsClient} programmatically.
     */
    public static final class Builder {
        private String tokenUrl;
        private String grantType = "client_credentials";
        private String clientId;
        private String clientSecret;
        private String apiKey;
        private String apiBaseUrl;
        private String callbackUrl;
        private String defaultSenderName;
        private Integer connectTimeoutMs;
        private Integer readTimeoutMs;
        private Integer maxRetries;

        private Builder() {
        }

        public Builder tokenUrl(String tokenUrl) {
            this.tokenUrl = tokenUrl;
            return this;
        }

        public Builder grantType(String grantType) {
            this.grantType = grantType;
            return this;
        }

        public Builder clientId(String clientId) {
            this.clientId = clientId;
            return this;
        }

        public Builder clientSecret(String clientSecret) {
            this.clientSecret = clientSecret;
            return this;
        }

        public Builder apiKey(String apiKey) {
            this.apiKey = apiKey;
            return this;
        }

        public Builder apiBaseUrl(String apiBaseUrl) {
            this.apiBaseUrl = apiBaseUrl;
            return this;
        }

        public Builder callbackUrl(String callbackUrl) {
            this.callbackUrl = callbackUrl;
            return this;
        }

        public Builder defaultSenderName(String defaultSenderName) {
            this.defaultSenderName = defaultSenderName;
            return this;
        }

        public Builder connectTimeoutMs(int connectTimeoutMs) {
            this.connectTimeoutMs = connectTimeoutMs;
            return this;
        }

        public Builder readTimeoutMs(int readTimeoutMs) {
            this.readTimeoutMs = readTimeoutMs;
            return this;
        }

        /**
         * Number of retries on transient errors (connection refused or timed out, HTTP 502/503/504).
         * Default 2; 0 disables retries.
         */
        public Builder maxRetries(int maxRetries) {
            this.maxRetries = maxRetries;
            return this;
        }

        /**
         * Builds the client. Starts from classpath properties, then overlays
         * any values set on this builder.
         *
         * @return a ready-to-use {@link LogaSmsClient}
         * @throws IllegalArgumentException if required properties are missing
         */
        public LogaSmsClient build() {
            LogaSmsProperties props = LogaSmsProperties.loadFromClasspath();

            // Overlay builder values (explicit values win over classpath)
            if (tokenUrl != null) props.setTokenUrl(tokenUrl);
            if (grantType != null) props.setGrantType(grantType);
            if (clientId != null) props.setClientId(clientId);
            if (clientSecret != null) props.setClientSecret(clientSecret);
            if (apiKey != null) props.setApiKey(apiKey);
            if (apiBaseUrl != null) props.setApiBaseUrl(apiBaseUrl);
            if (callbackUrl != null) props.setCallbackUrl(callbackUrl);
            if (defaultSenderName != null) props.setDefaultSenderName(defaultSenderName);
            if (connectTimeoutMs != null) props.setConnectTimeoutMs(connectTimeoutMs);
            if (readTimeoutMs != null) props.setReadTimeoutMs(readTimeoutMs);
            if (maxRetries != null) props.setMaxRetries(maxRetries);

            props.validate();
            return new LogaSmsClient(props, LogaHttpClient.fromProperties(props));
        }
    }
}
