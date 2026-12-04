package com.touchgrass.app.async;

import java.util.ArrayList;
import java.util.List;

/**
 * Tasks owned by one screen. Call {@link #cancelAll()} from onDestroyView/onDestroy so late
 * results never touch a dead view.
 */
public final class TaskScope {

    private final List<Task> tasks = new ArrayList<>();

    public Task add(Task task) {
        tasks.add(task);
        return task;
    }

    public void cancelAll() {
        for (Task t : tasks) t.cancel();
        tasks.clear();
    }
}
