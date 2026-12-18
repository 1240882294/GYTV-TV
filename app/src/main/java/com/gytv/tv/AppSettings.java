package com.gytv.tv;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * GYTV-TV v1.2.0 本地偏好设置：
 *  - 缓冲模式（默认 / 增强 / 强力），映射为原生播放器的探测超时与失败切换等待时间
 *  - 海报缓存容量上限（MB）
 */
final class AppSettings {

    static final String PREFS = "gytv_tv_prefs";
    static final String KEY_BUFFER_MODE = "buffer_mode";
    static final String KEY_CACHE_MB = "poster_cache_mb";

    static final String BUFFER_STANDARD = "standard";
    static final String BUFFER_ENHANCED = "enhanced";
    static final String BUFFER_MAX = "max";

    static final int DEFAULT_CACHE_MB = 30;
    static final int[] CACHE_MB_CHOICES = new int[] { 10, 20, 30, 50 };

    private AppSettings() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static String bufferMode(Context context) {
        String mode = prefs(context).getString(KEY_BUFFER_MODE, BUFFER_STANDARD);
        if (BUFFER_ENHANCED.equals(mode) || BUFFER_MAX.equals(mode)) {
            return mode;
        }
        return BUFFER_STANDARD;
    }

    static void setBufferMode(Context context, String mode) {
        if (!BUFFER_ENHANCED.equals(mode) && !BUFFER_MAX.equals(mode)) {
            mode = BUFFER_STANDARD;
        }
        prefs(context).edit().putString(KEY_BUFFER_MODE, mode).commit();
    }

    static String bufferModeLabel(String mode) {
        if (BUFFER_ENHANCED.equals(mode)) {
            return "增强模式（1.5 倍缓冲）";
        }
        if (BUFFER_MAX.equals(mode)) {
            return "强力模式（3 倍缓冲）";
        }
        return "默认模式（标准缓冲）";
    }

    static String bufferModeShort(String mode) {
        if (BUFFER_ENHANCED.equals(mode)) {
            return "增强";
        }
        if (BUFFER_MAX.equals(mode)) {
            return "强力";
        }
        return "默认";
    }

    /** 探测超时：默认 6s / 增强约 1.5 倍 / 强力约 2 倍 */
    static int probeTimeoutMs(Context context) {
        String mode = bufferMode(context);
        if (BUFFER_ENHANCED.equals(mode)) {
            return 7500;
        }
        if (BUFFER_MAX.equals(mode)) {
            return 9000;
        }
        return 6000;
    }

    /** 播放失败后切到下一线路前的等待时间：默认 400ms / 增强 700ms / 强力 1200ms */
    static long failoverDelayMs(Context context) {
        String mode = bufferMode(context);
        if (BUFFER_ENHANCED.equals(mode)) {
            return 700L;
        }
        if (BUFFER_MAX.equals(mode)) {
            return 1200L;
        }
        return 400L;
    }

    static int posterCacheMb(Context context) {
        int mb = prefs(context).getInt(KEY_CACHE_MB, DEFAULT_CACHE_MB);
        if (mb < 5) {
            mb = DEFAULT_CACHE_MB;
        }
        return mb;
    }

    static void setPosterCacheMb(Context context, int mb) {
        prefs(context).edit().putInt(KEY_CACHE_MB, mb).commit();
    }

    static long posterCacheMaxBytes(Context context) {
        return posterCacheMb(context) * 1024L * 1024L;
    }
}
