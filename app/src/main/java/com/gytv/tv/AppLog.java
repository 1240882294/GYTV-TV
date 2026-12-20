package com.gytv.tv;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Build;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * TV 端本地运行日志（T2.4.9）：
 *  - 写入 files/logs/gytv.log，单文件上限 512KB，满后滚动为 gytv.log.1（只保留一份旧日志）
 *  - 记录启动信息、账号切换、首页/详情/搜索请求耗时、海报缓存命中/下载/失败、未捕获异常堆栈
 *  - 不记录密码、Cookie 原文；日志写入失败绝不影响正常功能
 */
final class AppLog {

    private static final String DIR_NAME = "logs";
    private static final String FILE_NAME = "gytv.log";
    private static final String BACKUP_NAME = "gytv.log.1";
    private static final long MAX_FILE_BYTES = 512L * 1024L;
    private static final int MAX_READ_CHARS = 40000;
    private static final int MAX_MESSAGE_CHARS = 900;
    private static final int MAX_STACK_CHARS = 1600;
    private static final Object LOCK = new Object();

    private static Context appContext;
    private static boolean started = false;

    private AppLog() {
    }

    static void init(Context context, String version) {
        if (context == null) {
            return;
        }
        final Context app = context.getApplicationContext();
        boolean first;
        synchronized (LOCK) {
            appContext = app;
            first = !started;
            started = true;
        }
        if (!first) {
            return;
        }
        installCrashHandler();
        i("App", "启动 " + (version == null ? "" : version)
                + " 设备=" + Build.MANUFACTURER + " " + Build.MODEL
                + " Android=" + Build.VERSION.RELEASE + "(API " + Build.VERSION.SDK_INT + ")");
    }

    static void i(String tag, String message) {
        write("I", tag, message, null);
    }

    static void w(String tag, String message) {
        write("W", tag, message, null);
    }

    static void e(String tag, String message) {
        write("E", tag, message, null);
    }

    static void e(String tag, String message, Throwable error) {
        write("E", tag, message, error);
    }

    private static void write(String level, String tag, String message, Throwable error) {
        synchronized (LOCK) {
            if (appContext == null) {
                return;
            }
            try {
                File dir = new File(appContext.getFilesDir(), DIR_NAME);
                if (!dir.exists()) {
                    dir.mkdirs();
                }
                File file = new File(dir, FILE_NAME);
                String time = new SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US)
                        .format(new Date(System.currentTimeMillis()));
                StringBuilder line = new StringBuilder(160);
                line.append(time).append(' ').append(level).append('/').append(tag == null ? "App" : tag)
                        .append('[').append(Thread.currentThread().getName()).append("] ")
                        .append(clean(message, MAX_MESSAGE_CHARS));
                if (error != null) {
                    line.append(" | ").append(stackTrace(error));
                }
                line.append('\n');
                byte[] data = line.toString().getBytes("UTF-8");
                if (file.exists() && file.length() + data.length > MAX_FILE_BYTES) {
                    File backup = new File(dir, BACKUP_NAME);
                    if (backup.exists()) {
                        backup.delete();
                    }
                    file.renameTo(backup);
                }
                FileOutputStream out = new FileOutputStream(file, true);
                try {
                    out.write(data);
                    out.flush();
                } finally {
                    try { out.close(); } catch (Exception ignored) { }
                }
            } catch (Throwable ignored) {
                // 日志失败不能影响业务
            }
        }
    }

    private static String clean(String value, int limit) {
        String s = value == null ? "" : value;
        s = s.replace('\r', ' ').replace('\n', ' ');
        if (s.length() > limit) {
            s = s.substring(0, limit) + "…";
        }
        return s;
    }

    private static String stackTrace(Throwable error) {
        try {
            java.io.StringWriter sw = new java.io.StringWriter();
            error.printStackTrace(new java.io.PrintWriter(sw));
            return clean(sw.toString(), MAX_STACK_CHARS);
        } catch (Throwable ignored) {
            return error.getClass().getName();
        }
    }

    static String shortUrl(String url) {
        if (url == null) {
            return "";
        }
        String s = url.trim();
        int q = s.indexOf('?');
        if (q > 0 && s.length() - q > 60) {
            s = s.substring(0, q + 1) + "…" + s.substring(q + 1, Math.min(s.length(), q + 1 + 46))
                    + "…";
        }
        if (s.length() > 140) {
            s = s.substring(0, 140) + "…";
        }
        return s;
    }

    static String logDirPath(Context context) {
        if (context == null) {
            return "";
        }
        return new File(context.getApplicationContext().getFilesDir(), DIR_NAME)
                .getAbsolutePath();
    }

    static long logSize(Context context) {
        if (context == null) {
            return 0L;
        }
        File dir = new File(context.getApplicationContext().getFilesDir(), DIR_NAME);
        long size = 0L;
        File current = new File(dir, FILE_NAME);
        File backup = new File(dir, BACKUP_NAME);
        if (current.exists()) {
            size += current.length();
        }
        if (backup.exists()) {
            size += backup.length();
        }
        return size;
    }

    /** 读取最近日志文本（最多约 40000 字符，供界面查看/复制）。 */
    static String readTail(Context context) {
        if (context == null) {
            return "";
        }
        synchronized (LOCK) {
            try {
                File dir = new File(context.getApplicationContext().getFilesDir(), DIR_NAME);
                StringBuilder sb = new StringBuilder();
                appendTail(sb, new File(dir, BACKUP_NAME), 16000);
                appendTail(sb, new File(dir, FILE_NAME), 520000);
                if (sb.length() == 0) {
                    return "暂无日志";
                }
                if (sb.length() > MAX_READ_CHARS) {
                    return "…（仅显示最近 " + (MAX_READ_CHARS / 1000) + "KB 日志）\n"
                            + sb.substring(sb.length() - MAX_READ_CHARS);
                }
                return sb.toString();
            } catch (Throwable ignored) {
                return "读取日志失败";
            }
        }
    }

    private static void appendTail(StringBuilder out, File file, int maxBytes) {
        if (file == null || !file.exists()) {
            return;
        }
        FileInputStream in = null;
        try {
            long len = file.length();
            long skip = len > maxBytes ? len - maxBytes : 0;
            in = new FileInputStream(file);
            long skipped = 0;
            while (skipped < skip) {
                long n = in.skip(skip - skipped);
                if (n <= 0) {
                    break;
                }
                skipped += n;
            }
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) != -1) {
                bos.write(buf, 0, n);
            }
            String text = new String(bos.toByteArray(), "UTF-8");
            if (skip > 0) {
                int nl = text.indexOf('\n');
                if (nl >= 0) {
                    text = text.substring(nl + 1);
                }
            }
            if (out.length() > 0 && text.length() > 0) {
                out.append('\n');
            }
            out.append(text);
        } catch (Throwable ignored) {
        } finally {
            if (in != null) {
                try { in.close(); } catch (Exception ignored) { }
            }
        }
    }

    static void clear(Context context) {
        if (context == null) {
            return;
        }
        synchronized (LOCK) {
            try {
                File dir = new File(context.getApplicationContext().getFilesDir(), DIR_NAME);
                File current = new File(dir, FILE_NAME);
                File backup = new File(dir, BACKUP_NAME);
                if (current.exists()) {
                    current.delete();
                }
                if (backup.exists()) {
                    backup.delete();
                }
            } catch (Throwable ignored) {
            }
        }
        i("App", "日志已清空");
    }

    static boolean copyToClipboard(Context context, String text) {
        if (context == null) {
            return false;
        }
        try {
            ClipboardManager cm = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm == null) {
                return false;
            }
            cm.setPrimaryClip(ClipData.newPlainText("GYTV 运行日志", text == null ? "" : text));
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void installCrashHandler() {
        try {
            final Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
            Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
                @Override
                public void uncaughtException(Thread thread, Throwable error) {
                    try {
                        e("Crash", "未捕获异常 thread=" + (thread == null ? "" : thread.getName()), error);
                    } catch (Throwable ignored) {
                    }
                    if (previous != null) {
                        previous.uncaughtException(thread, error);
                    } else {
                        android.os.Process.killProcess(android.os.Process.myPid());
                        System.exit(10);
                    }
                }
            });
        } catch (Throwable ignored) {
        }
    }
}
