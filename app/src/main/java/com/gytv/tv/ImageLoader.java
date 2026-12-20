package com.gytv.tv;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * TV 端海报加载器（T2.4.7）：
 *  - 内存位图 LRU（按用户+地址+尺寸区分，切换标签/账号即时显示，不闪白）
 *  - 磁盘分层缓存：观看记录海报读当前用户专属目录；公共海报（热门/详情/搜索）读公共目录
 *  - 磁盘未命中时：观看记录海报向服务端 /api/playrecords/poster 拉取并固化到用户目录；
 *    公共海报向服务端 /api/image-proxy 拉取并固化到公共目录
 *  - 主地址失败时回退原始 cover（公共目录）
 */
final class ImageLoader {

    private static final ExecutorService POOL = Executors.newFixedThreadPool(3);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final LruCache<String, Bitmap> MEMORY = createMemoryCache();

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
        target.setImageDrawable(null);
        POOL.execute(new Runnable() {
            @Override
            public void run() {
                File file = PosterCache.getCachedNormalized(app, scopeUser, normalized);
                if (file == null) {
                    try {
                        file = PosterCache.fetchNormalized(app, client, scopeUser, normalized);
                    } catch (Exception e) {
                        file = null;
                    }
                }
                if (file == null && normalizedFallback.length() > 0
                        && !normalizedFallback.equals(normalized)) {
                    file = PosterCache.getCachedNormalized(app, null, normalizedFallback);
                    if (file == null) {
                        try {
                            file = PosterCache.fetchNormalized(app, client, null, normalizedFallback);
                        } catch (Exception e) {
                            file = null;
                        }
                    }
                }
                final Bitmap bitmap = PosterCache.decode(file, reqWidth, reqHeight);
                if (bitmap == null) {
                    return;
                }
                MEMORY.put(memKey, bitmap);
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
        });
    }

    /** 异步取一张海报位图（不复用 ImageView），主线程回调；失败时 bitmap 为 null。 */
    interface BitmapCallback {
        void onBitmap(Bitmap bitmap);
    }

    static void loadBitmap(Context context, final ServerClient client, String url,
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
        POOL.execute(new Runnable() {
            @Override
            public void run() {
                File file = PosterCache.getCachedNormalized(app, null, normalized);
                if (file == null) {
                    try {
                        file = PosterCache.fetchNormalized(app, client, null, normalized);
                    } catch (Exception e) {
                        file = null;
                    }
                }
                final Bitmap bitmap = PosterCache.decode(file, reqWidth, reqHeight);
                if (bitmap != null) {
                    MEMORY.put(memKey, bitmap);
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

    static void prefetch(Context context, ServerClient client, String url) {
        final Context app = context.getApplicationContext();
        final String normalized = PosterCache.normalizeUrl(client, url);
        if (normalized.length() == 0) {
            return;
        }
        POOL.execute(new Runnable() {
            @Override
            public void run() {
                if (PosterCache.getCachedNormalized(app, null, normalized) != null) {
                    return;
                }
                try {
                    PosterCache.fetchNormalized(app, client, null, normalized);
                } catch (Exception ignored) {
                }
            }
        });
    }
}
