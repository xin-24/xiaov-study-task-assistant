package com.example.xiaovtask.util;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AppExecutors {
    private final ExecutorService diskExecutor = Executors.newSingleThreadExecutor();
    private final ExecutorService networkExecutor = Executors.newFixedThreadPool(3);
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public void diskIO(Runnable runnable) {
        diskExecutor.execute(runnable);
    }

    public void networkIO(Runnable runnable) {
        networkExecutor.execute(runnable);
    }

    public void mainThread(Runnable runnable) {
        mainHandler.post(runnable);
    }
}
