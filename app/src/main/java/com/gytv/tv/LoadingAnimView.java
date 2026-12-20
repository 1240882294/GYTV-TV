package com.gytv.tv;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;

/**
 * 播放页加载动画 V1.5.9-beta（替换原 GYTV 绿色方块占位）：
 *  - 细圆环底轨 + 绿色渐变弧段持续旋转，弧长随相位呼吸变化；
 *  - 中心绿色光点脉冲（半径 + 透明度随相位变化）；
 *  - 纯 Canvas + ValueAnimator 自绘，零图片资源，离开窗口自动停止。
 */
public class LoadingAnimView extends View {

    private float phase = 0f;
    private ValueAnimator animator;

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();

    public LoadingAnimView(Context context) {
        super(context);
        init();
    }

    public LoadingAnimView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public LoadingAnimView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setColor(0x24FFFFFF);
        arcPaint.setStyle(Paint.Style.STROKE);
        arcPaint.setStrokeCap(Paint.Cap.ROUND);
        dotPaint.setStyle(Paint.Style.FILL);
        dotPaint.setColor(0xFF4ADE80);
    }

    /** 启动加载动画（可重复调用，已在运行则忽略）。 */
    public void start() {
        if (animator != null && animator.isRunning()) {
            return;
        }
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(1250L);
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                phase = (Float) animation.getAnimatedValue();
                invalidate();
            }
        });
        animator.start();
    }

    /** 停止加载动画并释放动画器。 */
    public void stop() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        start();
    }

    @Override
    protected void onDetachedFromWindow() {
        stop();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (visibility == View.VISIBLE && isAttachedToWindow()) {
            start();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        float cx = w / 2f;
        float cy = h / 2f;
        float size = Math.min(w, h);
        float density = getResources().getDisplayMetrics().density;
        float stroke = Math.max(2.5f, 3f * density);
        float radius = size / 2f - stroke * 0.75f;

        // 底轨圆环
        oval.set(cx - radius, cy - radius, cx + radius, cy + radius);
        trackPaint.setStrokeWidth(stroke);
        canvas.drawCircle(cx, cy, radius, trackPaint);

        // 旋转弧段：弧长随相位伸缩（约 78° ~ 198°），弧头带亮色圆点
        double wave = 0.5 - 0.5 * Math.cos(phase * Math.PI * 2.0);
        float sweep = 78f + 120f * (float) wave;
        float start = phase * 360f - 90f;

        arcPaint.setStrokeWidth(stroke);
        arcPaint.setColor(0xFF22C55E);
        canvas.drawArc(oval, start, sweep, false, arcPaint);

        arcPaint.setColor(0xFF86EFAC);
        canvas.drawArc(oval, start + Math.max(0f, sweep - 46f), 46f, false, arcPaint);

        // 弧头高亮圆点
        double headDeg = Math.toRadians(start + sweep);
        float headX = cx + (float) Math.cos(headDeg) * radius;
        float headY = cy + (float) Math.sin(headDeg) * radius;
        dotPaint.setColor(0xFFD9FBE5);
        canvas.drawCircle(headX, headY, stroke * 0.95f, dotPaint);

        // 中心光点：半径 + 透明度脉冲，外加一圈柔和光晕
        double pulse = 0.5 + 0.5 * Math.sin(phase * Math.PI * 4.0);
        float dotR = size * (0.085f + 0.035f * (float) pulse);
        dotPaint.setColor(0xFF4ADE80);
        dotPaint.setAlpha((int) (120 + 110 * pulse));
        canvas.drawCircle(cx, cy, dotR * 2.25f, dotPaint);
        dotPaint.setAlpha((int) (200 + 55 * pulse));
        canvas.drawCircle(cx, cy, dotR, dotPaint);
        dotPaint.setAlpha(255);
    }
}
