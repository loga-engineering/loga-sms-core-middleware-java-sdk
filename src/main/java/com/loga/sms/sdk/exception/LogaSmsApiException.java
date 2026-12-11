package com.loga.sms.sdk.exception;

import com.loga.sms.sdk.model.v2.ApiProblem;
import com.loga.sms.sdk.model.v2.FieldError;

import java.util.List;

/**
 * @author Sékou Sallah Sow <sowsekou@hotmail.com>
 */
public class LogaSmsApiException extends LogaSmsException {

    private final ApiProblem problem;
    private final Long retryAfterSeconds;

    public LogaSmsApiException(int statusCode, String responseBody, ApiProblem problem, Long retryAfterSeconds) {
        super(describe(statusCode, problem), statusCode, responseBody);
        this.problem = problem;
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public ApiProblem getProblem() {
        return problem;
    }

    public String getCode() {
        return problem.getCode();
    }

    public String getTitle() {
        return problem.getTitle();
    }

    public String getDetail() {
        return problem.getDetail();
    }

    public String getTraceId() {
        return problem.getTraceId();
    }

    public List<FieldError> getErrors() {
        return problem.getErrors();
    }

    public Long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }

    public boolean isRetryable() {
        int status = getStatusCode();
        return status == 429 || status >= 500 || "REQUEST_IN_PROGRESS".equals(getCode());
    }

    private static String describe(int statusCode, ApiProblem problem) {
        String detail = problem.getDetail() != null ? problem.getDetail() : problem.getTitle();
        return "HTTP " + statusCode + " " + problem.getCode() + (detail != null ? ": " + detail : "");
    }
}
