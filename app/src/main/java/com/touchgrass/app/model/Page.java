package com.touchgrass.app.model;

import java.util.List;

/** A page of results plus the server's total count for the same query. */
public final class Page<T> {

    private final List<T> items;
    private final int page;
    private final int pageSize;
    private final int total;

    public Page(List<T> items, int page, int pageSize, int total) {
        this.items = items;
        this.page = page;
        this.pageSize = pageSize;
        this.total = total;
    }

    public List<T> getItems() { return items; }
    public int getPage() { return page; }
    public int getPageSize() { return pageSize; }
    public int getTotal() { return total; }
}
