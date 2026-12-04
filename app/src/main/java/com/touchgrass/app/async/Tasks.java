package com.touchgrass.app.async;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.touchgrass.app.api.ApiException;

import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Runs blocking repository calls off the main thread and delivers the result on the main
 * thread, unless the returned {@link Task} was cancelled (e.g. the screen went away).
 */
public final class Tasks {

    public interface Work<T> {
        T run() throws ApiException;
    }

    public interface Callback<T> {
        void onSuccess(T value);

        void onError(ApiException error);
    }

    private static final String TAG = "Tasks";
    private static final AtomicInteger THREADS = new AtomicInteger();
    private static final ExecutorService DEFAULT_BACKGROUND = Executors.newFixedThreadPool(4, r -> {
        Thread t = new Thread(r, "touchgrass-io-" + THREADS.incrementAndGet());
        t.setDaemon(true);
        return t;
    });

    private static Executor background = DEFAULT_BACKGROUND;
    private static Executor main;

    private Tasks() { }

    /** Tests can run everything synchronously on the calling thread. */
    public static void setExecutorsForTests(Executor backgroundExecutor, Executor mainExecutor) {
        background = backgroundExecutor;
        main = mainExecutor;
    }

    private static Executor mainExecutor() {
        if (main == null) {
            Handler handler = new Handler(Looper.getMainLooper());
            main = handler::post;
        }
        return main;
    }

    public static <T> Task run(Work<T> work, Callback<T> callback) {
        Task task = new Task();
        background.execute(() -> {
            if (task.isCancelled()) return;
            T value = null;
            ApiException error = null;
            try {
                value = work.run();
            } catch (ApiException e) {
                error = e;
            } catch (RuntimeException e) {
                Log.e(TAG, "Unexpected error in background task", e);
                error = new ApiException(0, "INTERNAL", "Something went wrong.", null, null);
            }
            final T result = value;
            final ApiException failure = error;
            mainExecutor().execute(() -> {
                if (task.isCancelled()) return;
                if (failure != null) callback.onError(failure);
                else callback.onSuccess(result);
            });
        });
        return task;
    }
}
