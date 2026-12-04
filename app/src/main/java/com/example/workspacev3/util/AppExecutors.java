package com.example.workspacev3.util;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import com.example.workspacev3.database.DatabaseHelper;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Process-wide database worker and main-thread dispatcher. Generated with assistance from OpenAI ChatGPT. */
public final class AppExecutors {
    private static final ExecutorService DATABASE = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static DatabaseHelper helper;
    private AppExecutors() { }
    public static void database(Runnable work) { DATABASE.execute(work); }
    public static void main(Runnable work) { MAIN.post(work); }
    public static synchronized DatabaseHelper helper(Context context) {
        if (helper == null) helper = new DatabaseHelper(context.getApplicationContext());
        return helper;
    }
}
