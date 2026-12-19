package com.gytv.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

/**
 * TV 端播放进度条（Canvas 自绘，Web 风格 + 遥控器焦点高亮）：
 * 半透明圆角轨道 + 青色已播进度（#06B6D4）+ 白色圆形滑块；获得焦点时加粗并高亮描边，
 * 配合遥控器左右键跳转（在 PlayerActivity 中处理按键）。
 */
public class TvSeekBar extends View {

    private int max = 1000;
    private int progress = 0;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density;

    public TvSeekBar(Context context) {
        super(context);
        density = context.getResources().getDisplayMetrics().density;
    }

    public TvSeekBar(Context context, AttributeSet attrs) {
        super(context, attrs);
        density = context.getResources().getDisplayMetrics().density;
    }

    public void setMaxValue(int max) {
        int m = Math.max(1, max);
        if (this.max != m) {
            this.max = m;
            invalidate();
        }
    }

    public void setProgressValue(int value) {
        int v = Math.max(0, Math.min(max, value));
        if (progress != v) {
            progress = v;
            invalidate();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        float cy = h / 2f;
        float pad = 12 * density;
        float left = pad;
        float right = Math.max(left + 1, w - pad);
        float span = right - left;
        boolean focused = isFocused();
        float trackH = (focused ? 8f : 6f) * density;
        if (focused) {
            paint.setColor(0x5506B6D4);
            canvas.drawRoundRect(left - 6 * density, cy - trackH / 2f - 5 * density,
                    right + 6 * density, cy + trackH / 2f + 5 * density,
                    (trackH / 2f + 5 * density), (trackH / 2f + 5 * density), paint);
        }
        paint.setColor(0x33FFFFFF);
        canvas.drawRoundRect(left, cy - trackH / 2f, right, cy + trackH / 2f, trackH / 2f, trackH / 2f, paint);

        float fraction = max > 0 ? (float) progress / (float) max : 0f;
        fraction = Math.max(0f, Math.min(1f, fraction));
        float playedRight = left + span * fraction;
        if (playedRight > left) {
            paint.setColor(0xFF06B6D4);
            canvas.drawRoundRect(left, cy - trackH / 2f, playedRight, cy + trackH / 2f, trackH / 2f, trackH / 2f, paint);
        }
        float thumbR = (focused ? 12f : 9f) * density;
        paint.setColor(0x3306B6D4);
        canvas.drawCircle(playedRight, cy, thumbR + 5 * density, paint);
        paint.setColor(0xFFFFFFFF);
        canvas.drawCircle(playedRight, cy, thumbR, paint);
    }
}
