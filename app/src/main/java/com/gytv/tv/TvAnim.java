package com.gytv.tv;

import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

/**
 * TV 端统一动效工具（API 14 可用的 View 属性 + 触摸/焦点缩放）：
 *  - focusScale：遥控器焦点移动时放大 1.12 倍、失焦恢复；
 *  - fadeInUp / fadeIn：卡片与面板进入动画；
 *  - pressScale：触摸设备（模拟器/触屏 TV）按下反馈。
 */
final class TvAnim {

    private TvAnim() {
    }

    static int dp(View v, int value) {
        return (int) (value * v.getResources().getDisplayMetrics().density + 0.5f);
    }

    static void fadeInUp(final View view, long delay) {
        if (view == null) {
            return;
        }
        view.setAlpha(0f);
        view.setTranslationY(dp(view, 14));
        view.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(delay)
                .setDuration(260)
                .start();
    }

    static void fadeIn(View view, long delay, long duration) {
        if (view == null) {
            return;
        }
        view.setAlpha(0f);
        view.animate()
                .alpha(1f)
                .setStartDelay(delay)
                .setDuration(duration)
                .start();
    }

    static void focusScale(View view) {
        if (view == null) {
            return;
        }
        if (!view.isFocusable()) {
            view.setFocusable(true);
        }
        view.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                float scale = hasFocus ? 1.1f : 1.0f;
                v.animate().scaleX(scale).scaleY(scale).setDuration(120).start();
            }
        });
    }

    /** 兼容触屏 TV / 鼠标：按下缩小、松手恢复（不拦截点击）。 */
    static void pressScale(View view) {
        if (view == null) {
            return;
        }
        view.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        v.animate().scaleX(0.96f).scaleY(0.96f).setDuration(80).start();
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        float scale = v.isFocused() ? 1.1f : 1.0f;
                        v.animate().scaleX(scale).scaleY(scale).setDuration(120).start();
                        break;
                    default:
                        break;
                }
                return false;
            }
        });
    }

    static void stagger(ViewGroup container) {
        if (container == null) {
            return;
        }
        int count = container.getChildCount();
        for (int i = 0; i < count; i++) {
            View child = container.getChildAt(i);
            if (child.getVisibility() == View.VISIBLE) {
                fadeInUp(child, Math.min(i * 40L, 260L));
            }
        }
    }
}
