package com.gytv.tv;

import android.annotation.TargetApi;
import android.graphics.Outline;
import android.os.Build;
import android.view.View;
import android.view.ViewOutlineProvider;

/** API 21+：为液态悬浮玻璃面板提供圆角 outline，让 elevation 投影贴合圆角并实现悬浮感。 */
@TargetApi(21)
final class LiquidGlassOutline {

    private LiquidGlassOutline() {
    }

    static void apply(View v, final float radiusPx, float liftPx) {
        if (Build.VERSION.SDK_INT < 21) {
            return;
        }
        v.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                int w = view.getWidth();
                int h = view.getHeight();
                if (w <= 0 || h <= 0) {
                    return;
                }
                outline.setRoundRect(0, 0, w, h, Math.min(radiusPx, Math.min(w, h) / 2f));
            }
        });
        if (liftPx > 0f) {
            v.setElevation(liftPx);
        }
    }
}
