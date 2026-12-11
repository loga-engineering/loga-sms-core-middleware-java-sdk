package com.loga.sms.sdk.webhook;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.loga.sms.sdk.exception.LogaSmsException;
import com.loga.sms.sdk.model.v2.WebhookEvent;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Map;

/**
 * @author Sékou Sallah Sow <sowsekou@hotmail.com>
 */
public final class LogaSmsWebhooks {

    public static final String SIGNATURE_HEADER = "Loga-Signature";
    public static final String TIMESTAMP_HEADER = "Loga-Timestamp";
    public static final String EVENT_ID_HEADER = "Loga-Event-Id";
    public static final long DEFAULT_TOLERANCE_SECONDS = 300L;

    private static final String SIGNATURE_PREFIX = "v1=";
    private static final String ALGORITHM = "HmacSHA256";
    private static final char[] HEX = "0123456789abcdef".toCharArray();
    private static final ObjectMapper MAPPER = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    private LogaSmsWebhooks() {
    }

    public static boolean verifyWebhookSignature(String rawBody, Map<String, String> headers, String apiKey) {
        return verifyWebhookSignature(rawBody, header(headers, SIGNATURE_HEADER), header(headers, TIMESTAMP_HEADER),
                apiKey, DEFAULT_TOLERANCE_SECONDS, System.currentTimeMillis() / 1000L);
    }

    public static boolean verifyWebhookSignature(String rawBody, String signature, String timestamp, String apiKey,
                                                 long toleranceSeconds, long nowEpochSeconds) {
        if (rawBody == null || signature == null || timestamp == null || apiKey == null || apiKey.isEmpty()) {
            return false;
        }
        long sentAt;
        try {
            sentAt = Long.parseLong(timestamp.trim());
        } catch (NumberFormatException e) {
            return false;
        }
        if (Math.abs(nowEpochSeconds - sentAt) > toleranceSeconds) {
            return false;
        }
        byte[] expected = sign(apiKey, sentAt, rawBody).getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expected, signature.trim().getBytes(StandardCharsets.UTF_8));
    }

    public static String sign(String apiKey, long timestamp, String rawBody) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(apiKey.getBytes(StandardCharsets.UTF_8), ALGORITHM));
            byte[] digest = mac.doFinal((timestamp + "." + rawBody).getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(SIGNATURE_PREFIX.length() + digest.length * 2).append(SIGNATURE_PREFIX);
            for (byte b : digest) {
                hex.append(HEX[(b >> 4) & 0xF]).append(HEX[b & 0xF]);
            }
            return hex.toString();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA256 is not available", e);
        }
    }

    public static WebhookEvent parseEvent(String rawBody) {
        try {
            return MAPPER.readValue(rawBody, WebhookEvent.class);
        } catch (IOException e) {
            throw new LogaSmsException("Invalid webhook payload: " + e.getMessage(), e);
        }
    }

    private static String header(Map<String, String> headers, String name) {
        if (headers == null) {
            return null;
        }
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            if (name.equalsIgnoreCase(entry.getKey())) {
                return entry.getValue();
            }
        }
        return null;
    }
}
