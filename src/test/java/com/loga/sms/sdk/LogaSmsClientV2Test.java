package com.loga.sms.sdk;

import com.loga.sms.sdk.exception.LogaSmsApiException;
import com.loga.sms.sdk.exception.LogaSmsException;
import com.loga.sms.sdk.model.SMSRequestStatus;
import com.loga.sms.sdk.model.SmsPriority;
import com.loga.sms.sdk.model.v2.BatchMessage;
import com.loga.sms.sdk.model.v2.BatchSendResponse;
import com.loga.sms.sdk.model.v2.Message;
import com.loga.sms.sdk.model.v2.MessagePage;
import com.loga.sms.sdk.model.v2.MessageSearch;
import com.loga.sms.sdk.model.v2.SendMessageRequest;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * @author Sékou Sallah Sow <sowsekou@hotmail.com>
 */
class LogaSmsClientV2Test {

    private static final String MESSAGE_JSON = "{\"messageId\":\"LOGA-SMS-20261207-101530-8F2A4C7E\",\"status\":\"QUEUED\","
            + "\"receiverAddress\":\"22370000000\",\"priority\":\"INSTANT\",\"clientReference\":\"ORDER-42\","
            + "\"metadata\":{\"orderId\":\"42\"},\"createdAt\":\"2026-12-07T10:15:30Z\",\"updatedAt\":\"2026-12-07T10:15:30Z\"}";

    private HttpServer server;
    private final List<Recorded> requests = Collections.synchronizedList(new ArrayList<Recorded>());
    private final Map<String, Responder> routes = new ConcurrentHashMap<String, Responder>();
    private final AtomicInteger tokens = new AtomicInteger();

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", this::handle);
        server.start();
        routes.put("POST /oauth/v2/token", (exchange, body) -> respond(exchange, 200,
                "{\"access_token\":\"token-" + tokens.incrementAndGet() + "\",\"token_type\":\"Bearer\",\"expires_in\":3600}", null));
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void sendMessageAuthenticatesWithBasicAndSendsIdempotencyKey() {
        routes.put("POST /api/smsmessaging/v2/messages", (exchange, body) -> respond(exchange, 202, MESSAGE_JSON, "true"));

        Message message = client().sendMessage(SendMessageRequest.builder("+22370000000", "Votre code est 482913")
                .priority(SmsPriority.INSTANT)
                .clientReference("ORDER-42")
                .metadata("orderId", "42")
                .build(), "key-1");

        Recorded token = requests.get(0);
        assertEquals("/oauth/v2/token", token.path);
        assertEquals("Basic " + Base64.getEncoder().encodeToString("client-1:s3cr%3At".getBytes(StandardCharsets.UTF_8)),
                token.headers.get("authorization"));
        assertEquals("grant_type=client_credentials", token.body);

        Recorded send = requests.get(1);
        assertEquals("Bearer token-1", send.headers.get("authorization"));
        assertEquals("api-key-1", send.headers.get("x-api-key"));
        assertEquals("key-1", send.headers.get("idempotency-key"));
        assertTrue(send.body.contains("\"receiverAddress\":\"+22370000000\""));
        assertTrue(send.body.contains("\"metadata\":{\"orderId\":\"42\"}"));
        assertTrue(send.body.contains("\"senderName\":\"LOGA\""));
        assertFalse(send.body.contains("callbackUrl"));

        assertEquals("LOGA-SMS-20261207-101530-8F2A4C7E", message.getMessageId());
        assertEquals(SMSRequestStatus.QUEUED, message.getStatus());
        assertEquals(Instant.parse("2026-12-07T10:15:30Z"), message.getCreatedAt());
        assertEquals("42", message.getMetadata().get("orderId"));
        assertTrue(message.isReplayed());
    }

    @Test
    void problemResponseBecomesTypedException() {
        routes.put("POST /api/smsmessaging/v2/messages", (exchange, body) -> {
            exchange.getResponseHeaders().add("Retry-After", "42");
            respondProblem(exchange, 429, "{\"type\":\"https://docs.sms.loga-apps.com/errors/rate-limit-exceeded\","
                    + "\"title\":\"Rate limit exceeded\",\"status\":429,\"detail\":\"Quota exhausted\","
                    + "\"code\":\"RATE_LIMIT_EXCEEDED\",\"traceId\":\"abc123\",\"errors\":[]}");
        });

        LogaSmsApiException error = assertThrows(LogaSmsApiException.class,
                () -> client().sendMessage(SendMessageRequest.builder("70000000", "Bonjour").build()));

        assertEquals(429, error.getStatusCode());
        assertEquals("RATE_LIMIT_EXCEEDED", error.getCode());
        assertEquals("abc123", error.getTraceId());
        assertEquals(Long.valueOf(42L), error.getRetryAfterSeconds());
        assertTrue(error.isRetryable());
    }

    @Test
    void insufficientBalanceExposesTheRejectedMessageId() {
        routes.put("POST /api/smsmessaging/v2/messages", (exchange, body) -> respondProblem(exchange, 402,
                "{\"title\":\"Insufficient prepaid balance\",\"status\":402,\"code\":\"INSUFFICIENT_BALANCE\","
                        + "\"messageId\":\"LOGA-SMS-1\",\"errors\":[{\"field\":\"x\",\"message\":\"y\"}]}"));

        LogaSmsApiException error = assertThrows(LogaSmsApiException.class,
                () -> client().sendMessage(SendMessageRequest.builder("70000000", "Bonjour").build()));

        assertEquals("LOGA-SMS-1", error.getProblem().getProperty("messageId"));
        assertEquals("x", error.getErrors().get(0).getField());
        assertFalse(error.isRetryable());
    }

    @Test
    void retriesOnceWithAFreshTokenAfter401() {
        AtomicInteger calls = new AtomicInteger();
        routes.put("GET /api/smsmessaging/v2/messages/LOGA-SMS-1", (exchange, body) -> {
            if (calls.incrementAndGet() == 1) {
                respondProblem(exchange, 401, "{\"status\":401,\"code\":\"UNAUTHENTICATED\"}");
            } else {
                respond(exchange, 200, MESSAGE_JSON, null);
            }
        });

        Message message = client().getMessage("LOGA-SMS-1");

        assertNotNull(message);
        assertEquals(2, tokens.get());
        assertEquals("Bearer token-2", requests.get(requests.size() - 1).headers.get("authorization"));
    }

    @Test
    void searchEncodesQueryParameters() {
        routes.put("GET /api/smsmessaging/v2/messages", (exchange, body) -> respond(exchange, 200,
                "{\"items\":[" + MESSAGE_JSON + "],\"page\":0,\"size\":20,\"totalItems\":21,\"totalPages\":2}", null));

        MessagePage page = client().searchMessages(MessageSearch.builder()
                .clientReference("ORDER 42/A")
                .status(SMSRequestStatus.SENT)
                .from(Instant.parse("2026-12-01T00:00:00Z"))
                .size(20)
                .build());

        assertEquals("clientReference=ORDER%2042%2FA&status=SENT&from=2026-12-01T00%3A00%3A00Z&size=20",
                requests.get(1).query);
        assertEquals(1, page.getItems().size());
        assertTrue(page.hasNext());
    }

    @Test
    void batchFlattensEachMessageWithItsIdempotencyKey() {
        routes.put("POST /api/smsmessaging/v2/messages/batch", (exchange, body) -> respond(exchange, 207,
                "{\"accepted\":1,\"rejected\":1,\"results\":[{\"index\":0,\"idempotencyKey\":\"k1\",\"httpStatus\":202,\"result\":"
                        + MESSAGE_JSON + "},{\"index\":1,\"idempotencyKey\":\"k2\",\"httpStatus\":429,"
                        + "\"problem\":{\"status\":429,\"code\":\"RATE_LIMIT_EXCEEDED\"}}]}", null));

        BatchSendResponse response = client().sendBatch(Arrays.asList(
                BatchMessage.of("k1", SendMessageRequest.builder("70000001", "Bonjour").build()),
                BatchMessage.of("k2", SendMessageRequest.builder("70000002", "Bonjour").build())));

        String sent = requests.get(1).body;
        assertTrue(sent.startsWith("{\"messages\":[{\"idempotencyKey\":\"k1\",\"receiverAddress\":\"70000001\""), sent);
        assertEquals(1, response.getAccepted());
        assertTrue(response.getResults().get(0).isAccepted());
        assertEquals("RATE_LIMIT_EXCEEDED", response.getResults().get(1).getProblem().getCode());
    }

    @Test
    void legacyTokenUrlKeepsTheV1FormParameters() {
        routes.put("POST /oauth/v1/token", (exchange, body) -> respond(exchange, 200,
                "{\"access_token\":\"legacy\",\"token_type\":\"Bearer\",\"expires_in\":3600}", null));
        routes.put("GET /api/smsmessaging/v1/status", (exchange, body) -> respond(exchange, 200,
                "{\"externalRefNo\":\"LOGA-SMS-1\",\"status\":\"SENT\"}", null));

        LogaSmsClient client = LogaSmsClient.builder()
                .tokenUrl(baseUrl() + "/oauth/v1/token")
                .clientId("client-1")
                .clientSecret("secret")
                .apiKey("api-key-1")
                .apiBaseUrl(baseUrl())
                .build();
        client.statusByKey("key with space");

        assertEquals("clientId=client-1&clientSecret=secret&grant_type=client_credentials", requests.get(0).body);
        assertEquals(null, requests.get(0).headers.get("authorization"));
        assertEquals("idempotencyKey=key%20with%20space", requests.get(1).query);
    }

    @Test
    void v1ErrorsStayGenericExceptions() {
        routes.put("POST /api/smsmessaging/v1/outbound/send", (exchange, body) -> respond(exchange, 403,
                "{\"error\":\"Insufficient scope: sms:send\"}", null));

        LogaSmsException error = assertThrows(LogaSmsException.class, () -> client().send("70000000", "Bonjour"));

        assertFalse(error instanceof LogaSmsApiException);
        assertEquals(403, error.getStatusCode());
        assertInstanceOf(LogaSmsException.class, error);
    }

    private LogaSmsClient client() {
        return LogaSmsClient.builder()
                .clientId("client-1")
                .clientSecret("s3cr:t")
                .apiKey("api-key-1")
                .apiBaseUrl(baseUrl())
                .tokenUrl(baseUrl() + "/oauth/v2/token")
                .defaultSenderName("LOGA")
                .build();
    }

    private String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    private void handle(HttpExchange exchange) throws IOException {
        String body = read(exchange.getRequestBody());
        Map<String, String> headers = new ConcurrentHashMap<String, String>();
        for (Map.Entry<String, List<String>> entry : exchange.getRequestHeaders().entrySet()) {
            headers.put(entry.getKey().toLowerCase(), entry.getValue().get(0));
        }
        requests.add(new Recorded(exchange.getRequestURI().getPath(), exchange.getRequestURI().getRawQuery(), headers, body));
        Responder responder = routes.get(exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath());
        if (responder == null) {
            respond(exchange, 404, "{}", null);
        } else {
            responder.respond(exchange, body);
        }
    }

    private static void respond(HttpExchange exchange, int status, String body, String replayed) throws IOException {
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        if (replayed != null) {
            exchange.getResponseHeaders().add("Idempotency-Replayed", replayed);
        }
        write(exchange, status, body);
    }

    private static void respondProblem(HttpExchange exchange, int status, String body) throws IOException {
        exchange.getResponseHeaders().add("Content-Type", "application/problem+json");
        write(exchange, status, body);
    }

    private static void write(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    private static String read(InputStream in) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] chunk = new byte[1024];
        int read;
        while ((read = in.read(chunk)) != -1) {
            buffer.write(chunk, 0, read);
        }
        return new String(buffer.toByteArray(), StandardCharsets.UTF_8);
    }

    private interface Responder {
        void respond(HttpExchange exchange, String body) throws IOException;
    }

    private static final class Recorded {
        final String path;
        final String query;
        final Map<String, String> headers;
        final String body;

        Recorded(String path, String query, Map<String, String> headers, String body) {
            this.path = path;
            this.query = query;
            this.headers = headers;
            this.body = body;
        }
    }
}
