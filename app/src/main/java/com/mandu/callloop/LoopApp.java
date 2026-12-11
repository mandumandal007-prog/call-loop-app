package com.mandu.callloop;

import android.app.Application;
import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;

/** Writes the full stack trace to files/crash.txt so the next launch can show it. */
public class LoopApp extends Application {

    public static final String CRASH_FILE = "crash.txt";

    @Override
    public void onCreate() {
        super.onCreate();
        try {
            final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
            Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
                @Override
                public void uncaughtException(Thread t, Throwable e) {
                    saveCrash(LoopApp.this, e);
                    if (prev != null) {
                        prev.uncaughtException(t, e);
                    }
                }
            });
        } catch (Throwable ignored) {
        }
    }

    public static void saveCrash(Context c, Throwable e) {
        if (c == null || e == null) {
            return;
        }
        try {
            StringWriter sw = new StringWriter();
            e.printStackTrace(new PrintWriter(sw));
            FileOutputStream fos = new FileOutputStream(new File(c.getFilesDir(), CRASH_FILE));
            fos.write(sw.toString().getBytes("UTF-8"));
            fos.close();
        } catch (Throwable ignored) {
        }
    }

    public static String readCrash(Context c) {
        if (c == null) {
            return null;
        }
        try {
            File f = new File(c.getFilesDir(), CRASH_FILE);
            if (!f.exists() || f.length() == 0) {
                return null;
            }
            FileInputStream in = new FileInputStream(f);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) {
                bos.write(buf, 0, n);
            }
            in.close();
            String s = new String(bos.toByteArray(), "UTF-8");
            return s.length() > 4000 ? s.substring(0, 4000) : s;
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static void clearCrash(Context c) {
        try {
            new File(c.getFilesDir(), CRASH_FILE).delete();
        } catch (Throwable ignored) {
        }
    }
}
