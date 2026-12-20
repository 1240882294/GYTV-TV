package com.gytv.tv;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.widget.ImageView;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * TV 端海报加载器：先查 PosterCache 磁盘缓存，未命中再经服务器下载；
 * 下载完成后写入缓存并按容量上限淘汰旧海报，然后回主线程设置到 ImageView。
 */
final class ImageLoader {

    private static final ExecutorService POOL = Executors.newFixedThreadPool(3);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private ImageLoader() {
    }

    static void load(final Context context, final ServerClient client, final String url,
                     final ImageView target, final int reqWidth, final int reqHeight) {
        load(context, client, url, null, target, reqWidth, reqHeight);
    }

    /**
     * 加载海报：优先 url（观看记录为服务端保存地址 cover_server），失败/为空时回退 fallbackUrl（原始 cover）。
     */
    static void load(final Context context, final ServerClient client, final String url,
                     final String fallbackUrl,
                     final ImageView target, final int reqWidth, final int reqHeight) {
        final Context app = context.getApplicationContext();
        if (target == null) {
            return;
        }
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
        target.setImageDrawable(null);
        POOL.execute(new Runnable() {
            @Override
            public void run() {
                File file = PosterCache.getCached(app, normalized);
                if (file == null) {
                    try {
                        file = PosterCache.fetch(app, client, normalized);
                    } catch (Exception e) {
                        file = null;
                    }
                }
                if (file == null && normalizedFallback.length() > 0
                        && !normalizedFallback.equals(normalized)) {
                    file = PosterCache.getCached(app, normalizedFallback);
                    if (file == null) {
                        try {
                            file = PosterCache.fetch(app, client, normalizedFallback);
                        } catch (Exception e) {
                            file = null;
                        }
                    }
                }
                final Bitmap bitmap = PosterCache.decode(file, reqWidth, reqHeight);
                if (bitmap == null) {
                    return;
                }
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
        POOL.execute(new Runnable() {
            @Override
            public void run() {
                File file = PosterCache.getCached(app, normalized);
                if (file == null) {
                    try {
                        file = PosterCache.fetch(app, client, normalized);
                    } catch (Exception e) {
                        file = null;
                    }
                }
                final Bitmap bitmap = PosterCache.decode(file, reqWidth, reqHeight);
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
                if (PosterCache.getCached(app, normalized) != null) {
                    return;
                }
                try {
                    PosterCache.fetch(app, client, normalized);
                } catch (Exception ignored) {
                }
            }
        });
    }
}
