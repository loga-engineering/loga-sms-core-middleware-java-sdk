package com.loga.sms.sdk.model.v2;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;

/**
 * @author Sékou Sallah Sow <sowsekou@hotmail.com>
 */
public final class WebhookEvent {

    public static final String MESSAGE_SENT = "sms.message.sent";
    public static final String MESSAGE_FAILED = "sms.message.failed";
    public static final String MESSAGE_UPDATED = "sms.message.updated";

    private String eventId;
    private String eventType;
    private String apiVersion;
    @JsonProperty("createdAt")
    private String createdAt;
    private Message data;

    public String getEventId() {
        return eventId;
    }

    public String getEventType() {
        return eventType;
    }

    public String getApiVersion() {
        return apiVersion;
    }

    @JsonIgnore
    public Instant getCreatedAt() {
        return createdAt == null ? null : Instant.parse(createdAt);
    }

    public Message getData() {
        return data;
    }
}
