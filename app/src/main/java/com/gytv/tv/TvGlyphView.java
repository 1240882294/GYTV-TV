package com.gytv.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

/**
 * TV 端播放器矢量图标（Canvas 自绘，零图片/零第三方依赖，兼容 Android 4.0 API 14）：
 * 播放、暂停、上一集/下一集、返回、设置、音量、列表、线路、关闭、加载、快进/快退等。
 */
public class TvGlyphView extends View {

    public static final int ICON_PLAY = 1;
    public static final int ICON_PAUSE = 2;
    public static final int ICON_NEXT = 3;
    public static final int ICON_PREV = 4;
    public static final int ICON_BACK = 5;
    public static final int ICON_GEAR = 6;
    public static final int ICON_VOLUME = 9;
    public static final int ICON_MUTE = 10;
    public static final int ICON_LIST = 11;
    public static final int ICON_SOURCE = 12;
    public static final int ICON_CLOSE = 13;
    public static final int ICON_LOADING = 14;
    public static final int ICON_REPLAY = 17;
    public static final int ICON_FF = 18;
    public static final int ICON_REW = 19;
    public static final int ICON_SEARCH = 20;
    public static final int ICON_USER = 21;
    public static final int ICON_TRASH = 22;

    private int icon = ICON_PLAY;
    private int iconColor = Color.WHITE;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();

    public TvGlyphView(Context context) {
        super(context);
        init();
    }

    public TvGlyphView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public TvGlyphView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        paint.setStyle(Paint.Style.FILL);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
    }

    public void setIcon(int icon) {
        if (this.icon != icon) {
            this.icon = icon;
            invalidate();
        }
    }

    public int getIcon() {
        return icon;
    }

    public void setIconColor(int color) {
        if (this.iconColor != color) {
            this.iconColor = color;
            invalidate();
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int dw = (int) (56 * getResources().getDisplayMetrics().density + 0.5f);
        setMeasuredDimension(resolveSize(dw, widthMeasureSpec), resolveSize(dw, heightMeasureSpec));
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
        float s = Math.min(w, h) * 0.30f;
        paint.setColor(iconColor);
        paint.setStyle(Paint.Style.FILL);
        paint.setStrokeWidth(s * 0.24f);
        path.reset();
        switch (icon) {
            case ICON_PLAY:
                path.moveTo(cx - s * 0.72f, cy - s);
                path.lineTo(cx + s * 0.95f, cy);
                path.lineTo(cx - s * 0.72f, cy + s);
                path.close();
                canvas.drawPath(path, paint);
                break;
            case ICON_PAUSE:
                rect.set(cx - s * 0.78f, cy - s, cx - s * 0.16f, cy + s);
                canvas.drawRoundRect(rect, s * 0.2f, s * 0.2f, paint);
                rect.set(cx + s * 0.16f, cy - s, cx + s * 0.78f, cy + s);
                canvas.drawRoundRect(rect, s * 0.2f, s * 0.2f, paint);
                break;
            case ICON_NEXT:
                path.moveTo(cx - s * 1.15f, cy - s * 0.9f);
                path.lineTo(cx - s * 0.05f, cy);
                path.lineTo(cx - s * 1.15f, cy + s * 0.9f);
                path.close();
                canvas.drawPath(path, paint);
                rect.set(cx + s * 0.25f, cy - s * 0.9f, cx + s * 0.68f, cy + s * 0.9f);
                canvas.drawRoundRect(rect, s * 0.12f, s * 0.12f, paint);
                break;
            case ICON_PREV:
                path.moveTo(cx + s * 1.15f, cy - s * 0.9f);
                path.lineTo(cx + s * 0.05f, cy);
                path.lineTo(cx + s * 1.15f, cy + s * 0.9f);
                path.close();
                canvas.drawPath(path, paint);
                rect.set(cx - s * 0.68f, cy - s * 0.9f, cx - s * 0.25f, cy + s * 0.9f);
                canvas.drawRoundRect(rect, s * 0.12f, s * 0.12f, paint);
                break;
            case ICON_BACK:
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(s * 0.32f);
                path.moveTo(cx + s * 0.35f, cy - s * 0.82f);
                path.lineTo(cx - s * 0.45f, cy);
                path.lineTo(cx + s * 0.35f, cy + s * 0.82f);
                canvas.drawPath(path, paint);
                break;
            case ICON_GEAR:
                for (int i = 0; i < 8; i++) {
                    canvas.save();
                    canvas.rotate(i * 45f, cx, cy);
                    rect.set(cx - s * 0.18f, cy - s * 1.02f, cx + s * 0.18f, cy - s * 0.55f);
                    canvas.drawRoundRect(rect, s * 0.08f, s * 0.08f, paint);
                    canvas.restore();
                }
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(s * 0.42f);
                canvas.drawCircle(cx, cy, s * 0.55f, paint);
                break;
            case ICON_VOLUME:
            case ICON_MUTE:
                path.moveTo(cx - s * 1.05f, cy - s * 0.38f);
                path.lineTo(cx - s * 0.55f, cy - s * 0.38f);
                path.lineTo(cx - s * 0.05f, cy - s * 0.88f);
                path.lineTo(cx - s * 0.05f, cy + s * 0.88f);
                path.lineTo(cx - s * 0.55f, cy + s * 0.38f);
                path.lineTo(cx - s * 1.05f, cy + s * 0.38f);
                path.close();
                canvas.drawPath(path, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(s * 0.22f);
                if (icon == ICON_VOLUME) {
                    rect.set(cx - s * 0.25f, cy - s * 0.5f, cx + s * 0.75f, cy + s * 0.5f);
                    canvas.drawArc(rect, -48, 96, false, paint);
                    rect.set(cx - s * 0.25f, cy - s * 0.85f, cx + s * 1.15f, cy + s * 0.85f);
                    canvas.drawArc(rect, -48, 96, false, paint);
                } else {
                    canvas.drawLine(cx + s * 0.25f, cy - s * 0.55f, cx + s * 1.0f, cy + s * 0.55f, paint);
                    canvas.drawLine(cx + s * 1.0f, cy - s * 0.55f, cx + s * 0.25f, cy + s * 0.55f, paint);
                }
                break;
            case ICON_LIST:
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(s * 0.26f);
                canvas.drawLine(cx - s * 0.85f, cy - s * 0.65f, cx + s * 0.95f, cy - s * 0.65f, paint);
                canvas.drawLine(cx - s * 0.85f, cy, cx + s * 0.95f, cy, paint);
                canvas.drawLine(cx - s * 0.85f, cy + s * 0.65f, cx + s * 0.95f, cy + s * 0.65f, paint);
                break;
            case ICON_SOURCE:
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(s * 0.24f);
                canvas.drawLine(cx - s * 0.95f, cy - s * 0.42f, cx + s * 0.9f, cy - s * 0.42f, paint);
                path.moveTo(cx + s * 0.35f, cy - s * 0.82f);
                path.lineTo(cx + s * 0.95f, cy - s * 0.42f);
                path.lineTo(cx + s * 0.35f, cy - s * 0.02f);
                canvas.drawPath(path, paint);
                path.reset();
                canvas.drawLine(cx + s * 0.95f, cy + s * 0.42f, cx - s * 0.9f, cy + s * 0.42f, paint);
                path.moveTo(cx - s * 0.35f, cy + s * 0.02f);
                path.lineTo(cx - s * 0.95f, cy + s * 0.42f);
                path.lineTo(cx - s * 0.35f, cy + s * 0.82f);
                canvas.drawPath(path, paint);
                break;
            case ICON_CLOSE:
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(s * 0.28f);
                canvas.drawLine(cx - s * 0.7f, cy - s * 0.7f, cx + s * 0.7f, cy + s * 0.7f, paint);
                canvas.drawLine(cx + s * 0.7f, cy - s * 0.7f, cx - s * 0.7f, cy + s * 0.7f, paint);
                break;
            case ICON_LOADING:
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(s * 0.3f);
                rect.set(cx - s * 0.85f, cy - s * 0.85f, cx + s * 0.85f, cy + s * 0.85f);
                canvas.drawArc(rect, -90, 280, false, paint);
                break;
            case ICON_REPLAY:
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(s * 0.26f);
                rect.set(cx - s * 0.85f, cy - s * 0.85f, cx + s * 0.85f, cy + s * 0.85f);
                canvas.drawArc(rect, -60, 300, false, paint);
                path.moveTo(cx + s * 0.25f, cy - s * 1.05f);
                path.lineTo(cx + s * 0.95f, cy - s * 0.55f);
                path.lineTo(cx + s * 0.12f, cy - s * 0.52f);
                path.close();
                paint.setStyle(Paint.Style.FILL);
                canvas.drawPath(path, paint);
                break;
            case ICON_FF:
                path.moveTo(cx - s * 1.1f, cy - s * 0.7f);
                path.lineTo(cx - s * 0.25f, cy);
                path.lineTo(cx - s * 1.1f, cy + s * 0.7f);
                path.close();
                canvas.drawPath(path, paint);
                path.reset();
                path.moveTo(cx + s * 0.05f, cy - s * 0.7f);
                path.lineTo(cx + s * 0.9f, cy);
                path.lineTo(cx + s * 0.05f, cy + s * 0.7f);
                path.close();
                canvas.drawPath(path, paint);
                break;
            case ICON_REW:
                path.moveTo(cx + s * 1.1f, cy - s * 0.7f);
                path.lineTo(cx + s * 0.25f, cy);
                path.lineTo(cx + s * 1.1f, cy + s * 0.7f);
                path.close();
                canvas.drawPath(path, paint);
                path.reset();
                path.moveTo(cx - s * 0.05f, cy - s * 0.7f);
                path.lineTo(cx - s * 0.9f, cy);
                path.lineTo(cx - s * 0.05f, cy + s * 0.7f);
                path.close();
                canvas.drawPath(path, paint);
                break;
            case ICON_SEARCH:
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(s * 0.28f);
                canvas.drawCircle(cx - s * 0.14f, cy - s * 0.14f, s * 0.58f, paint);
                canvas.drawLine(cx + s * 0.28f, cy + s * 0.28f, cx + s * 0.85f, cy + s * 0.85f, paint);
                break;
            case ICON_TRASH:
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(s * 0.24f);
                canvas.drawLine(cx - s * 0.82f, cy - s * 0.55f, cx + s * 0.82f, cy - s * 0.55f, paint);
                canvas.drawLine(cx - s * 0.26f, cy - s * 0.82f, cx + s * 0.26f, cy - s * 0.82f, paint);
                rect.set(cx - s * 0.58f, cy - s * 0.34f, cx + s * 0.58f, cy + s * 1.0f);
                canvas.drawRoundRect(rect, s * 0.16f, s * 0.16f, paint);
                canvas.drawLine(cx - s * 0.2f, cy - s * 0.02f, cx - s * 0.2f, cy + s * 0.64f, paint);
                canvas.drawLine(cx + s * 0.2f, cy - s * 0.02f, cx + s * 0.2f, cy + s * 0.64f, paint);
                break;
            case ICON_USER:
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(cx, cy - s * 0.42f, s * 0.38f, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(s * 0.32f);
                rect.set(cx - s * 0.78f, cy + s * 0.08f, cx + s * 0.78f, cy + s * 1.42f);
                canvas.drawArc(rect, 190, 160, false, paint);
                break;
            default:
                break;
        }
    }
}
