package com.touchgrass.app.async;

/** Handle for a running {@link Tasks#run} call. Cancelling stops the result from being delivered. */
public final class Task {

    private volatile boolean cancelled;

    public void cancel() {
        cancelled = true;
    }

    public boolean isCancelled() {
        return cancelled;
    }
}
