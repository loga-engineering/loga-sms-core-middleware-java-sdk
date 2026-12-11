package com.loga.sms.sdk.model.v2;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

/**
 * @author Sékou Sallah Sow <sowsekou@hotmail.com>
 */
public final class BatchMessage {

    private final String idempotencyKey;
    @JsonUnwrapped
    private final SendMessageRequest message;

    private BatchMessage(String idempotencyKey, SendMessageRequest message) {
        if (idempotencyKey == null || idempotencyKey.trim().isEmpty()) {
            throw new IllegalArgumentException("idempotencyKey cannot be null or empty");
        }
        if (message == null) {
            throw new IllegalArgumentException("message cannot be null");
        }
        this.idempotencyKey = idempotencyKey;
        this.message = message;
    }

    public static BatchMessage of(String idempotencyKey, SendMessageRequest message) {
        return new BatchMessage(idempotencyKey, message);
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public SendMessageRequest getMessage() {
        return message;
    }
}
