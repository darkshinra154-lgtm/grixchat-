package com.darkshinra.amdarkchat.utils;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class AppExecutors {
    private static volatile AppExecutors instance;
    private final ExecutorService diskIO;
    private final ExecutorService networkIO;
    private final Handler mainThread;

    private AppExecutors() {
        this.diskIO = Executors.newSingleThreadExecutor();
        this.networkIO = Executors.newFixedThreadPool(4);
        this.mainThread = new Handler(Looper.getMainLooper());
    }

    public static AppExecutors getInstance() {
        if (instance == null) {
            synchronized (AppExecutors.class) {
                if (instance == null) {
                    instance = new AppExecutors();
                }
            }
        }
        return instance;
    }

    public ExecutorService diskIO() {
        return diskIO;
    }

    public ExecutorService networkIO() {
        return networkIO;
    }

    public void postMain(Runnable runnable) {
        mainThread.post(runnable);
    }

    public void postMainDelayed(Runnable runnable, long delayMs) {
        mainThread.postDelayed(runnable, delayMs);
    }
}
