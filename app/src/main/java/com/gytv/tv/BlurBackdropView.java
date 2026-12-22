package com.gytv.tv;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

/**
 * 详情页顶部背景海报（V1.5.9-beta）：
 *  - 接收海报 Bitmap，缩小到 ~26px 宽做 2 次盒式模糊，再双线性放大铺满整个 View（centerCrop）；
 *  - 纯 Canvas 实现，无 RenderScript / 第三方库，API 21+ 可用；模糊图仅约 4KB。
 */
public class BlurBackdropView extends View {

    private Bitmap blurred;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF dst = new RectF();
    private final Paint fadePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public BlurBackdropView(Context context) {
        super(context);
        init();
    }

    private void init() {
        fadePaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
    }

    public BlurBackdropView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public BlurBackdropView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    /** 设置原始海报图（内部会生成小尺寸模糊图，不持有原图引用）。 */
    public void setBitmap(Bitmap source) {
        if (blurred != null) {
            blurred.recycle();
            blurred = null;
        }
        if (source != null && !source.isRecycled() && source.getWidth() > 0 && source.getHeight() > 0) {
            blurred = makeBlurred(source);
        }
        invalidate();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (blurred != null) {
            blurred.recycle();
            blurred = null;
        }
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        if (blurred == null || blurred.isRecycled() || w <= 0 || h <= 0) {
            return;
        }
        float bw = blurred.getWidth();
        float bh = blurred.getHeight();
        float scale = Math.max(w / bw, h / bh);
        float dw = bw * scale;
        float dh = bh * scale;
        float dx = (w - dw) / 2f;
        float dy = (h - dh) / 2f;
        dst.set(dx, dy, dx + dw, dy + dh);
        // 液态毛玻璃：头图底部 44% 渐隐到透明，透出下面的动态液态背景，形成柔和过渡
        float fadeStart = h * 0.56f;
        int save = canvas.saveLayer(null, null);
        canvas.drawBitmap(blurred, null, dst, paint);
        fadePaint.setShader(new LinearGradient(0f, fadeStart, 0f, h,
                0xFFFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        canvas.drawRect(0f, fadeStart, w, h, fadePaint);
        canvas.restoreToCount(save);
    }

    /** 缩小 + 两次 3×3 盒式模糊（横竖各一遍），得到柔和色块。 */
    private static Bitmap makeBlurred(Bitmap src) {
        int w = 26;
        int h = Math.max(26, Math.round(src.getHeight() * (w / (float) src.getWidth())));
        Bitmap small = null;
        try {
            small = Bitmap.createScaledBitmap(src, w, h, true);
            int count = w * h;
            int[] a = new int[count];
            int[] b = new int[count];
            int[] c = new int[count];
            small.getPixels(a, 0, w, 0, 0, w, h);
            blurPass(a, b, w, h, true);
            blurPass(b, c, w, h, false);
            blurPass(c, b, w, h, true);
            blurPass(b, c, w, h, false);
            Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            out.setPixels(c, 0, w, 0, 0, w, h);
            return out;
        } catch (Exception e) {
            return null;
        } finally {
            if (small != null && small != src) {
                small.recycle();
            }
        }
    }

    private static void blurPass(int[] src, int[] dst, int w, int h, boolean horizontal) {
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int r = 0, g = 0, bl = 0, n = 0;
                for (int k = -1; k <= 1; k++) {
                    int sx = horizontal ? x + k : x;
                    int sy = horizontal ? y : y + k;
                    if (sx < 0 || sx >= w || sy < 0 || sy >= h) {
                        continue;
                    }
                    int p = src[sy * w + sx];
                    r += (p >> 16) & 0xFF;
                    g += (p >> 8) & 0xFF;
                    bl += p & 0xFF;
                    n++;
                }
                if (n == 0) {
                    dst[y * w + x] = src[y * w + x];
                } else {
                    dst[y * w + x] = 0xFF000000 | ((r / n) << 16) | ((g / n) << 8) | (bl / n);
                }
            }
        }
    }
}
