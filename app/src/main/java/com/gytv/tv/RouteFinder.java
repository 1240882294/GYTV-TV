package com.gytv.tv;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * 原生端「从云端记录起步 + 择优线路」实现：
 *   1. /api/detail 取当前源剧集地址；
 *   2. /api/search 聚合其它源，筛选同标题同年份的候选；
 *   3. 并发调用 /api/playback/probe 获取 证据等级/启动耗时/速度/延迟；
 *   4. 按服务端同款规则排序（src/lib/player/source-ranking.ts），返回最佳线路与候选列表。
 */
final class RouteFinder {

    private static final int MAX_ROUTES = 6;
    /** 默认探测超时；实际值由调用方按「设置-缓冲模式」传入（standard 6000 / enhanced 7500 / max 9000）。 */
    private static final int DEFAULT_PROBE_TIMEOUT_MS = 6000;

    static final class Route {
        String source;
        String sourceName;
        String id;
        String episodeUrl;
        String playbackUrl;
        String quality = "未知";
        String status = "";
        String failureKind = "";
        double speedKBps;
        int startupTimeMs;
        int pingTime;
        boolean playable;
        boolean hasError;
        boolean savedSource;

        String label() {
            StringBuilder sb = new StringBuilder();
            sb.append(sourceName == null || sourceName.length() == 0 ? source : sourceName);
            if (quality != null && quality.length() > 0 && !"未知".equals(quality)) {
                sb.append(" · ").append(quality);
            }
            if (speedKBps > 0) {
                sb.append(String.format(" · %.2fMB/s", speedKBps / 1024.0));
            }
            if (startupTimeMs > 0) {
                sb.append(" · 首片").append(startupTimeMs).append("ms");
            }
            if (hasError || "failed".equals(status)) {
                sb.append(" · 不可用");
            } else if (savedSource) {
                sb.append(" · 上次观看源");
            }
            return sb.toString();
        }
    }

    static final class Result {
        String title = "";
        String year = "";
        String cover = "";
        String sourceName = "";
        int totalEpisodes = 1;
        List<Route> routes = new ArrayList<Route>();
        Route best;
        String error;
    }

    interface Callback {
        void onProgress(String message);

        void onDone(Result result);
    }

    static int tier(Route r) {
        if (r == null) {
            return 4;
        }
        if (r.hasError || "failed".equals(r.status)) {
            return 5;
        }
        if (r.speedKBps > 0) {
            return 0;
        }
        if ("ok".equals(r.status) && r.playable) {
            return 1;
        }
        if ("partial".equals(r.status) || r.pingTime > 0) {
            return 2;
        }
        return 3;
    }

    static int compareRoutes(Route a, Route b) {
        int tierDiff = tier(a) - tier(b);
        if (tierDiff != 0) {
            return tierDiff;
        }
        long sa = a.startupTimeMs > 0 ? a.startupTimeMs : Long.MAX_VALUE;
        long sb = b.startupTimeMs > 0 ? b.startupTimeMs : Long.MAX_VALUE;
        if (Math.abs(sa - sb) > 750) {
            return sa < sb ? -1 : 1;
        }
        if (a.speedKBps != b.speedKBps) {
            return a.speedKBps > b.speedKBps ? -1 : 1;
        }
        int pa = a.pingTime > 0 ? a.pingTime : Integer.MAX_VALUE;
        int pb = b.pingTime > 0 ? b.pingTime : Integer.MAX_VALUE;
        if (pa != pb) {
            return pa < pb ? -1 : 1;
        }
        if (sa != sb) {
            return sa < sb ? -1 : 1;
        }
        if (a.savedSource != b.savedSource) {
            return a.savedSource ? -1 : 1;
        }
        return 0;
    }

    static void find(final ServerClient client, final String source, final String id,
                     final String fallbackTitle, final String fallbackYear,
                     final int episodeIndex, final String searchTitle, final Callback callback) {
        find(client, source, id, fallbackTitle, fallbackYear, episodeIndex, searchTitle,
                DEFAULT_PROBE_TIMEOUT_MS, callback);
    }

    static void find(final ServerClient client, final String source, final String id,
                     final String fallbackTitle, final String fallbackYear,
                     final int episodeIndex, final String searchTitle,
                     final int probeTimeoutMs, final Callback callback) {
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() {
            @Override
            public void run() {
                final Result result = new Result();
                try {
                    postProgress(main, callback, "读取剧集信息…");
                    JSONObject detail = client.getJson(
                            "/api/detail?source=" + ServerClient.enc(source)
                                    + "&id=" + ServerClient.enc(id) + "&adfilter=server");
                    result.title = detail.optString("title", fallbackTitle == null ? "" : fallbackTitle);
                    result.year = detail.optString("year", fallbackYear == null ? "" : fallbackYear);
                    result.cover = detail.optString("poster", "");
                    result.sourceName = detail.optString("source_name", source);
                    JSONArray episodes = detail.optJSONArray("episodes");
                    if (episodes == null || episodes.length() == 0) {
                        result.error = "该源没有可播放地址";
                        postDone(main, callback, result);
                        return;
                    }
                    result.totalEpisodes = episodes.length();
                    int target = Math.min(Math.max(1, episodeIndex), episodes.length());
                    Route saved = new Route();
                    saved.source = source;
                    saved.sourceName = result.sourceName;
                    saved.id = id;
                    saved.episodeUrl = episodes.optString(target - 1, "");
                    saved.savedSource = true;
                    result.routes.add(saved);

                    postProgress(main, callback, "聚合其它片源…");
                    try {
                        List<Route> extra = searchCandidates(client, result.title, result.year, target, source);
                        for (Route r : extra) {
                            if (result.routes.size() >= MAX_ROUTES) {
                                break;
                            }
                            result.routes.add(r);
                        }
                    } catch (Exception ignored) {
                        // 聚合失败时仍使用云端记录的原播放源
                    }

                    postProgress(main, callback, "测速择优（" + result.routes.size() + " 条线路）…");
                    probeAll(client, result.routes, Math.max(2000, probeTimeoutMs));

                    Collections.sort(result.routes, new Comparator<Route>() {
                        @Override
                        public int compare(Route a, Route b) {
                            return compareRoutes(a, b);
                        }
                    });
                    if (!result.routes.isEmpty()) {
                        // 优先选择探测成功（未标记失败）的线路；全部失败/超时时优先云端记录原播放源，避免卡在无效线路
                        Route best = null;
                        for (Route r : result.routes) {
                            if (!r.hasError && !"failed".equals(r.status)) {
                                best = r;
                                break;
                            }
                        }
                        if (best == null) {
                            for (Route r : result.routes) {
                                if (r.savedSource) {
                                    best = r;
                                    break;
                                }
                            }
                        }
                        if (best == null) {
                            best = result.routes.get(0);
                        }
                        best.playbackUrl = best.playbackUrl == null ? "" : best.playbackUrl;
                        if (best.playbackUrl.length() == 0) {
                            best.playbackUrl = best.episodeUrl;
                        }
                        result.best = best;
                    }
                } catch (Exception e) {
                    result.error = e.getMessage() == null ? "加载失败" : e.getMessage();
                }
                postDone(main, callback, result);
            }
        }).start();
    }

    private static List<Route> searchCandidates(ServerClient client, String title, String year,
                                                int targetEpisode, String savedSource) throws Exception {
        List<Route> list = new ArrayList<Route>();
        String query = title == null ? "" : title.trim();
        if (query.length() == 0) {
            return list;
        }
        JSONObject search = client.getJson("/api/search?q=" + ServerClient.enc(query) + "&adfilter=server");
        JSONArray results = search.optJSONArray("results");
        if (results == null) {
            return list;
        }
        String normTitle = HistoryRecord.normalizeTitle(title);
        String normYear = HistoryRecord.normalizeYear(year);
        Set<String> seenSources = new HashSet<String>();
        seenSources.add(savedSource);
        for (int i = 0; i < results.length() && list.size() < MAX_ROUTES - 1; i++) {
            JSONObject item = results.optJSONObject(i);
            if (item == null) {
                continue;
            }
            String rSource = item.optString("source", "");
            if (rSource.length() == 0 || "private_library".equals(rSource) || seenSources.contains(rSource)) {
                continue;
            }
            String rTitle = item.optString("title", "");
            String normResultTitle = HistoryRecord.normalizeTitle(rTitle);
            if (normResultTitle.length() == 0) {
                continue;
            }
            boolean titleMatch = normResultTitle.equals(normTitle)
                    || normResultTitle.contains(normTitle)
                    || normTitle.contains(normResultTitle);
            if (!titleMatch) {
                continue;
            }
            String resultYear = HistoryRecord.normalizeYear(item.optString("year", ""));
            if (!"unknown".equals(normYear) && !"unknown".equals(resultYear) && !normYear.equals(resultYear)) {
                continue;
            }
            JSONArray eps = item.optJSONArray("episodes");
            if (eps == null || eps.length() < targetEpisode) {
                continue;
            }
            String url = eps.optString(targetEpisode - 1, "");
            if (url == null || url.length() == 0) {
                continue;
            }
            Route route = new Route();
            route.source = rSource;
            route.sourceName = item.optString("source_name", rSource);
            route.id = item.optString("id", "");
            route.episodeUrl = url;
            seenSources.add(rSource);
            list.add(route);
        }
        return list;
    }

    private static void probeAll(final ServerClient client, final List<Route> routes,
                                 final int probeTimeoutMs) {
        if (routes.isEmpty()) {
            return;
        }
        for (Route route : routes) {
            if (route.playbackUrl == null || route.playbackUrl.length() == 0) {
                route.playbackUrl = route.episodeUrl;
            }
        }
        // 并发探测使用「整体截止时间」：不再按线路数逐个累加等待，超时线路直接放弃探测并用原始地址兜底
        final long deadline = SystemClock.elapsedRealtime() + probeTimeoutMs + 2500L;
        ExecutorService pool = Executors.newFixedThreadPool(Math.min(3, Math.max(1, routes.size())));
        List<Future<?>> futures = new ArrayList<Future<?>>();
        for (final Route route : routes) {
            futures.add(pool.submit(new Runnable() {
                @Override
                public void run() {
                    probeOne(client, route, probeTimeoutMs);
                }
            }));
        }
        for (Future<?> f : futures) {
            long remain = deadline - SystemClock.elapsedRealtime();
            if (remain <= 0) {
                f.cancel(true);
                continue;
            }
            try {
                f.get(remain, TimeUnit.MILLISECONDS);
            } catch (Exception ignored) {
                f.cancel(true);
            }
        }
        pool.shutdownNow();
    }

    private static void probeOne(ServerClient client, Route route, int probeTimeoutMs) {
        // 先写入兜底地址：探测超时/被取消时该线路仍可直接用于起播
        if (route.playbackUrl == null || route.playbackUrl.length() == 0) {
            route.playbackUrl = route.episodeUrl;
        }
        try {
            JSONObject p = client.getJson(
                    "/api/playback/probe?url=" + ServerClient.enc(route.episodeUrl)
                            + "&source=" + ServerClient.enc(route.source)
                            + "&timeoutMs=" + probeTimeoutMs,
                    probeTimeoutMs + 2500);
            String playback = p.optString("playbackUrl", "");
            if (playback.length() == 0) {
                playback = p.optString("resolvedUrl", "");
            }
            if (playback.length() == 0) {
                playback = route.episodeUrl;
            }
            route.playbackUrl = playback;
            route.quality = p.optString("quality", "未知");
            route.status = p.optString("status", "");
            route.failureKind = p.optString("failureKind", "");
            route.speedKBps = p.optDouble("speedKBps", 0);
            route.startupTimeMs = p.optInt("startupTimeMs", 0);
            route.pingTime = p.optInt("pingTime", 0);
            route.playable = p.optBoolean("playable", false);
            route.hasError = p.optBoolean("hasError", p.optBoolean("has_error", false))
                    || "failed".equals(route.status);
        } catch (Exception e) {
            route.hasError = true;
            route.status = "failed";
            route.failureKind = "network";
            route.playbackUrl = route.episodeUrl;
        }
    }

    private static void postProgress(final Handler main, final Callback cb, final String message) {
        main.post(new Runnable() {
            @Override
            public void run() {
                cb.onProgress(message);
            }
        });
    }

    private static void postDone(final Handler main, final Callback cb, final Result result) {
        main.post(new Runnable() {
            @Override
            public void run() {
                cb.onDone(result);
            }
        });
    }
}
