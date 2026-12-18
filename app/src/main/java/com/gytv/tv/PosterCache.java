package com.gytv.tv;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import java.io.File;
import java.io.FileOutputStream;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * GYTV-TV v1.2.0 海报本地缓存（磁盘 LRU）：
 *  - 目录：files/posters/
 *  - 容量上限来自 AppSettings.posterCacheMb()（默认 30MB，可在「设置」调整）
 *  - 读取命中会刷新最近使用时间；写入超出上限时自动删除最久未使用的旧海报
 *  - 最近观看记录、首页热门、详情页海报都会写入缓存
 */
final class PosterCache {

    private static final String DIR_NAME = "posters";
    private static final long MIN_VALID_BYTES = 64L;

    private PosterCache() {
    }

    static File dir(Context context) {
        File d = new File(context.getApplicationContext().getFilesDir(), DIR_NAME);
        if (!d.exists()) {
            d.mkdirs();
        }
        return d;
    }

    /** 把相对地址（/api/...）补全为服务器地址；// 开头补 https: */
    static String normalizeUrl(ServerClient client, String url) {
        String u = url == null ? "" : url.trim();
        if (u.length() == 0) {
            return "";
        }
        if (u.startsWith("//")) {
            return "https:" + u;
        }
        if (u.startsWith("/")) {
            String base = client == null ? "" : ServerClient.normalizeBaseUrl(client.getBaseUrl());
            return base + u;
        }
        return u;
    }

    static String keyOf(String url) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] digest = md.digest(url.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(String.format("%02x", b & 0xff));
            }
            return sb.toString();
        } catch (Exception e) {
            return String.valueOf(url.hashCode());
        }
    }

    static File fileFor(Context context, String normalizedUrl) {
        return new File(dir(context), keyOf(normalizedUrl) + ".img");
    }

    /** 命中缓存：刷新 lastModified 作为 LRU 顺序，返回文件；未命中返回 null。 */
    static File getCached(Context context, String url) {
        String n = normalizeUrl(null, url);
        if (n.length() == 0 || n.startsWith("/")) {
            return null;
        }
        File f = fileFor(context, n);
        if (f.exists() && f.length() >= MIN_VALID_BYTES) {
            f.setLastModified(System.currentTimeMillis());
            return f;
        }
        return null;
    }

    /** 下载并写入缓存（同步，需在后台线程调用），随后按容量上限淘汰旧海报。 */
    static File fetch(Context context, ServerClient client, String url) throws Exception {
        String n = normalizeUrl(client, url);
        if (n.length() == 0) {
            throw new IllegalArgumentException("图片地址为空");
        }
        File target = fileFor(context, n);
        byte[] bytes = client.getBytes(n, 12000);
        if (bytes == null || bytes.length < MIN_VALID_BYTES) {
            throw new IllegalStateException("图片内容为空");
        }
        File tmp = new File(dir(context), target.getName() + ".part");
        FileOutputStream fos = new FileOutputStream(tmp);
        try {
            fos.write(bytes);
            fos.flush();
        } finally {
            try { fos.close(); } catch (Exception ignored) { }
        }
        if (target.exists()) {
            target.delete();
        }
        if (!tmp.renameTo(target)) {
            tmp.delete();
            throw new IllegalStateException("写入海报缓存失败");
        }
        target.setLastModified(System.currentTimeMillis());
        trim(context, AppSettings.posterCacheMaxBytes(context));
        return target;
    }

    static File getOrFetch(Context context, ServerClient client, String url) {
        String n = normalizeUrl(client, url);
        if (n.length() == 0) {
            return null;
        }
        File cached = getCached(context, n);
        if (cached != null) {
            return cached;
        }
        try {
            return fetch(context, client, n);
        } catch (Exception e) {
            return null;
        }
    }

    /** 解码为指定尺寸的 Bitmap（RGB_565 省内存），文件不存在返回 null。 */
    static Bitmap decode(File file, int reqWidth, int reqHeight) {
        if (file == null || !file.exists() || file.length() < MIN_VALID_BYTES) {
            return null;
        }
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getPath(), bounds);
            int sample = 1;
            if (reqWidth > 0 && reqHeight > 0 && bounds.outWidth > 0 && bounds.outHeight > 0) {
                while (bounds.outWidth / (sample * 2) >= reqWidth
                        && bounds.outHeight / (sample * 2) >= reqHeight) {
                    sample *= 2;
                }
            }
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            opts.inPreferredConfig = Bitmap.Config.RGB_565;
            return BitmapFactory.decodeFile(file.getPath(), opts);
        } catch (Exception e) {
            return null;
        }
    }

    static long totalBytes(Context context) {
        File[] files = dir(context).listFiles();
        if (files == null) {
            return 0L;
        }
        long total = 0L;
        for (File f : files) {
            if (f.isFile()) {
                total += f.length();
            }
        }
        return total;
    }

    static int count(Context context) {
        File[] files = dir(context).listFiles();
        if (files == null) {
            return 0;
        }
        int n = 0;
        for (File f : files) {
            if (f.isFile() && f.getName().endsWith(".img")) {
                n += 1;
            }
        }
        return n;
    }

    /** 超出容量上限时，按最近使用时间从旧到新删除，直到占用不超过上限。 */
    static void trim(Context context, long maxBytes) {
        File[] files = dir(context).listFiles();
        if (files == null || files.length == 0) {
            return;
        }
        List<File> list = new ArrayList<File>();
        long total = 0L;
        for (File f : files) {
            if (f.isFile()) {
                list.add(f);
                total += f.length();
            }
        }
        if (total <= maxBytes) {
            return;
        }
        Collections.sort(list, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                long da = a.lastModified();
                long db = b.lastModified();
                if (da == db) {
                    return 0;
                }
                return da < db ? -1 : 1;
            }
        });
        for (File f : list) {
            if (total <= maxBytes) {
                break;
            }
            long len = f.length();
            if (f.delete()) {
                total -= len;
            }
        }
    }

    static void clear(Context context) {
        File[] files = dir(context).listFiles();
        if (files == null) {
            return;
        }
        for (File f : files) {
            try {
                f.delete();
            } catch (Exception ignored) {
            }
        }
    }

    /** 后台预取最近观看海报（最多 limit 张，已缓存则跳过）。 */
    static void prefetchRecent(final Context context, final ServerClient client, final List<String> urls, final int limit) {
        if (urls == null || urls.isEmpty()) {
            return;
        }
        final Context app = context.getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                int done = 0;
                for (String u : urls) {
                    if (done >= limit) {
                        break;
                    }
                    String n = normalizeUrl(client, u);
                    if (n.length() == 0) {
                        continue;
                    }
                    done += 1;
                    if (getCached(app, n) != null) {
                        continue;
                    }
                    try {
                        fetch(app, client, n);
                    } catch (Exception ignored) {
                    }
                }
                trim(app, AppSettings.posterCacheMaxBytes(app));
            }
        }).start();
    }

    static String formatSize(long bytes) {
        if (bytes < 1024 * 1024) {
            return String.format(java.util.Locale.ROOT, "%.0f KB", bytes / 1024.0);
        }
        return String.format(java.util.Locale.ROOT, "%.1f MB", bytes / 1024.0 / 1024.0);
    }
}
