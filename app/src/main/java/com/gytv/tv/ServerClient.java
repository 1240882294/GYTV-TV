package com.gytv.tv;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.List;
import java.util.Map;

/**
 * GYTV-TV 独立网络层：Cookie 会话、JSON 请求、OTA 安装包下载。
 * 只依赖 Android 平台自带 API，兼容 Android 4.0 (API 14) 及以上。
 */
final class ServerClient {

    static final String PREFS = "gytv_tv_prefs";
    static final String KEY_SERVER = "server_url";
    /** 固定云端主服务器登录地址（登录页不再显示/修改服务器地址）。 */
    static final String DEFAULT_SERVER = "https://tv.jypp.top:6433";
    static final String KEY_USERNAME = "username";
    static final String KEY_COOKIE = "auth_cookie";

    private final Context context;
    private final SharedPreferences prefs;
    private String baseUrl;
    private String cookie;
    private final String userAgent;

    /** JSON 接口响应上限：详情接口的剧集地址列表可能超过 2MB，过小会被截断导致解析失败 */
    private static final int MAX_JSON_BYTES = 16 * 1024 * 1024;

    static final class ApiException extends Exception {
        final int code;

        ApiException(int code, String message) {
            super(message);
            this.code = code;
        }
    }

    static final class ApiResponse {
        final int code;
        final String body;

        ApiResponse(int code, String body) {
            this.code = code;
            this.body = body;
        }
    }

    interface ProgressListener {
        void onProgress(long done, long total);
    }

    interface CancelFlag {
        boolean isCancelled();
    }

    ServerClient(Context context) {
        this.context = context.getApplicationContext();
        this.prefs = this.context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        // 固定登录到云端主服务器，覆盖旧版本保存的其它地址
        this.baseUrl = DEFAULT_SERVER;
        if (!DEFAULT_SERVER.equals(prefs.getString(KEY_SERVER, ""))) {
            prefs.edit().putString(KEY_SERVER, DEFAULT_SERVER).apply();
        }
        this.cookie = prefs.getString(KEY_COOKIE, "");
        this.userAgent = "GYTV-TV/" + versionName(this.context) + " (Android TV)";
    }

    static String versionName(Context context) {
        try {
            PackageInfo info = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            return info.versionName == null ? "T2.4.13-beta" : info.versionName;
        } catch (Exception e) {
            return "T2.4.12-beta";
        }
    }

    static String normalizeBaseUrl(String raw) {
        String v = raw == null ? "" : raw.trim();
        while (v.endsWith("/")) {
            v = v.substring(0, v.length() - 1);
        }
        if (v.length() > 0 && !v.startsWith("http://") && !v.startsWith("https://")) {
            v = "http://" + v;
        }
        return v;
    }

    static String enc(String value) {
        try {
            return URLEncoder.encode(value == null ? "" : value, "UTF-8");
        } catch (Exception e) {
            return "";
        }
    }

    String getBaseUrl() {
        return baseUrl;
    }

    String getSavedUsername() {
        return prefs.getString(KEY_USERNAME, "");
    }

    boolean hasSession() {
        return cookie != null && cookie.length() > 0;
    }

    void configure(String server, String username) {
        baseUrl = normalizeBaseUrl(server);
        prefs.edit()
                .putString(KEY_SERVER, baseUrl)
                .putString(KEY_USERNAME, username == null ? "" : username)
                .commit();
    }

    void clearSession() {
        cookie = "";
        prefs.edit().remove(KEY_COOKIE).commit();
    }

    void login(String username, String password) throws Exception {
        JSONObject body = new JSONObject();
        body.put("username", username == null ? "" : username);
        body.put("password", password == null ? "" : password);
        ApiResponse r = request("POST", "/api/login", body, 15000);
        if (r.code < 200 || r.code >= 300) {
            throw new ApiException(r.code, extractError(r.body, "登录失败"));
        }
    }

    JSONObject getJson(String path) throws Exception {
        return getJson(path, 15000);
    }

    JSONObject getJson(String path, int timeoutMs) throws Exception {
        ApiResponse r = request("GET", path, null, Math.max(1000, timeoutMs));
        if (r.code == 401) {
            throw new ApiException(401, "登录已过期，请重新登录");
        }
        if (r.code < 200 || r.code >= 300) {
            throw new ApiException(r.code, extractError(r.body, "请求失败(" + r.code + ")"));
        }
        return parseJsonObject(r.body);
    }

    JSONObject postJson(String path, JSONObject body) throws Exception {
        ApiResponse r = request("POST", path, body, 15000);
        if (r.code == 401) {
            throw new ApiException(401, "登录已过期，请重新登录");
        }
        if (r.code < 200 || r.code >= 300) {
            throw new ApiException(r.code, extractError(r.body, "请求失败(" + r.code + ")"));
        }
        return parseJsonObject(r.body);
    }

    JSONObject deleteJson(String path) throws Exception {
        ApiResponse r = request("DELETE", path, null, 15000);
        if (r.code == 401) {
            throw new ApiException(401, "登录已过期，请重新登录");
        }
        if (r.code < 200 || r.code >= 300) {
            throw new ApiException(r.code, extractError(r.body, "删除失败(" + r.code + ")"));
        }
        if (r.body == null || r.body.trim().length() == 0) {
            return new JSONObject();
        }
        return parseJsonObject(r.body);
    }

    private static JSONObject parseJsonObject(String body) throws Exception {
        if (body == null || body.trim().length() == 0) {
            throw new ApiException(502, "服务器返回为空");
        }
        try {
            return new JSONObject(body);
        } catch (JSONException e) {
            // 不能把 JSONException 原文（包含整段响应体）抛给界面，否则会显示大段原始数据并卡死
            throw new ApiException(502, "服务器返回数据格式异常");
        }
    }

    /** 生成适合界面展示的简短错误信息（去掉换行并限制长度）。 */
    static String describeError(Throwable e, String fallback) {
        if (e == null) {
            return fallback;
        }
        String msg = e.getMessage();
        if (msg == null) {
            msg = fallback;
        }
        msg = msg.replace('\r', ' ').replace('\n', ' ').trim();
        if (msg.length() > 120) {
            msg = msg.substring(0, 120) + "…";
        }
        return msg.length() == 0 ? fallback : msg;
    }

    private static String extractError(String body, String fallback) {
        try {
            JSONObject j = new JSONObject(body);
            if (j.has("error")) {
                return j.optString("error", fallback);
            }
            if (j.optJSONObject("error") != null) {
                return j.optJSONObject("error").optString("message", fallback);
            }
        } catch (Exception ignored) {
        }
        return fallback;
    }

    ApiResponse request(String method, String path, JSONObject body, int timeoutMs) throws Exception {
        String url = normalizeBaseUrl(baseUrl) + path;
        long startAt = System.currentTimeMillis();
        HttpURLConnection conn = null;
        boolean reusable = false;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setRequestMethod(method);
            conn.setConnectTimeout(Math.min(timeoutMs, 10000));
            conn.setReadTimeout(timeoutMs);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", userAgent);
            conn.setRequestProperty("Accept", "application/json");
            if (cookie != null && cookie.length() > 0) {
                conn.setRequestProperty("Cookie", "auth=" + cookie);
            }
            if (body != null) {
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                byte[] payload = body.toString().getBytes("UTF-8");
                conn.setFixedLengthStreamingMode(payload.length);
                OutputStream os = conn.getOutputStream();
                try {
                    os.write(payload);
                    os.flush();
                } finally {
                    try { os.close(); } catch (Exception ignored) { }
                }
            }
            int code = conn.getResponseCode();
            captureCookie(conn);
            InputStream is = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
            String text = readTextStrict(is, MAX_JSON_BYTES);
            reusable = true;
            long ms = System.currentTimeMillis() - startAt;
            if (code >= 200 && code < 300) {
                AppLog.i("Http", method + " " + shortenPath(path) + " -> " + code + " " + ms + "ms");
            } else {
                AppLog.w("Http", method + " " + shortenPath(path) + " -> " + code + " " + ms
                        + "ms body=" + logPreview(text));
            }
            return new ApiResponse(code, text);
        } catch (Exception e) {
            AppLog.w("Http", method + " " + shortenPath(path) + " 失败 "
                    + (System.currentTimeMillis() - startAt) + "ms: " + describeError(e, "网络错误"));
            throw e;
        } finally {
            // 成功读完响应后不主动断开，交给 HttpURLConnection 复用连接池（海报批量加载少做 TLS 握手）
            if (conn != null && !reusable) {
                try { conn.disconnect(); } catch (Exception ignored) { }
            }
        }
    }

    private static String shortenPath(String path) {
        if (path == null) {
            return "";
        }
        String s = path.trim();
        if (s.length() > 120) {
            s = s.substring(0, 120) + "…";
        }
        return s;
    }

    private static String logPreview(String text) {
        if (text == null) {
            return "";
        }
        String s = text.replace('\r', ' ').replace('\n', ' ').trim();
        if (s.length() > 100) {
            s = s.substring(0, 100) + "…";
        }
        return s;
    }

    private void captureCookie(HttpURLConnection conn) {
        try {
            Map<String, List<String>> headers = conn.getHeaderFields();
            for (Map.Entry<String, List<String>> entry : headers.entrySet()) {
                String name = entry.getKey();
                if (name == null || !name.equalsIgnoreCase("Set-Cookie")) {
                    continue;
                }
                List<String> values = entry.getValue();
                if (values == null) {
                    continue;
                }
                for (String value : values) {
                    if (value == null || !value.startsWith("auth=")) {
                        continue;
                    }
                    int end = value.indexOf(';');
                    String v = end > 0 ? value.substring(5, end) : value.substring(5);
                    if (v.length() > 0) {
                        cookie = v;
                        prefs.edit().putString(KEY_COOKIE, v).commit();
                    }
                }
            }
        } catch (Exception ignored) {
        }
    }

    void download(String path, File target, ProgressListener listener, CancelFlag cancel) throws Exception {
        String url = (path.startsWith("http://") || path.startsWith("https://"))
                ? path : normalizeBaseUrl(baseUrl) + path;
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);
        conn.setInstanceFollowRedirects(true);
        conn.setRequestProperty("User-Agent", userAgent);
        conn.setRequestProperty("Accept", "*/*");
        if (cookie != null && cookie.length() > 0) {
            conn.setRequestProperty("Cookie", "auth=" + cookie);
        }
        int code = conn.getResponseCode();
        captureCookie(conn);
        if (code < 200 || code >= 300) {
            String err = readText(conn.getErrorStream(), 4096);
            conn.disconnect();
            throw new ApiException(code, extractError(err, "下载失败 HTTP " + code));
        }
        long total = conn.getContentLength();
        InputStream is = conn.getInputStream();
        File parent = target.getParentFile();
        if (parent != null) {
            parent.mkdirs();
        }
        FileOutputStream fos = new FileOutputStream(target);
        byte[] buf = new byte[32768];
        long done = 0;
        int n;
        try {
            while ((n = is.read(buf)) != -1) {
                if (cancel != null && cancel.isCancelled()) {
                    throw new IllegalStateException("已取消下载");
                }
                fos.write(buf, 0, n);
                done += n;
                if (listener != null) {
                    listener.onProgress(done, total);
                }
            }
            fos.flush();
        } finally {
            try { fos.close(); } catch (Exception ignored) { }
            try { is.close(); } catch (Exception ignored) { }
            conn.disconnect();
        }
    }

    /** 下载图片等二进制内容（自动带 Cookie 与 UA，支持相对路径与绝对地址）。 */
    byte[] getBytes(String pathOrUrl, int timeoutMs) throws Exception {
        String path = pathOrUrl == null ? "" : pathOrUrl.trim();
        String url = (path.startsWith("http://") || path.startsWith("https://"))
                ? path : normalizeBaseUrl(baseUrl) + path;
        long startAt = System.currentTimeMillis();
        HttpURLConnection conn = null;
        boolean reusable = false;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(Math.min(timeoutMs, 10000));
            conn.setReadTimeout(timeoutMs);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", userAgent);
            conn.setRequestProperty("Accept", "image/*,*/*;q=0.8");
            if (cookie != null && cookie.length() > 0) {
                conn.setRequestProperty("Cookie", "auth=" + cookie);
            }
            int code = conn.getResponseCode();
            captureCookie(conn);
            if (code < 200 || code >= 300) {
                String err = readText(conn.getErrorStream(), 4096);
                throw new ApiException(code, extractError(err, "下载失败 HTTP " + code));
            }
            InputStream is = conn.getInputStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            int total = 0;
            int limit = 8 * 1024 * 1024;
            try {
                while ((n = is.read(buf)) != -1) {
                    total += n;
                    if (total > limit) {
                        throw new IllegalStateException("文件过大");
                    }
                    out.write(buf, 0, n);
                }
            } finally {
                try { is.close(); } catch (Exception ignored) { }
            }
            reusable = true;
            return out.toByteArray();
        } catch (Exception e) {
            AppLog.w("HttpImg", "GET " + AppLog.shortUrl(url) + " 失败 "
                    + (System.currentTimeMillis() - startAt) + "ms: " + describeError(e, "下载失败"));
            throw e;
        } finally {
            // 正常读取完成后保留连接给连接池复用；失败/中断时才关闭
            if (conn != null && !reusable) {
                try { conn.disconnect(); } catch (Exception ignored) { }
            }
        }
    }

    /** 读取完整响应文本；超过上限直接报错，绝不静默截断成非法 JSON。 */
    private static String readTextStrict(InputStream is, int limit) throws Exception {
        if (is == null) {
            return "";
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        int n;
        int total = 0;
        try {
            while ((n = is.read(buf)) != -1) {
                total += n;
                if (total > limit) {
                    throw new ApiException(413, "服务器返回数据过大");
                }
                out.write(buf, 0, n);
            }
        } finally {
            try { is.close(); } catch (Exception ignored) { }
        }
        return new String(out.toByteArray(), "UTF-8");
    }

    private static String readText(InputStream is, int limit) throws Exception {
        if (is == null) {
            return "";
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        int total = 0;
        try {
            while ((n = is.read(buf)) != -1) {
                total += n;
                if (total > limit) {
                    break;
                }
                out.write(buf, 0, n);
            }
        } finally {
            try { is.close(); } catch (Exception ignored) { }
        }
        return new String(out.toByteArray(), "UTF-8");
    }
}
