package com.jefz.yt;

import android.app.Application;
import android.os.Build;

import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;

/** Menyimpan log crash supaya bisa ditampilkan saat aplikasi dibuka lagi. */
public class JApp extends Application {
    @Override public void onCreate() {
        super.onCreate();
        Net.ctx = this;
        TrojanProxy.apply(this);
        final Thread.UncaughtExceptionHandler old = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            try {
                StringWriter sw = new StringWriter();
                e.printStackTrace(new PrintWriter(sw));
                String s = Build.MANUFACTURER + " " + Build.MODEL + " / Android " + Build.VERSION.RELEASE
                        + "\nThread: " + t.getName() + "\n\n" + sw;
                try (FileOutputStream o = new FileOutputStream(new File(getFilesDir(), "crash.txt"))) {
                    o.write(s.getBytes("UTF-8"));
                }
            } catch (Throwable ignored) { }
            if (old != null) old.uncaughtException(t, e);
        });
    }
}
