package com.loga.sms.sdk.model.v2;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.loga.sms.sdk.model.SMSRequestStatus;
import com.loga.sms.sdk.model.SmsPriority;

import java.time.Instant;
import java.util.Collections;
import java.util.Map;

/**
 * @author Sékou Sallah Sow <sowsekou@hotmail.com>
 */
public final class Message {

    private String messageId;
    private SMSRequestStatus status;
    private String receiverAddress;
    private String senderName;
    private SmsPriority priority;
    private String route;
    private Integer segments;
    private String encoding;
    private String clientReference;
    private Map<String, String> metadata;
    private MessageError error;
    @JsonProperty("createdAt")
    private String createdAt;
    @JsonProperty("updatedAt")
    private String updatedAt;
    @JsonProperty("sentAt")
    private String sentAt;
    @JsonIgnore
    private boolean replayed;

    public String getMessageId() {
        return messageId;
    }

    public SMSRequestStatus getStatus() {
        return status;
    }

    public String getReceiverAddress() {
        return receiverAddress;
    }

    public String getSenderName() {
        return senderName;
    }

    public SmsPriority getPriority() {
        return priority;
    }

    public String getRoute() {
        return route;
    }

    public Integer getSegments() {
        return segments;
    }

    public String getEncoding() {
        return encoding;
    }

    public String getClientReference() {
        return clientReference;
    }

    public Map<String, String> getMetadata() {
        return metadata == null ? Collections.<String, String>emptyMap() : Collections.unmodifiableMap(metadata);
    }

    public MessageError getError() {
        return error;
    }

    @JsonIgnore
    public Instant getCreatedAt() {
        return instant(createdAt);
    }

    @JsonIgnore
    public Instant getUpdatedAt() {
        return instant(updatedAt);
    }

    @JsonIgnore
    public Instant getSentAt() {
        return instant(sentAt);
    }

    public boolean isReplayed() {
        return replayed;
    }

    @JsonIgnore
    public void setReplayed(boolean replayed) {
        this.replayed = replayed;
    }

    private static Instant instant(String value) {
        return value == null || value.isEmpty() ? null : Instant.parse(value);
    }
}
