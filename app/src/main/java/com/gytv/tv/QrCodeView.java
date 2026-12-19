package com.gytv.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

/**
 * 二维码绘制视图：白色圆角底 + 黑色模块（含 4 模块静区），零第三方依赖。
 */
public class QrCodeView extends View {

    private boolean[][] modules;
    private final Paint paint = new Paint();
    private final RectF rect = new RectF();

    public QrCodeView(Context context) {
        this(context, null);
    }

    public QrCodeView(Context context, AttributeSet attrs) {
        super(context, attrs);
        paint.setStyle(Paint.Style.FILL);
    }

    public void setContent(String text) {
        modules = QrCode.encode(text);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        float radius = Math.min(w, h) * 0.07f;
        paint.setAntiAlias(true);
        paint.setColor(0xFFFFFFFF);
        rect.set(0, 0, w, h);
        canvas.drawRoundRect(rect, radius, radius, paint);
        if (modules == null || modules.length == 0) {
            return;
        }
        int n = modules.length;
        int quiet = 4;
        float cell = Math.min(w, h) / (float) (n + quiet * 2);
        float left = (w - cell * (n + quiet * 2)) / 2f + cell * quiet;
        float top = (h - cell * (n + quiet * 2)) / 2f + cell * quiet;
        paint.setAntiAlias(false);
        paint.setColor(0xFF0B1118);
        for (int y = 0; y < n; y++) {
            boolean[] row = modules[y];
            float py = top + y * cell;
            for (int x = 0; x < n; x++) {
                if (row[x]) {
                    float px = left + x * cell;
                    canvas.drawRect(px, py, px + cell, py + cell, paint);
                }
            }
        }
    }
}
