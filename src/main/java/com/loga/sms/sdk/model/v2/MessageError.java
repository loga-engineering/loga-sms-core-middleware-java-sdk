package com.loga.sms.sdk.model.v2;

/**
 * @author Sékou Sallah Sow <sowsekou@hotmail.com>
 */
public final class MessageError {

    private String code;
    private String message;
    private String providerCode;

    public String getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }

    public String getProviderCode() {
        return providerCode;
    }
}
