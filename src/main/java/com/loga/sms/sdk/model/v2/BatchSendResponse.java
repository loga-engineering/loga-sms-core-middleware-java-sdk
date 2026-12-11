package com.loga.sms.sdk.model.v2;

import java.util.Collections;
import java.util.List;

/**
 * @author Sékou Sallah Sow <sowsekou@hotmail.com>
 */
public final class BatchSendResponse {

    private int accepted;
    private int rejected;
    private List<BatchItemResult> results;

    public int getAccepted() {
        return accepted;
    }

    public int getRejected() {
        return rejected;
    }

    public List<BatchItemResult> getResults() {
        return results == null ? Collections.<BatchItemResult>emptyList() : Collections.unmodifiableList(results);
    }
}
