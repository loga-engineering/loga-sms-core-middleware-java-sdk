package com.loga.sms.sdk.model.v2;

import com.loga.sms.sdk.model.SMSRequestStatus;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * @author Sékou Sallah Sow <sowsekou@hotmail.com>
 */
public final class MessageSearch {

    private final Map<String, String> parameters;

    private MessageSearch(Map<String, String> parameters) {
        this.parameters = parameters;
    }

    public static Builder builder() {
        return new Builder();
    }

    public String toQueryString() {
        StringBuilder query = new StringBuilder();
        for (Map.Entry<String, String> entry : parameters.entrySet()) {
            query.append(query.length() == 0 ? '?' : '&')
                    .append(entry.getKey())
                    .append('=')
                    .append(encode(entry.getValue()));
        }
        return query.toString();
    }

    private static String encode(String value) {
        try {
            return URLEncoder.encode(value, "UTF-8").replace("+", "%20");
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }

    public static final class Builder {

        private final Map<String, String> parameters = new LinkedHashMap<String, String>();

        private Builder() {
        }

        public Builder idempotencyKey(String idempotencyKey) {
            return put("idempotencyKey", idempotencyKey);
        }

        public Builder clientReference(String clientReference) {
            return put("clientReference", clientReference);
        }

        public Builder status(SMSRequestStatus status) {
            return put("status", status == null ? null : status.name());
        }

        public Builder receiverAddress(String receiverAddress) {
            return put("receiverAddress", receiverAddress);
        }

        public Builder from(Instant from) {
            return put("from", from == null ? null : from.toString());
        }

        public Builder until(Instant until) {
            return put("until", until == null ? null : until.toString());
        }

        public Builder page(int page) {
            return put("page", String.valueOf(page));
        }

        public Builder size(int size) {
            return put("size", String.valueOf(size));
        }

        public MessageSearch build() {
            return new MessageSearch(new LinkedHashMap<String, String>(parameters));
        }

        private Builder put(String name, String value) {
            if (value == null || value.isEmpty()) {
                parameters.remove(name);
            } else {
                parameters.put(name, value);
            }
            return this;
        }
    }
}
