package com.gytv.tv;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;

/**
 * 液态毛玻璃动态底图（V1.5.22-beta / T2.4.12-beta）：
 *  - 深空蓝黑底 + 多团青/蓝/紫/绿/粉极光光斑缓慢漂移、呼吸缩放；
 *  - 纯 Canvas + RadialGradient 实现（无 RenderScript / 第三方库），API 14+ 可用；
 *  - 通过 setVisible 随 View 挂载/脱离自动启停，约 25fps，走硬件加速绘制。
 *  - 上层半透明毛玻璃面板可透出柔和色块与高光，形成液态玻璃质感。
 */
public class LiquidBackdropDrawable extends Drawable {

    private static final int FRAME_MS = 40;
    private static final float SHADER_R = 200f;
    private static final int[] BLOB_COLORS = {
            0x663B82F6, 0x2E2563EB, 0x002563EB,
            0x598B5CF6, 0x267C3AED, 0x007C3AED,
            0x4D10B981, 0x1F10B981, 0x0010B981,
            0x4D06B6D4, 0x1F06B6D4, 0x0006B6D4,
            0x33EC4899, 0x14DB2777, 0x00DB2777
    };
    /** baseX, baseY, orbitX, orbitY, radiusFactor, phase, driftSpeed, pulseSpeed */
    private static final float[][] BLOBS = {
            {0.18f, 0.10f, 0.10f, 0.05f, 0.95f, 0.0f, 0.60f, 0.62f},
            {0.90f, 0.22f, 0.07f, 0.07f, 0.88f, 1.7f, 0.50f, 0.72f},
            {0.16f, 0.92f, 0.09f, 0.05f, 0.80f, 3.1f, 0.70f, 0.66f},
            {0.86f, 0.86f, 0.08f, 0.06f, 0.76f, 4.4f, 0.80f, 0.74f},
            {0.52f, 0.48f, 0.12f, 0.08f, 0.62f, 2.3f, 0.40f, 0.58f},
    };

    private final Paint fillPaint = new Paint();
    private final Paint vignettePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bottomPaint = new Paint();
    private final Paint[] blobPaints = new Paint[BLOBS.length];
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            if (!running) {
                return;
            }
            invalidateSelf();
            handler.postDelayed(this, FRAME_MS);
        }
    };
    private boolean running;
    private long startAt;
    private int width;
    private int height;
    private ColorFilter colorFilter;

    public LiquidBackdropDrawable() {
        fillPaint.setColor(0xFF060A15);
        fillPaint.setStyle(Paint.Style.FILL);
        for (int i = 0; i < BLOBS.length; i++) {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setDither(true);
            p.setShader(new RadialGradient(0f, 0f, SHADER_R,
                    new int[]{BLOB_COLORS[i * 3], BLOB_COLORS[i * 3 + 1], BLOB_COLORS[i * 3 + 2]},
                    new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
            blobPaints[i] = p;
        }
    }

    /** 把液态动态背景安装到根布局（API 14 兼容）。 */
    public static void apply(View root) {
        if (root == null) {
            return;
        }
        LiquidBackdropDrawable d = new LiquidBackdropDrawable();
        if (Build.VERSION.SDK_INT >= 16) {
            root.setBackground(d);
        } else {
            root.setBackgroundDrawable(d);
        }
    }

    @Override
    protected void onBoundsChange(Rect bounds) {
        super.onBoundsChange(bounds);
        width = bounds.width();
        height = bounds.height();
        if (width <= 0 || height <= 0) {
            return;
        }
        vignettePaint.setShader(new RadialGradient(width / 2f, height * 0.44f,
                Math.max(width, height) * 0.95f,
                new int[]{0x00000000, 0x00000000, 0x8C030810},
                new float[]{0f, 0.52f, 1f}, Shader.TileMode.CLAMP));
        bottomPaint.setShader(new LinearGradient(0f, height * 0.55f, 0f, height,
                0x00000000, 0x66030810, Shader.TileMode.CLAMP));
    }

    @Override
    public boolean setVisible(boolean visible, boolean restart) {
        boolean changed = super.setVisible(visible, restart);
        if (visible) {
            if (!running) {
                running = true;
                startAt = SystemClock.uptimeMillis();
                handler.postDelayed(ticker, FRAME_MS);
            }
        } else {
            running = false;
            handler.removeCallbacks(ticker);
        }
        return changed;
    }

    @Override
    public void draw(Canvas canvas) {
        if (width <= 0 || height <= 0) {
            return;
        }
        long now = SystemClock.uptimeMillis();
        if (startAt == 0L) {
            startAt = now;
        }
        float t = (now - startAt) / 1000f;
        canvas.drawRect(0f, 0f, width, height, fillPaint);
        float span = Math.max(width, height);
        for (int i = 0; i < BLOBS.length; i++) {
            float[] b = BLOBS[i];
            float angle = b[5] + t * b[6] * 0.22f;
            float cx = (b[0] + b[2] * (float) Math.cos(angle)) * width;
            float cy = (b[1] + b[3] * (float) Math.sin(angle * 1.3f)) * height;
            float pulse = 1f + 0.07f * (float) Math.sin(b[5] + t * b[7] * 0.35f);
            float radius = span * b[4] * 0.62f * pulse;
            float ratioY = 0.82f + 0.10f * (float) Math.sin(b[5] * 2f + i);
            int save = canvas.save();
            canvas.translate(cx, cy);
            canvas.scale(radius / SHADER_R, radius / SHADER_R * ratioY);
            canvas.drawCircle(0f, 0f, SHADER_R, blobPaints[i]);
            canvas.restoreToCount(save);
        }
        canvas.drawRect(0f, 0f, width, height, vignettePaint);
        canvas.drawRect(0f, height * 0.55f, width, height, bottomPaint);
    }

    @Override
    public void setAlpha(int alpha) {
        // 背景由多层半透明光斑叠加，忽略整体 alpha 调整
    }

    @Override
    public void setColorFilter(ColorFilter cf) {
        colorFilter = cf;
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
