package com.gytv.tv;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.util.ArrayList;

/**
 * 液态悬浮玻璃面板（T2.4.13-beta）：在原有半透明毛玻璃之上增强“悬浮 + 液态折射”质感：
 *  - 玻璃本体：顶部亮、底部深的多段渐变，模拟有厚度的透光玻璃；
 *  - 镜面高光：左上角柔和光斑 + 顶部细亮线；
 *  - 液态流光：一条斜向柔和光带缓慢扫过玻璃表面（仅 animated=true 的面板启用）；
 *  - 边缘折射亮环：左上白、右下带主题色的 1.1dp 渐变描边；
 *  - 底部焦散：右下角主题色柔光，像背景色被玻璃折射到边缘；
 *  - 选中/聚焦/按下状态：亮环加粗为主题色、内部充入主题色雾光、高光增强；
 *  - 悬浮投影：API 21+ 由 View 的 elevation + 圆角 outline 投影，旧系统由 Drawable 自绘多层柔影。
 * 纯 Canvas 实现（无 RenderScript / 第三方库），API 14 可用。
 */
public class LiquidGlassDrawable extends Drawable {

    public static final int STYLE_GLASS = 0;
    public static final int STYLE_TEAL = 1;
    public static final int STYLE_BLUE = 2;
    public static final int STYLE_GOLD = 3;
    /** 中性玻璃底 + 金色强调：用于选集等需要“未选中低调、选中金色高亮”的场景 */
    public static final int STYLE_GOLD_SOFT = 4;

    private static final long FRAME_MS = 40L;
    private static final ArrayList<LiquidGlassDrawable> ACTIVE = new ArrayList<LiquidGlassDrawable>();
    private static final Handler TICKER = new Handler(Looper.getMainLooper());
    private static final Runnable TICK = new Runnable() {
        @Override
        public void run() {
            boolean any = false;
            for (int i = ACTIVE.size() - 1; i >= 0; i--) {
                LiquidGlassDrawable d = ACTIVE.get(i);
                if (d == null || !d.visible) {
                    ACTIVE.remove(i);
                    continue;
                }
                d.invalidateSelf();
                any = true;
            }
            if (any) {
                TICKER.postDelayed(this, FRAME_MS);
            }
        }
    };
    private static final long TIME_BASE = SystemClock.uptimeMillis();
    private static int SEQUENCE = 0;

    // 各主题的玻璃本体颜色（顶 / 中 / 底）
    private static final int[][] BODY_COLORS = {
            {0x2BFFFFFF, 0x0EFFFFFF, 0xC906101E},   // GLASS：清透深空玻璃
            {0x4D5EEAD4, 0x1E34D399, 0xBF0A2A23},   // TEAL：薄荷玻璃
            {0x5C3B82F6, 0x2A2563EB, 0xCC1E3A8A},   // BLUE：蓝玻璃
            {0x80F5C451, 0x52E0A32E, 0xD9A85A08},   // GOLD：金色玻璃（主按钮）
            {0x2BFFFFFF, 0x0EFFFFFF, 0xC906101E}    // GOLD_SOFT：中性玻璃底 + 金色选中态
    };
    // 各主题的边缘亮环（左上 / 中 / 右下）
    private static final int[][] RIM_COLORS = {
            {0xD9FFFFFF, 0x38FFFFFF, 0x665EEAD4},
            {0xEB8FF7EC, 0x5934D399, 0xAA2DD4BF},
            {0xEBC7DDFF, 0x5C7CB8FF, 0xAA60A5FA},
            {0xFFFFF0B8, 0x70FFE08A, 0xD9F59E0B},
            {0xD9FFFFFF, 0x38FFFFFF, 0x665EEAD4}
    };
    private static final int[] ACCENTS = {0xFF5EEAD4, 0xFF5EEAD4, 0xFF60A5FA, 0xFFF5C451, 0xFFF5C451};

    private final float radiusPx;
    private final float liftPx;
    private final float density;
    private final int style;
    private final boolean animated;
    private final float seed;
    private final boolean legacyShadow;

    private final Paint bodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint overlayPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sheenPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint specPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint causticPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint topLinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint accentEdgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path clipPath = new Path();
    private final RectF rect = new RectF();

    private boolean visible;
    private boolean pressed;
    private boolean selected;
    private boolean focused;
    private float radiusCache = -1f;
    private int lastW;
    private int lastH;

    public LiquidGlassDrawable(float radiusPx, int style, float liftPx, boolean animated) {
        this.radiusPx = radiusPx;
        this.style = Math.max(0, Math.min(4, style));
        this.liftPx = Math.max(0f, liftPx);
        this.animated = animated;
        this.density = 1f;
        this.seed = (SEQUENCE++ % 7) * 0.85f;
        this.legacyShadow = liftPx > 0f && Build.VERSION.SDK_INT < 21;
        bodyPaint.setStyle(Paint.Style.FILL);
        overlayPaint.setStyle(Paint.Style.FILL);
        sheenPaint.setStyle(Paint.Style.FILL);
        specPaint.setStyle(Paint.Style.FILL);
        causticPaint.setStyle(Paint.Style.FILL);
        topLinePaint.setStyle(Paint.Style.FILL);
        accentEdgePaint.setStyle(Paint.Style.STROKE);
    }

    @Override
    protected void onBoundsChange(android.graphics.Rect bounds) {
        super.onBoundsChange(bounds);
        lastW = 0;
        lastH = 0;
    }

    @Override
    public boolean isStateful() {
        return true;
    }

    @Override
    protected boolean onStateChange(int[] state) {
        boolean p = false, s = false, f = false;
        for (int st : state) {
            if (st == android.R.attr.state_pressed || st == android.R.attr.state_activated) p = true;
            else if (st == android.R.attr.state_selected) s = true;
            else if (st == android.R.attr.state_focused) f = true;
        }
        if (p != pressed || s != selected || f != focused) {
            pressed = p;
            selected = s;
            focused = f;
            invalidateSelf();
            return true;
        }
        return false;
    }

    @Override
    public boolean setVisible(boolean visible, boolean restart) {
        boolean changed = super.setVisible(visible, restart);
        this.visible = visible;
        if (animated) {
            if (visible) {
                if (!ACTIVE.contains(this)) {
                    ACTIVE.add(this);
                    TICKER.removeCallbacks(TICK);
                    TICKER.postDelayed(TICK, FRAME_MS);
                }
            } else {
                ACTIVE.remove(this);
            }
        }
        return changed;
    }

    @Override
    public void draw(Canvas canvas) {
        android.graphics.Rect b = getBounds();
        final int w = b.width();
        final int h = b.height();
        if (w <= 0 || h <= 0) {
            return;
        }
        final float l = b.left, t = b.top, r = b.right, bt = b.bottom;
        final float rad = Math.min(radiusPx, Math.min(w, h) / 2f);
        rect.set(l, t, r, bt);

        // 1. 旧系统（API < 21）悬浮柔影：三层错位低透明圆角矩形
        if (legacyShadow) {
            for (int i = 0; i < 3; i++) {
                float off = liftPx * (0.45f + i * 0.45f);
                float inset = Math.max(1f, liftPx * 0.18f * i);
                shadowPaint.setColor((0x22 - i * 0x08) << 24);
                canvas.drawRoundRect(new RectF(l + inset, t + off, r - inset, bt + off), rad, rad, shadowPaint);
            }
        }

        // 2. 玻璃本体（裁剪到圆角）
        clipPath.reset();
        clipPath.addRoundRect(rect, rad, rad, Path.Direction.CW);
        int save = canvas.save();
        if (Build.VERSION.SDK_INT >= 18) {
            canvas.clipPath(clipPath);
        }

        int[] bc = BODY_COLORS[style];
        bodyPaint.setShader(new LinearGradient(l, t, l, bt, bc,
                new float[]{0f, 0.40f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(rect, bodyPaint);

        boolean active = selected || focused;
        int accent = ACCENTS[style];
        if (active) {
            // 选中/聚焦：内部充入主题色雾光
            int fogTop = (accent & 0x00FFFFFF) | 0x4D000000;
            int fogBottom = (accent & 0x00FFFFFF) | 0x0D000000;
            overlayPaint.setShader(new LinearGradient(l, t, l, bt, new int[]{fogTop, fogBottom},
                    new float[]{0f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawRect(rect, overlayPaint);
        }
        if (pressed) {
            overlayPaint.setShader(null);
            overlayPaint.setColor(0x14000000);
            canvas.drawRect(rect, overlayPaint);
        }

        // 2.1 顶部细亮线（玻璃厚度高光）
        float lineH = Math.max(1.2f, h * 0.012f);
        topLinePaint.setShader(new LinearGradient(l, t, r, t,
                new int[]{0x1AFFFFFF, 0x73FFFFFF, 0x1AFFFFFF},
                new float[]{0f, 0.35f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(l, t, r, t + lineH, topLinePaint);

        // 2.2 液态流光：斜向柔光带缓慢扫过表面（静态面板固定在左上方，保持高光层次）
        float time = animated ? ((SystemClock.uptimeMillis() - TIME_BASE) / 1000f + seed) : (seed + 1.6f);
        float period = 7.5f;
        float phase = ((time % period) + period) % period / period;
        float bandW = Math.max(w * 0.30f, rad * 2.2f);
        float bandX = l - bandW + (w + bandW * 3f) * phase;
        int boost = pressed ? 0x30 : (active ? 0x26 : 0x1A);
        sheenPaint.setShader(new LinearGradient(bandX - bandW, t, bandX + bandW, bt,
                new int[]{0x00FFFFFF, boost << 24, 0x00FFFFFF},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(rect, sheenPaint);

        // 2.3 左上角镜面高光（缓慢呼吸漂移）
        float sx = l + w * 0.20f + (float) Math.sin(time * 0.55f) * w * 0.035f;
        float sy = t + h * 0.10f + (float) Math.cos(time * 0.43f) * h * 0.03f;
        float sr = Math.max(w, h) * 0.66f;
        int specA = active ? 0x52 : (pressed ? 0x5C : 0x42);
        int specB = active ? 0x1F : 0x16;
        specPaint.setShader(new RadialGradient(sx, sy, sr,
                new int[]{(specA << 24) | 0x00FFFFFF, (specB << 24) | 0x00FFFFFF, 0x00FFFFFF},
                new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(rect, specPaint);

        // 2.4 右下角焦散色光（背景色被玻璃折射到边缘）
        int causticA = active ? 0x4D : 0x33;
        causticPaint.setShader(new RadialGradient(r - w * 0.16f, bt + h * 0.04f, Math.max(w, h) * 0.62f,
                new int[]{(causticA << 24) | (accent & 0x00FFFFFF), 0x00FFFFFF},
                new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(rect, causticPaint);
        canvas.restoreToCount(save);

        // 3. 边缘折射亮环：左上白 → 右下主题色
        float strokeW = active ? Math.max(2f, 1.8f * density) : Math.max(1.1f, 1.1f * density);
        float inset = strokeW / 2f;
        RectF rr = new RectF(l + inset, t + inset, r - inset, bt - inset);
        rimPaint.setStyle(Paint.Style.STROKE);
        rimPaint.setStrokeWidth(strokeW);
        int[] rc = RIM_COLORS[style];
        if (active) {
            int bright = (accent & 0x00FFFFFF) | 0xFF000000;
            int mid = (accent & 0x00FFFFFF) | 0x8C000000;
            rimPaint.setShader(new LinearGradient(l, t, r, bt,
                    new int[]{bright, mid, bright}, new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        } else {
            rimPaint.setShader(new LinearGradient(l, t, r, bt, rc,
                    new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        }
        canvas.drawRoundRect(rr, Math.max(0f, rad - inset), Math.max(0f, rad - inset), rimPaint);

        // 4. 选中/聚焦时加一圈外侧柔光，强化“浮起”的高亮感
        if (active) {
            accentEdgePaint.setStrokeWidth(Math.max(1f, 1f * density));
            accentEdgePaint.setColor((accent & 0x00FFFFFF) | 0x40000000);
            canvas.drawRoundRect(new RectF(l + 0.5f, t + 0.5f, r - 0.5f, bt - 0.5f),
                    Math.max(0f, rad - 0.5f), Math.max(0f, rad - 0.5f), accentEdgePaint);
        }
    }

    @Override
    public void setAlpha(int alpha) {
        // 多层半透明叠加，忽略整体 alpha
    }

    @Override
    public void setColorFilter(ColorFilter cf) {
        // 不使用颜色滤镜
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }

    /** 供旧系统阴影判断：是否需要自绘悬浮投影。 */
    public boolean hasLegacyShadow() {
        return legacyShadow;
    }
}
