package com.loga.sms.sdk.model.v2;

/**
 * @author Sékou Sallah Sow <sowsekou@hotmail.com>
 */
public final class BatchItemResult {

    private int index;
    private String idempotencyKey;
    private int httpStatus;
    private Message result;
    private ApiProblem problem;

    public int getIndex() {
        return index;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public int getHttpStatus() {
        return httpStatus;
    }

    public Message getResult() {
        return result;
    }

    public ApiProblem getProblem() {
        return problem;
    }

    public boolean isAccepted() {
        return result != null && problem == null;
    }
}
