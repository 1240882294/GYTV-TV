package com.gytv.tv;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.Charset;

/**
 * GYTV-TV 独立网络客户端。
 * 仅依赖 Android 框架自带的 HttpURLConnection / org.json，可在 Android 4.0 (API 14) 上运行。
 * 本文件不与其他仓库共享，TV 端与手机端各自维护。
 */
final class ServerClient {

    private static final int CONNECT_TIMEOUT_MS = 8000;
    private static final int READ_TIMEOUT_MS = 12000;
    private static final int MAX_BODY_BYTES = 512 * 1024;

    private ServerClient() {
    }

    static String normalizeBaseUrl(String raw) {
        String value = raw == null ? "" : raw.trim();
        while (value.endsWith("/")) {
            value = value.substring(0, value.length() - 1);
        }
        if (value.length() > 0 && !value.startsWith("http://") && !value.startsWith("https://")) {
            value = "http://" + value;
        }
        return value;
    }

    static JSONObject getJson(String baseUrl, String path) throws Exception {
        String url = normalizeBaseUrl(baseUrl) + path;
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setRequestMethod("GET");
        connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
        connection.setReadTimeout(READ_TIMEOUT_MS);
        connection.setRequestProperty("Accept", "application/json");
        connection.setRequestProperty("User-Agent", "GYTV-TV/1.0");

        try {
            int status = connection.getResponseCode();
            InputStream stream = status >= 400 ? connection.getErrorStream() : connection.getInputStream();
            String body = readAll(stream, MAX_BODY_BYTES);
            if (status < 200 || status >= 300) {
                throw new IllegalStateException("HTTP " + status + ": " + body);
            }
            return new JSONObject(body);
        } finally {
            connection.disconnect();
        }
    }

    private static String readAll(InputStream stream, int limit) throws Exception {
        if (stream == null) {
            return "";
        }
        try {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[4096];
            int total = 0;
            int read;
            while ((read = stream.read(chunk)) != -1) {
                total += read;
                if (total > limit) {
                    throw new IllegalStateException("响应体过大");
                }
                buffer.write(chunk, 0, read);
            }
            return new String(buffer.toByteArray(), Charset.forName("UTF-8"));
        } finally {
            stream.close();
        }
    }
}
