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
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * GYTV-TV 海报本地缓存（磁盘 LRU，T2.4.7 分层）：
 *  - 公共海报目录：files/posters/（所有账号共用：热门电影/热门剧集/热门综艺/今日新番/详情/搜索）
 *  - 用户专属目录：files/posters/users/<用户哈希>/（最近播放的观看记录海报，按用户隔离）
 *  - 容量上限来自 AppSettings.posterCacheMb()（默认 30MB，可在「设置」调整），公共与用户目录合计占用
 *  - 读取命中会刷新最近使用时间；写入超出上限时自动删除最久未使用的旧海报
 *  - 切换账号时公共目录继续复用，最近播放自动读取该用户自己的目录
 */
final class PosterCache {

    private static final String DIR_NAME = "posters";
    private static final String USERS_DIR = "users";
    private static final String RECORD_POSTER_PATH = "/api/playrecords/poster";
    private static final long MIN_VALID_BYTES = 64L;
    /** 同一海报地址并发抓取锁：避免列表重复渲染/预取同时下载多份同一张海报 */
    private static final ConcurrentHashMap<String, Object> FETCH_LOCKS = new ConcurrentHashMap<String, Object>();
    /** 后台预取独立线程池：不占用界面海报加载线程，避免切换标签/账号时被预取阻塞 */
    private static final ExecutorService PREFETCH_POOL = Executors.newFixedThreadPool(2);

    private PosterCache() {
    }

    static File dir(Context context) {
        File d = new File(context.getApplicationContext().getFilesDir(), DIR_NAME);
        if (!d.exists()) {
            d.mkdirs();
        }
        return d;
    }

    private static File usersRoot(Context context) {
        File d = new File(dir(context), USERS_DIR);
        if (!d.exists()) {
            d.mkdirs();
        }
        return d;
    }

    /** 用户专属海报目录（按用户名哈希隔离，切换账号自动对应各自目录）。 */
    static File userDir(Context context, String username) {
        String name = username == null ? "" : username.trim();
        if (name.length() == 0) {
            return null;
        }
        File d = new File(usersRoot(context), keyOf("user:" + name));
        if (!d.exists()) {
            d.mkdirs();
        }
        return d;
    }

    /** 观看记录的服务端海报地址（按用户隔离缓存）；其余公共图片共用根目录。 */
    static boolean isUserScopedUrl(String normalizedUrl) {
        return normalizedUrl != null && normalizedUrl.contains(RECORD_POSTER_PATH);
    }

    /**
     * V2.4.22：豆瓣的 s/m/l_ratio_poster 是 2:3 裁剪版，竖版海报（9:16、3:4 等）
     * 顶部/底部的出品方、播出信息等自带文字会被切掉。统一改写为原始比例大图
     * `/view/photo/l/...`，海报内容完整呈现（明文与 image-proxy 的 %2F 编码均可命中）。
     */
    static String uncropPosterUrl(String url) {
        if (url == null || url.length() == 0) {
            return "";
        }
        return url.replaceAll("(?i)[sml]_ratio_poster", "l");
    }

    /** 把相对地址（/api/...）补全为服务器地址；// 开头补 https: */
    static String normalizeUrl(ServerClient client, String url) {
        String u = uncropPosterUrl(url == null ? "" : url.trim());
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

    private static File fileForScope(Context context, String username, String normalizedUrl) {
        File targetDir = dir(context);
        if (username != null && username.trim().length() > 0
                && isUserScopedUrl(normalizedUrl)) {
            File ud = userDir(context, username);
            if (ud != null) {
                targetDir = ud;
            }
        }
        return new File(targetDir, keyOf(normalizedUrl) + ".img");
    }

    /** 命中公共缓存（不看用户目录）：刷新 lastModified 作为 LRU 顺序，返回文件；未命中返回 null。 */
    static File getCached(Context context, String url) {
        String n = normalizeUrl(null, url);
        if (n.length() == 0 || n.startsWith("/")) {
            return null;
        }
        return getCachedNormalized(context, null, n);
    }

    /**
     * 命中分层缓存（normalizedUrl 需为绝对地址）：
     *  - 观看记录海报且提供 username → 该用户专属目录
     *  - 其它公共海报 → 公共根目录
     */
    static File getCachedNormalized(Context context, String username, String normalizedUrl) {
        if (normalizedUrl == null || normalizedUrl.length() == 0
                || normalizedUrl.startsWith("/")) {
            return null;
        }
        File f = fileForScope(context, username, normalizedUrl);
        if (f.exists() && f.length() >= MIN_VALID_BYTES) {
            f.setLastModified(System.currentTimeMillis());
            return f;
        }
        return null;
    }

    /** 下载并写入公共缓存（同步，需在后台线程调用），随后按容量上限淘汰旧海报。 */
    static File fetch(Context context, ServerClient client, String url) throws Exception {
        String n = normalizeUrl(client, url);
        if (n.length() == 0) {
            throw new IllegalArgumentException("图片地址为空");
        }
        return fetchNormalized(context, client, null, n);
    }

    /** 下载并写入分层缓存（观看记录海报写用户目录，其余写公共目录）。 */
    static File fetchNormalized(Context context, ServerClient client, String username,
                                String normalizedUrl) throws Exception {
        return fetchNormalized(context, client, username, normalizedUrl, 12000);
    }

    /** 下载并写入分层缓存，可指定单次超时（界面海报使用较短超时，预取保持 12 秒）。 */
    static File fetchNormalized(Context context, ServerClient client, String username,
                                String normalizedUrl, int timeoutMs) throws Exception {
        String n = normalizedUrl == null ? "" : normalizedUrl.trim();
        if (n.length() == 0) {
            throw new IllegalArgumentException("图片地址为空");
        }
        File target = fileForScope(context, username, n);
        String lockKey = target.getAbsolutePath();
        String scopeLog = username == null || username.trim().length() == 0 ? "-" : username.trim();
        Object fresh = new Object();
        Object existingLock = FETCH_LOCKS.putIfAbsent(lockKey, fresh);
        Object lock = existingLock == null ? fresh : existingLock;
        synchronized (lock) {
            // 等待期间其它线程可能已下载完成：直接复用，避免重复请求
            if (target.exists() && target.length() >= MIN_VALID_BYTES) {
                target.setLastModified(System.currentTimeMillis());
                return target;
            }
            long startAt = System.currentTimeMillis();
            byte[] bytes;
            try {
                bytes = client.getBytes(n, Math.max(1000, timeoutMs));
            } catch (Exception e) {
                AppLog.w("PosterStore", "下载失败 " + (System.currentTimeMillis() - startAt) + "ms scope="
                        + scopeLog + " url=" + AppLog.shortUrl(n) + " err=" + ServerClient.describeError(e, "失败"));
                throw e;
            }
            if (bytes == null || bytes.length < MIN_VALID_BYTES) {
                AppLog.w("PosterStore", "下载内容为空 " + (System.currentTimeMillis() - startAt)
                        + "ms url=" + AppLog.shortUrl(n));
                throw new IllegalStateException("图片内容为空");
            }
            // 并发加载同一海报时使用独立临时文件，避免互相覆盖导致写入失败
            File tmp = new File(target.getParentFile(), target.getName() + "." + System.nanoTime() + ".part");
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
            AppLog.i("PosterStore", "下载完成 " + (System.currentTimeMillis() - startAt) + "ms "
                    + bytes.length + "B scope=" + scopeLog + " url=" + AppLog.shortUrl(n));
            trim(context, AppSettings.posterCacheMaxBytes(context));
            return target;
        }
    }

    static File getOrFetch(Context context, ServerClient client, String url) {
        String n = normalizeUrl(client, url);
        if (n.length() == 0) {
            return null;
        }
        File cached = getCachedNormalized(context, null, n);
        if (cached != null) {
            return cached;
        }
        try {
            return fetchNormalized(context, client, null, n);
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

    private static void collectFiles(File folder, List<File> out) {
        File[] files = folder.listFiles();
        if (files == null) {
            return;
        }
        for (File f : files) {
            if (f.isDirectory()) {
                collectFiles(f, out);
            } else if (f.isFile() && f.getName().endsWith(".img")) {
                out.add(f);
            }
        }
    }

    static long totalBytes(Context context) {
        return sumFiles(dir(context));
    }

    private static long sumFiles(File folder) {
        File[] files = folder.listFiles();
        if (files == null) {
            return 0L;
        }
        long total = 0L;
        for (File f : files) {
            if (f.isDirectory()) {
                total += sumFiles(f);
            } else if (f.isFile()) {
                total += f.length();
            }
        }
        return total;
    }

    static int count(Context context) {
        List<File> list = new ArrayList<File>();
        collectFiles(dir(context), list);
        return list.size();
    }

    /** 后台异步执行容量清理（启动时调用，避免主线程扫描大量缓存文件）。 */
    static void trimAsync(final Context context, final long maxBytes) {
        if (context == null) {
            return;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                trim(context.getApplicationContext(), maxBytes);
            }
        }, "poster-trim").start();
    }

    /** 超出容量上限时，公共目录与各用户目录统一按最近使用时间从旧到新删除，直到占用不超过上限。 */
    static void trim(Context context, long maxBytes) {
        List<File> list = new ArrayList<File>();
        collectFiles(dir(context), list);
        if (list.isEmpty()) {
            return;
        }
        long total = 0L;
        for (File f : list) {
            total += f.length();
        }
        if (total <= maxBytes) {
            return;
        }
        long before = total;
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
        int deleted = 0;
        for (File f : list) {
            if (total <= maxBytes) {
                break;
            }
            long len = f.length();
            if (f.delete()) {
                total -= len;
                deleted += 1;
            }
        }
        if (deleted > 0) {
            AppLog.i("PosterStore", "LRU清理 " + deleted + " 张，清理前 " + formatSize(before)
                    + "，保留 " + formatSize(total) + " / 上限 " + formatSize(maxBytes));
        }
    }

    /** 清空全部海报缓存（公共目录 + 各用户目录），用户登录信息保留。 */
    static void clear(Context context) {
        File root = dir(context);
        File[] files = root.listFiles();
        if (files == null) {
            return;
        }
        for (File f : files) {
            deleteRecursive(f);
        }
        AppLog.i("PosterStore", "已清空全部海报缓存");
    }

    private static void deleteRecursive(File f) {
        if (f == null) {
            return;
        }
        try {
            if (f.isDirectory()) {
                File[] children = f.listFiles();
                if (children != null) {
                    for (File child : children) {
                        deleteRecursive(child);
                    }
                }
            }
            f.delete();
        } catch (Exception ignored) {
        }
    }

    /** 后台预取公共海报（最多 limit 张，已缓存则跳过），写入公共目录。 */
    static void prefetchRecent(final Context context, final ServerClient client, final List<String> urls, final int limit) {
        prefetchScope(context, client, null, urls, limit);
    }

    /** 后台预取指定用户的最近播放海报（写入该用户专属目录，已缓存则跳过）。 */
    static void prefetchUserRecords(final Context context, final ServerClient client, final String username,
                                    final List<String> urls, final int limit) {
        prefetchScope(context, client, username, urls, limit);
    }

    private static void prefetchScope(final Context context, final ServerClient client,
                                      final String username, final List<String> urls, final int limit) {
        if (urls == null || urls.isEmpty() || limit <= 0) {
            return;
        }
        final Context app = context.getApplicationContext();
        final String scopeUser = username == null ? "" : username.trim();
        PREFETCH_POOL.execute(new Runnable() {
            @Override
            public void run() {
                int submitted = 0;
                for (String u : urls) {
                    if (submitted >= limit) {
                        break;
                    }
                    final String n = normalizeUrl(client, u);
                    if (n.length() == 0) {
                        continue;
                    }
                    submitted += 1;
                    if (getCachedNormalized(app, scopeUser, n) != null) {
                        continue;
                    }
                    PREFETCH_POOL.execute(new Runnable() {
                        @Override
                        public void run() {
                            try {
                                if (getCachedNormalized(app, scopeUser, n) == null) {
                                    fetchNormalized(app, client, scopeUser, n, 12000);
                                }
                            } catch (Exception e) {
                                AppLog.w("PosterStore", "预取失败 scope=" + (scopeUser.length() == 0 ? "-" : scopeUser)
                                        + " url=" + AppLog.shortUrl(n) + " err=" + ServerClient.describeError(e, "失败"));
                            }
                        }
                    });
                }
            }
        });
    }

    static String formatSize(long bytes) {
        if (bytes < 1024 * 1024) {
            return String.format(java.util.Locale.ROOT, "%.0f KB", bytes / 1024.0);
        }
        return String.format(java.util.Locale.ROOT, "%.1f MB", bytes / 1024.0 / 1024.0);
    }
}
