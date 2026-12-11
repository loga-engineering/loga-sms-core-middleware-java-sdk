package com.loga.sms.sdk.webhook;

import com.loga.sms.sdk.model.SMSRequestStatus;
import com.loga.sms.sdk.model.v2.WebhookEvent;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * @author Sékou Sallah Sow <sowsekou@hotmail.com>
 */
class LogaSmsWebhooksTest {

    private static final String BODY = "{\"eventId\":\"0b6f5f1e\",\"eventType\":\"sms.message.sent\",\"apiVersion\":\"2\","
            + "\"createdAt\":\"2026-12-07T10:15:35Z\",\"data\":{\"messageId\":\"LOGA-SMS-1\",\"status\":\"SENT\"}}";
    private static final String SIGNATURE = "v1=37849b192e2cc466d79ca4fc79bf3573ce3da7eb1ebcd2efde0fb04a3d0c5812";
    private static final long TIMESTAMP = 1765102530L;

    @Test
    void signatureMatchesTheServerAlgorithm() {
        assertEquals(SIGNATURE, LogaSmsWebhooks.sign("test-api-key", TIMESTAMP, BODY));
    }

    @Test
    void acceptsAValidSignatureWithCaseInsensitiveHeaders() {
        assertTrue(LogaSmsWebhooks.verifyWebhookSignature(BODY, SIGNATURE, String.valueOf(TIMESTAMP), "test-api-key", 300, TIMESTAMP + 10));

        Map<String, String> headers = new HashMap<String, String>();
        headers.put("loga-signature", SIGNATURE);
        headers.put("LOGA-TIMESTAMP", String.valueOf(System.currentTimeMillis() / 1000L));
        assertFalse(LogaSmsWebhooks.verifyWebhookSignature(BODY, headers, "test-api-key"));
    }

    @Test
    void rejectsTamperedBodyWrongKeyAndStaleTimestamp() {
        assertFalse(LogaSmsWebhooks.verifyWebhookSignature(BODY + " ", SIGNATURE, String.valueOf(TIMESTAMP), "test-api-key", 300, TIMESTAMP));
        assertFalse(LogaSmsWebhooks.verifyWebhookSignature(BODY, SIGNATURE, String.valueOf(TIMESTAMP), "other-key", 300, TIMESTAMP));
        assertFalse(LogaSmsWebhooks.verifyWebhookSignature(BODY, SIGNATURE, String.valueOf(TIMESTAMP), "test-api-key", 300, TIMESTAMP + 301));
        assertFalse(LogaSmsWebhooks.verifyWebhookSignature(BODY, SIGNATURE, "not-a-number", "test-api-key", 300, TIMESTAMP));
        assertFalse(LogaSmsWebhooks.verifyWebhookSignature(BODY, null, String.valueOf(TIMESTAMP), "test-api-key", 300, TIMESTAMP));
    }

    @Test
    void parsesTheEvent() {
        WebhookEvent event = LogaSmsWebhooks.parseEvent(BODY);

        assertEquals(WebhookEvent.MESSAGE_SENT, event.getEventType());
        assertEquals("LOGA-SMS-1", event.getData().getMessageId());
        assertEquals(SMSRequestStatus.SENT, event.getData().getStatus());
    }
}
