package com.gytv.tv;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.drawable.ColorDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * TV 端海报加载器（T2.4.9）：
 *  - 内存位图 LRU（按用户+地址+尺寸区分，切换标签/账号即时显示，不闪白）
 *  - 磁盘分层缓存：观看记录海报读当前用户专属目录；公共海报（热门/详情/搜索）读公共目录
 *  - 磁盘命中走独立的本地磁盘线程池（3 线程），不再排在慢网络请求后面，冷启动/切换账号秒开
 *  - 磁盘未命中才进入网络线程池（6 线程，并发加载可见海报）；后台预取独立 2 线程池，不抢占界面加载
 *  - 主地址失败时回退原始 cover（公共目录）；网络请求复用 HttpURLConnection 连接池减少 TLS 握手
 */
final class ImageLoader {

    /** 本地磁盘命中/解码专用（绝不执行网络请求，避免被慢请求堵住） */
    private static final ExecutorService DISK_POOL = Executors.newFixedThreadPool(3);
    /** 界面可见海报网络下载（并发 6） */
    private static final ExecutorService NET_POOL = Executors.newFixedThreadPool(6);
    /** 后台预取（与界面加载隔离） */
    private static final ExecutorService PREFETCH_POOL = Executors.newFixedThreadPool(2);
    /** 界面海报单次请求超时：服务端图片代理超时 8 秒，留出余量；失败后回退原始地址 */
    private static final int PRIMARY_TIMEOUT_MS = 10000;
    private static final int FALLBACK_TIMEOUT_MS = 8000;

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final LruCache<String, Bitmap> MEMORY = createMemoryCache();
    /** V2.4.22：海报卡按原图比例自适应高度，加载中用占位画笔给出固定比例，避免高度先塌成 0 */
    private static final ColorDrawable PLACEHOLDER = new ColorDrawable(0x00000000) {
        @Override
        public int getIntrinsicWidth() {
            return 1080;
        }

        @Override
        public int getIntrinsicHeight() {
            return 1700;
        }
    };

    private ImageLoader() {
    }

    private static LruCache<String, Bitmap> createMemoryCache() {
        int maxKb = (int) Math.min(48L * 1024L,
                Runtime.getRuntime().maxMemory() / 1024L / 12L);
        if (maxKb < 4096) {
            maxKb = 4096;
        }
        return new LruCache<String, Bitmap>(maxKb) {
            @Override
            protected int sizeOf(String key, Bitmap value) {
                if (value == null) {
                    return 0;
                }
                return Math.max(1, value.getByteCount() / 1024);
            }
        };
    }

    private static String memoryKey(String scopeUser, String normalizedUrl, int w, int h) {
        String scope = PosterCache.isUserScopedUrl(normalizedUrl) ? (scopeUser == null ? "" : scopeUser) : "";
        return scope + "@" + normalizedUrl + "|" + w + "x" + h;
    }

    static void load(final Context context, final ServerClient client, final String url,
                     final ImageView target, final int reqWidth, final int reqHeight) {
        load(context, client, null, url, null, target, reqWidth, reqHeight);
    }

    /**
     * 兼容旧调用：origin 传入原始 cover 作为主地址，poster 传入时作为备用地址。
     */
    static void load(final Context context, final ServerClient client, final String url,
                     final String fallbackUrl,
                     final ImageView target, final int reqWidth, final int reqHeight) {
        load(context, client, null, url, fallbackUrl, target, reqWidth, reqHeight);
    }

    /**
     * 加载海报（分层缓存）：
     *  - username：当前登录用户名（观看记录海报按用户隔离读取/固化，公共海报忽略）
     *  - url：主地址（观看记录为 cover_server，公共为 posterProxy）
     *  - fallbackUrl：主地址失败时回退的原始 cover
     */
    static void load(final Context context, final ServerClient client, final String username,
                     final String url, final String fallbackUrl,
                     final ImageView target, final int reqWidth, final int reqHeight) {
        final Context app = context.getApplicationContext();
        if (target == null) {
            return;
        }
        final String scopeUser = username == null ? "" : username.trim();
        String primary = PosterCache.normalizeUrl(client, url);
        final String normalizedFallback = PosterCache.normalizeUrl(client, fallbackUrl);
        if (primary.length() == 0) {
            primary = normalizedFallback;
        }
        final String normalized = primary;
        target.setTag(normalized);
        if (normalized.length() == 0) {
            target.setImageDrawable(null);
            return;
        }
        final String memKey = memoryKey(scopeUser, normalized, reqWidth, reqHeight);
        Bitmap cached = MEMORY.get(memKey);
        if (cached != null && !cached.isRecycled()) {
            target.setImageBitmap(cached);
            return;
        }
        target.setImageDrawable(PLACEHOLDER);
        final long queuedAt = System.currentTimeMillis();
        DISK_POOL.execute(new Runnable() {
            @Override
            public void run() {
                long startAt = System.currentTimeMillis();
                File file = PosterCache.getCachedNormalized(app, scopeUser, normalized);
                if (file != null) {
                    Bitmap bitmap = PosterCache.decode(file, reqWidth, reqHeight);
                    if (bitmap != null) {
                        MEMORY.put(memKey, bitmap);
                        AppLog.i("Poster", "磁盘命中 " + (System.currentTimeMillis() - startAt)
                                + "ms 排队" + (startAt - queuedAt) + "ms " + AppLog.shortUrl(normalized));
                        showBitmap(target, normalized, bitmap);
                        return;
                    }
                    AppLog.w("Poster", "缓存文件损坏，重新下载 " + AppLog.shortUrl(normalized));
                    try { file.delete(); } catch (Exception ignored) { }
                }
                submitNetworkLoad(app, client, scopeUser, normalized, normalizedFallback, memKey,
                        target, reqWidth, reqHeight, startAt);
            }
        });
    }

    private static void submitNetworkLoad(final Context app, final ServerClient client,
                                          final String scopeUser, final String normalized,
                                          final String normalizedFallback, final String memKey,
                                          final ImageView target, final int reqWidth, final int reqHeight,
                                          final long queuedAt) {
        NET_POOL.execute(new Runnable() {
            @Override
            public void run() {
                long startAt = System.currentTimeMillis();
                File file = PosterCache.getCachedNormalized(app, scopeUser, normalized);
                if (file == null) {
                    try {
                        file = PosterCache.fetchNormalized(app, client, scopeUser, normalized,
                                PRIMARY_TIMEOUT_MS);
                    } catch (Exception e) {
                        AppLog.w("Poster", "主地址失败 " + AppLog.shortUrl(normalized)
                                + " err=" + ServerClient.describeError(e, "下载失败"));
                        file = null;
                    }
                }
                if (file == null && normalizedFallback.length() > 0
                        && !normalizedFallback.equals(normalized)) {
                    file = PosterCache.getCachedNormalized(app, null, normalizedFallback);
                    if (file == null) {
                        try {
                            file = PosterCache.fetchNormalized(app, client, null, normalizedFallback,
                                    FALLBACK_TIMEOUT_MS);
                        } catch (Exception e) {
                            AppLog.w("Poster", "备用地址失败 " + AppLog.shortUrl(normalizedFallback)
                                    + " err=" + ServerClient.describeError(e, "下载失败"));
                            file = null;
                        }
                    }
                }
                if (file == null) {
                    AppLog.w("Poster", "加载最终失败 " + (System.currentTimeMillis() - queuedAt)
                            + "ms " + AppLog.shortUrl(normalized));
                    return;
                }
                Bitmap bitmap = PosterCache.decode(file, reqWidth, reqHeight);
                if (bitmap == null) {
                    AppLog.w("Poster", "解码失败 " + AppLog.shortUrl(normalized));
                    return;
                }
                MEMORY.put(memKey, bitmap);
                AppLog.i("Poster", "网络加载成功 " + (System.currentTimeMillis() - startAt)
                        + "ms 排队" + (startAt - queuedAt) + "ms " + AppLog.shortUrl(normalized));
                showBitmap(target, normalized, bitmap);
            }
        });
    }

    private static void showBitmap(final ImageView target, final String normalized, final Bitmap bitmap) {
        MAIN.post(new Runnable() {
            @Override
            public void run() {
                Object tag = target.getTag();
                if (normalized.equals(tag)) {
                    target.setImageBitmap(bitmap);
                }
            }
        });
    }

    /** 异步取一张海报位图（不复用 ImageView），主线程回调；失败时 bitmap 为 null。 */
    interface BitmapCallback {
        void onBitmap(Bitmap bitmap);
    }

    static void loadBitmap(final Context context, final ServerClient client, String url,
                           final int reqWidth, final int reqHeight, final BitmapCallback callback) {
        if (callback == null) {
            return;
        }
        final Context app = context.getApplicationContext();
        final String normalized = PosterCache.normalizeUrl(client, url);
        if (normalized.length() == 0) {
            MAIN.post(new Runnable() {
                @Override
                public void run() {
                    callback.onBitmap(null);
                }
            });
            return;
        }
        final String memKey = memoryKey("", normalized, reqWidth, reqHeight);
        Bitmap cached = MEMORY.get(memKey);
        if (cached != null && !cached.isRecycled()) {
            callback.onBitmap(cached);
            return;
        }
        DISK_POOL.execute(new Runnable() {
            @Override
            public void run() {
                File file = PosterCache.getCachedNormalized(app, null, normalized);
                if (file != null) {
                    final Bitmap bitmap = PosterCache.decode(file, reqWidth, reqHeight);
                    if (bitmap != null) {
                        MEMORY.put(memKey, bitmap);
                        MAIN.post(new Runnable() {
                            @Override
                            public void run() {
                                callback.onBitmap(bitmap);
                            }
                        });
                        return;
                    }
                    try { file.delete(); } catch (Exception ignored) { }
                }
                NET_POOL.execute(new Runnable() {
                    @Override
                    public void run() {
                        File fetched = null;
                        try {
                            fetched = PosterCache.fetchNormalized(app, client, null, normalized,
                                    PRIMARY_TIMEOUT_MS);
                        } catch (Exception e) {
                            AppLog.w("Poster", "加载失败(bitmap) " + AppLog.shortUrl(normalized)
                                    + " err=" + ServerClient.describeError(e, "下载失败"));
                        }
                        final Bitmap bitmap = fetched == null ? null
                                : PosterCache.decode(fetched, reqWidth, reqHeight);
                        if (bitmap != null) {
                            MEMORY.put(memKey, bitmap);
                        } else if (fetched != null) {
                            AppLog.w("Poster", "解码失败(bitmap) " + AppLog.shortUrl(normalized));
                        }
                        MAIN.post(new Runnable() {
                            @Override
                            public void run() {
                                callback.onBitmap(bitmap);
                            }
                        });
                    }
                });
            }
        });
    }

    static void prefetch(final Context context, final ServerClient client, String url) {
        final Context app = context.getApplicationContext();
        final String normalized = PosterCache.normalizeUrl(client, url);
        if (normalized.length() == 0) {
            return;
        }
        PREFETCH_POOL.execute(new Runnable() {
            @Override
            public void run() {
                if (PosterCache.getCachedNormalized(app, null, normalized) != null) {
                    return;
                }
                try {
                    PosterCache.fetchNormalized(app, client, null, normalized, 12000);
                } catch (Exception e) {
                    AppLog.w("Poster", "预取失败 " + AppLog.shortUrl(normalized)
                            + " err=" + ServerClient.describeError(e, "下载失败"));
                }
            }
        });
    }
}
