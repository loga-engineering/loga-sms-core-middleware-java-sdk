package com.loga.sms.sdk.model.v2;

import java.util.Collections;
import java.util.List;

/**
 * @author Sékou Sallah Sow <sowsekou@hotmail.com>
 */
public final class MessagePage {

    private List<Message> items;
    private int page;
    private int size;
    private long totalItems;
    private int totalPages;

    public List<Message> getItems() {
        return items == null ? Collections.<Message>emptyList() : Collections.unmodifiableList(items);
    }

    public int getPage() {
        return page;
    }

    public int getSize() {
        return size;
    }

    public long getTotalItems() {
        return totalItems;
    }

    public int getTotalPages() {
        return totalPages;
    }

    public boolean hasNext() {
        return page + 1 < totalPages;
    }
}
