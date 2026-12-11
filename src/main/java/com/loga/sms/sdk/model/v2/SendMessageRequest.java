package com.loga.sms.sdk.model.v2;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.loga.sms.sdk.model.SmsPriority;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * @author Sékou Sallah Sow <sowsekou@hotmail.com>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public final class SendMessageRequest {

    private final String receiverAddress;
    private final String message;
    private final String senderName;
    private final SmsPriority priority;
    private final String clientReference;
    private final Map<String, String> metadata;
    private final String callbackUrl;

    private SendMessageRequest(Builder builder) {
        this.receiverAddress = builder.receiverAddress;
        this.message = builder.message;
        this.senderName = builder.senderName;
        this.priority = builder.priority;
        this.clientReference = builder.clientReference;
        this.metadata = builder.metadata.isEmpty() ? null : Collections.unmodifiableMap(new LinkedHashMap<String, String>(builder.metadata));
        this.callbackUrl = builder.callbackUrl;
    }

    public static Builder builder(String receiverAddress, String message) {
        return new Builder(receiverAddress, message);
    }

    public Builder toBuilder() {
        Builder builder = new Builder(receiverAddress, message)
                .senderName(senderName)
                .priority(priority)
                .clientReference(clientReference)
                .callbackUrl(callbackUrl);
        if (metadata != null) {
            builder.metadata.putAll(metadata);
        }
        return builder;
    }

    public String getReceiverAddress() {
        return receiverAddress;
    }

    public String getMessage() {
        return message;
    }

    public String getSenderName() {
        return senderName;
    }

    public SmsPriority getPriority() {
        return priority;
    }

    public String getClientReference() {
        return clientReference;
    }

    public Map<String, String> getMetadata() {
        return metadata;
    }

    public String getCallbackUrl() {
        return callbackUrl;
    }

    public static final class Builder {

        private final String receiverAddress;
        private final String message;
        private final Map<String, String> metadata = new LinkedHashMap<String, String>();
        private String senderName;
        private SmsPriority priority;
        private String clientReference;
        private String callbackUrl;

        private Builder(String receiverAddress, String message) {
            if (receiverAddress == null || receiverAddress.trim().isEmpty()) {
                throw new IllegalArgumentException("receiverAddress cannot be null or empty");
            }
            if (message == null || message.trim().isEmpty()) {
                throw new IllegalArgumentException("message cannot be null or empty");
            }
            this.receiverAddress = receiverAddress;
            this.message = message;
        }

        public Builder senderName(String senderName) {
            this.senderName = senderName;
            return this;
        }

        public Builder priority(SmsPriority priority) {
            this.priority = priority;
            return this;
        }

        public Builder clientReference(String clientReference) {
            this.clientReference = clientReference;
            return this;
        }

        public Builder metadata(String key, String value) {
            this.metadata.put(key, value);
            return this;
        }

        public Builder metadata(Map<String, String> metadata) {
            this.metadata.putAll(metadata);
            return this;
        }

        public Builder callbackUrl(String callbackUrl) {
            this.callbackUrl = callbackUrl;
            return this;
        }

        public SendMessageRequest build() {
            return new SendMessageRequest(this);
        }
    }
}
