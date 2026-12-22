package com.gytv.tv;

import android.os.Build;
import android.view.View;

/**
 * 液态悬浮玻璃统一入口（T2.4.13-beta）：一行代码把任意 View 的背景换成液态悬浮玻璃面板。
 *  - radiusDp：圆角；传 999 即按高度自适应成胶囊/圆形
 *  - style：LiquidGlassDrawable.STYLE_GLASS / TEAL / BLUE / GOLD
 *  - liftDp：悬浮高度（决定投影与 elevation）；0 表示贴面卡片
 *  - animated：是否启用表面流光/高光漂移（建议只给搜索框、主按钮、弹窗等少量控件开启）
 */
final class LiquidGlass {

    private LiquidGlass() {
    }

    static void apply(View v, float radiusDp, int style, float liftDp, boolean animated) {
        if (v == null) {
            return;
        }
        float density = v.getResources().getDisplayMetrics().density;
        float radiusPx = radiusDp * density;
        float liftPx = liftDp * density;
        v.setBackground(new LiquidGlassDrawable(radiusPx, style, liftPx, animated));
        if (Build.VERSION.SDK_INT >= 21) {
            LiquidGlassOutline.apply(v, radiusPx, liftPx);
        }
    }

    static void circle(View v, int style, float liftDp, boolean animated) {
        apply(v, 999f, style, liftDp, animated);
    }

    static void apply(View v, float radiusDp, int style, float liftDp) {
        apply(v, radiusDp, style, liftDp, false);
    }
}
