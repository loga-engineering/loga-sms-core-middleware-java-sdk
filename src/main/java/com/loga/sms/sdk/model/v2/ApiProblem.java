package com.loga.sms.sdk.model.v2;

import com.fasterxml.jackson.annotation.JsonAnySetter;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * @author Sékou Sallah Sow <sowsekou@hotmail.com>
 */
public final class ApiProblem {

    private String type;
    private String title;
    private Integer status;
    private String detail;
    private String instance;
    private String code;
    private String traceId;
    private List<FieldError> errors;
    private final Map<String, Object> properties = new LinkedHashMap<String, Object>();

    public String getType() {
        return type;
    }

    public String getTitle() {
        return title;
    }

    public Integer getStatus() {
        return status;
    }

    public String getDetail() {
        return detail;
    }

    public String getInstance() {
        return instance;
    }

    public String getCode() {
        return code;
    }

    public String getTraceId() {
        return traceId;
    }

    public List<FieldError> getErrors() {
        return errors == null ? Collections.<FieldError>emptyList() : Collections.unmodifiableList(errors);
    }

    public Map<String, Object> getProperties() {
        return Collections.unmodifiableMap(properties);
    }

    public Object getProperty(String name) {
        return properties.get(name);
    }

    @JsonAnySetter
    void setProperty(String name, Object value) {
        properties.put(name, value);
    }
}
