package com.gytv.tv;

import android.os.Build;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;

/**
 * TV 端统一动效工具（API 14 可用的 View 属性 + 触摸/焦点缩放）：
 *  - focusScale：遥控器焦点移动时轻微放大（1.08 倍）、失焦恢复；放大时关闭父容器裁剪并提升 Z 层级
 *    （API 21+ 用 translationZ 绘制在相邻卡片之上），避免放大区域被相邻卡片或容器边界覆盖/裁切；
 *  - fadeInUp / fadeIn：卡片与面板进入动画；
 *  - pressScale：触摸设备（模拟器/触屏 TV）按下反馈。
 */
final class TvAnim {

    private static final float FOCUS_SCALE = 1.08f;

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

    /** 弹窗卡片弹入：轻微放大淡入（对齐手机端 UiAnim.popIn）。 */
    static void popIn(final View view) {
        if (view == null) {
            return;
        }
        view.setAlpha(0f);
        view.setScaleX(0.9f);
        view.setScaleY(0.9f);
        view.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(200)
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
                applyFocusVisual(v, hasFocus);
            }
        });
    }

    /**
     * 焦点/选中视觉：轻微放大 + 高亮 + 提升层级。
     * 供 GridView 等「由容器持有焦点、选中子项」的场景手动调用，保证放大部分不被相邻卡片覆盖或裁切。
     */
    static void applyFocusVisual(final View v, boolean focused) {
        if (v == null) {
            return;
        }
        relaxClip(v);
        if (focused) {
            if (!v.isSelected()) {
                v.setSelected(true);
            }
            raise(v);
            v.animate().scaleX(FOCUS_SCALE).scaleY(FOCUS_SCALE).setDuration(120).start();
        } else {
            if (v.isSelected()) {
                v.setSelected(false);
            }
            v.animate().scaleX(1f).scaleY(1f).setDuration(120).start();
            lower(v);
        }
    }

    /**
     * T2.4.26：主界面卡片焦点放大（只放大海报/封面图区域，片名与评分文字保持原尺寸）。
     * 放大 4% 完全落在卡片自身的 3dp/6dp 内边距里，不会溢出到相邻卡片、也不会裁切文字。
     */
    private static final float CARD_IMAGE_SCALE = 1.04f;

    static void applyCardImageFocus(final View image, boolean focused) {
        if (image == null) {
            return;
        }
        image.animate().cancel();
        image.animate()
                .scaleX(focused ? CARD_IMAGE_SCALE : 1f)
                .scaleY(focused ? CARD_IMAGE_SCALE : 1f)
                .setDuration(120)
                .start();
    }

    /** 卡片视觉复位：取消未完成的缩放/位移动画，恢复常态，防止列表复用或切换界面后残留放大。 */
    static void resetCardVisual(final View card, int imageId) {
        if (card == null) {
            return;
        }
        card.animate().cancel();
        card.setScaleX(1f);
        card.setScaleY(1f);
        if (Build.VERSION.SDK_INT >= 21) {
            try {
                card.setTranslationZ(0f);
            } catch (Exception ignored) {
            }
        }
        card.setSelected(false);
        if (imageId != 0) {
            View image = card.findViewById(imageId);
            if (image != null) {
                image.animate().cancel();
                image.setScaleX(1f);
                image.setScaleY(1f);
            }
        }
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
                        float scale = v.isFocused() ? FOCUS_SCALE : 1.0f;
                        v.animate().scaleX(scale).scaleY(scale).setDuration(120).start();
                        break;
                    default:
                        break;
                }
                return false;
            }
        });
    }

    /**
     * 关闭自身及上层若干级父容器的裁剪（clipChildren / clipToPadding），
     * 使放大后的焦点卡片可以完整绘制到相邻间距中而不被切掉。
     */
    private static void relaxClip(View v) {
        ViewParent p = v.getParent();
        int depth = 0;
        while (p instanceof ViewGroup && depth < 6) {
            ViewGroup g = (ViewGroup) p;
            if (g.getClipChildren() || g.getClipToPadding()) {
                g.setClipChildren(false);
                g.setClipToPadding(false);
            }
            p = g.getParent();
            depth++;
        }
    }

    /** API 21+ 提升焦点视图的 Z 轴层级，保证放大后绘制在相邻兄弟卡片之上（不被覆盖）。 */
    private static void raise(View v) {
        if (Build.VERSION.SDK_INT >= 21) {
            try {
                v.setTranslationZ(dp(v, 16));
            } catch (Exception ignored) {
            }
        }
    }

    private static void lower(View v) {
        if (Build.VERSION.SDK_INT >= 21) {
            try {
                v.setTranslationZ(0f);
            } catch (Exception ignored) {
            }
        }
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
