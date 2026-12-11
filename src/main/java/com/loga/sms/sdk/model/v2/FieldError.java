package com.loga.sms.sdk.model.v2;

/**
 * @author Sékou Sallah Sow <sowsekou@hotmail.com>
 */
public final class FieldError {

    private String field;
    private String message;

    public String getField() {
        return field;
    }

    public String getMessage() {
        return message;
    }

    @Override
    public String toString() {
        return field + ": " + message;
    }
}
