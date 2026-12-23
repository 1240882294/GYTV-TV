package com.gytv.tv;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * TV 端首页热门数据（GET /api/home）：
 *  hotMovies 热门电影 / hotTvShows 热门剧集 / hotVarietyShows 热门综艺 / bangumiToday 今日新番
 *
 * T2.4.7：公共首页数据（所有账号/终端共用同一份）拉取成功后固化到本地
 * files/home_snapshot_v1.json，启动或切换账号时先读本地快照秒开，再向服务器刷新。
 *
 * T2.4.18：与手机端 V1.5.28 一致，请求带 region=cn，热门电影 / 热门剧集只取豆瓣
 * 地区含「中国大陆」的条目（排除美剧、韩剧等）；本地快照升级为 home_snapshot_v2.json，
 * 旧快照不再读取，避免展示升级前的非大陆数据。
 */
final class HomeFeed {

    private static final String SNAPSHOT_FILE = "home_snapshot_v2.json";

    static final class Item {
        String id = "";
        String title = "";
        String poster = "";
        String posterProxy = "";
        String rate = "";
        String year = "";
        boolean fromDouban;

        /** 客户端可直接请求的海报地址：优先服务端图片代理 */
        String bestPoster() {
            if (posterProxy != null && posterProxy.length() > 0) {
                return posterProxy;
            }
            return poster;
        }
    }

    static final class Page {
        final List<Item> hotMovies = new ArrayList<Item>();
        final List<Item> hotTvShows = new ArrayList<Item>();
        final List<Item> hotVarietyShows = new ArrayList<Item>();
        final List<Item> bangumiToday = new ArrayList<Item>();
        boolean cached;
        int cacheAgeSeconds;
    }

    private HomeFeed() {
    }

    static Page fetch(ServerClient client, int limit) throws Exception {
        return fetch(null, client, limit);
    }

    /** 从服务器获取公共首页数据；成功后把原始 JSON 固化到本地快照。 */
    static Page fetch(Context context, ServerClient client, int limit) throws Exception {
        JSONObject root = client.getJson("/api/home?limit=" + limit + "&region=cn");
        if (context != null) {
            saveLocal(context, root);
        }
        return parse(root);
    }

    /** 读取本地固化的公共首页数据快照（不存在/损坏返回 null）。 */
    static Page loadLocal(Context context) {
        JSONObject root = loadLocalRaw(context);
        if (root == null) {
            return null;
        }
        try {
            return parse(root);
        } catch (Exception e) {
            return null;
        }
    }

    private static JSONObject loadLocalRaw(Context context) {
        if (context == null) {
            return null;
        }
        File file = new File(context.getApplicationContext().getFilesDir(), SNAPSHOT_FILE);
        if (!file.exists() || file.length() < 16) {
            return null;
        }
        FileInputStream in = null;
        try {
            in = new FileInputStream(file);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
            }
            return new JSONObject(new String(out.toByteArray(), "UTF-8"));
        } catch (Exception e) {
            AppLog.w("Home", "读取本地首页快照失败: " + e.getClass().getSimpleName());
            return null;
        } finally {
            if (in != null) {
                try { in.close(); } catch (Exception ignored) { }
            }
        }
    }

    private static void saveLocal(Context context, JSONObject root) {
        if (context == null || root == null) {
            return;
        }
        File dir = context.getApplicationContext().getFilesDir();
        if (!dir.exists()) {
            dir.mkdirs();
        }
        File target = new File(dir, SNAPSHOT_FILE);
        File tmp = new File(dir, SNAPSHOT_FILE + ".part");
        FileOutputStream fos = null;
        try {
            fos = new FileOutputStream(tmp);
            fos.write(root.toString().getBytes("UTF-8"));
            fos.flush();
            try { fos.close(); } catch (Exception ignored) { }
            fos = null;
            if (target.exists()) {
                target.delete();
            }
            if (!tmp.renameTo(target)) {
                tmp.delete();
                AppLog.w("Home", "写入本地首页快照失败(重命名)");
            }
        } catch (Exception e) {
            AppLog.w("Home", "保存本地首页快照失败: " + e.getClass().getSimpleName());
            try { if (fos != null) fos.close(); } catch (Exception ignored) { }
            try { tmp.delete(); } catch (Exception ignored) { }
        }
    }

    static Page parse(JSONObject root) {
        Page page = new Page();
        page.cached = root.optBoolean("cached", false);
        page.cacheAgeSeconds = root.optInt("cacheAgeSeconds", 0);
        readItems(root.optJSONArray("hotMovies"), page.hotMovies, true);
        readItems(root.optJSONArray("hotTvShows"), page.hotTvShows, true);
        readItems(root.optJSONArray("hotVarietyShows"), page.hotVarietyShows, true);
        readItems(root.optJSONArray("bangumiToday"), page.bangumiToday, false);
        return page;
    }

    private static void readItems(JSONArray arr, List<Item> out, boolean fromDouban) {
        if (arr == null) {
            return;
        }
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) {
                continue;
            }
            Item item = new Item();
            item.id = o.optString("id", "");
            item.title = o.optString("title", "");
            item.poster = o.optString("poster", "");
            item.posterProxy = o.optString("posterProxy", "");
            item.rate = o.optString("rate", "");
            item.year = o.optString("year", "");
            item.fromDouban = fromDouban;
            if (item.title.length() > 0) {
                out.add(item);
            }
        }
    }
}
