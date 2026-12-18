package com.gytv.tv;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * TV 端首页热门数据（GET /api/home）：
 *  hotMovies 热门电影 / hotTvShows 热门剧集 / hotVarietyShows 热门综艺 / bangumiToday 今日新番
 */
final class HomeFeed {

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
        return parse(client.getJson("/api/home?limit=" + limit));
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
