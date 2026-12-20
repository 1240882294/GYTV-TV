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
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorCompletionService;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * TV 端「从云端记录起步 + 择优线路」实现（T2.3.0 对齐手机端 V1.5.4）：
 *   1. /api/detail 取当前源剧集地址，同时并行发起 /api/search 聚合其它源；
 *   2. 并发调用 /api/playback/probe 获取 证据等级/启动耗时/速度/延迟；
 *   3. 起播路径（find）采用「整体截止时间 + 早停」：已有可播线路后再收集约 0.7s 即结束，
 *      超时线路立即取消并保留原地址兜底，不再逐条累加等待（保证起播速度）；
 *   4. 手动「搜索所有源并测速」路径（searchAllAndProbe）：仅在播放页线路面板点击按钮时调用，
 *      放宽搜索等待、取消 6 条截断、对全部候选并发测速且不早停，按测速结果排序返回，
 *      由用户自行选择最快的线路（不影响起播速度）；
 *   5. 按服务端同款规则排序（src/lib/player/source-ranking.ts），返回最佳线路与候选列表。
 */
final class RouteFinder {

    private static final int MAX_ROUTES = 6;          // 起播快速路径的线路上限（保起播速度）
    private static final int MAX_ALL_ROUTES = 30;     // 手动全源测速上限（不做 6 条截断）
    private static final int PROBE_TIMEOUT_MS = 3500; // 旧版默认值；实际由 AppSettings 按缓冲模式传入
    private static final long SEARCH_WAIT_MS = 3000L; // 并行搜索最多等待时间，超时则放弃其它源直接用当前源
    private static final int CLIENT_SEARCH_BUDGET_MS = 2500; // T2.4.11：服务端 /api/search 总预算（留 1 秒给网络）
    private static final long SEARCH_ALL_WAIT_MS = 8000L; // 手动全源测速的搜索等待上限
    private static final int PROBE_THREADS_FAST = 3;  // 起播快速探测并发数
    private static final int PROBE_THREADS_ALL = 4;   // 手动全源测速并发数
    private static final long PROBE_SLACK_MS = 1500L; // 整体截止截止时间的额外余量
    private static final long PROBE_HTTP_SLACK_MS = 800L; // 探测 HTTP 超时 = 服务端预算 + 800ms 网络余量
    private static final long PROBE_GRACE_MS = 700L;  // 已有可播线路后再等待其它线路返回的时间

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
            return label(true);
        }

        String label(boolean withStatus) {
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
            if (withStatus) {
                if (hasError || "failed".equals(status)) {
                    sb.append(" · 不可用");
                } else if (savedSource) {
                    sb.append(" · 上次观看源");
                }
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

    private static boolean routeUsable(Route r) {
        if (r == null || r.hasError || "failed".equals(r.status)) {
            return false;
        }
        String url = (r.playbackUrl != null && r.playbackUrl.length() > 0) ? r.playbackUrl : r.episodeUrl;
        return url != null && url.length() > 0;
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
                     final int episodeIndex, final String searchTitle,
                     final int probeTimeoutMs, final boolean preferSavedSource,
                     final Callback callback) {
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() {
            @Override
            public void run() {
                final Result result = new Result();
                final AtomicBoolean cancelled = new AtomicBoolean(false);
                ExecutorService pool = null;
                final long startedAt = SystemClock.elapsedRealtime();
                try {
                    postProgress(main, callback, "读取剧集信息…");
                    final String keyword = pickKeyword(searchTitle, fallbackTitle);
                    final int timeoutBudget = Math.max(2000, probeTimeoutMs);
                    final int probeHttpTimeout = timeoutBudget + (int) PROBE_HTTP_SLACK_MS;
                    final String searchPath = keyword.length() == 0 ? ""
                            : "/api/search?q=" + ServerClient.enc(keyword)
                                    + "&adfilter=server&budgetMs=" + CLIENT_SEARCH_BUDGET_MS;

                    // 流水线（T2.4.11）：并行搜索与当前源探测同时进行，
                    // detail 一返回就开始探测当前源，搜索返回后再把其它候选加入探测池。
                    pool = Executors.newFixedThreadPool(MAX_ROUTES + 1);
                    final ExecutorCompletionService<Object> ecs =
                            new ExecutorCompletionService<Object>(pool);
                    int pending = 0;
                    boolean searchSettled = keyword.length() == 0;
                    if (searchPath.length() > 0) {
                        pending++;
                        ecs.submit(new Callable<Object>() {
                            @Override
                            public Object call() {
                                try {
                                    return new SearchTaskResult(
                                            client.getJson(searchPath, (int) SEARCH_WAIT_MS + 500), null);
                                } catch (Exception e) {
                                    return new SearchTaskResult(null, e);
                                }
                            }
                        });
                    }

                    JSONObject detail = client.getJson("/api/detail?source=" + ServerClient.enc(source)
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
                    final int target = Math.min(Math.max(1, episodeIndex), episodes.length());
                    final Route saved = new Route();
                    saved.source = source;
                    saved.sourceName = result.sourceName;
                    saved.id = id;
                    saved.episodeUrl = episodes.optString(target - 1, "");
                    saved.savedSource = true;
                    saved.playbackUrl = saved.episodeUrl;
                    result.routes.add(saved);

                    pending++;
                    ecs.submit(new Callable<Object>() {
                        @Override
                        public Object call() {
                            probeOne(client, saved, timeoutBudget, probeHttpTimeout, cancelled);
                            return saved;
                        }
                    });
                    AppLog.i("Router", "detail就绪 第" + episodeIndex + "集 立即探测当前源 source=" + source
                            + " 并行搜索=" + (searchPath.length() > 0));
                    postProgress(main, callback, "测速择优（当前源 + 并行搜索其它源）…");

                    long deadline = SystemClock.elapsedRealtime() + timeoutBudget + PROBE_SLACK_MS;
                    long graceDeadline = 0L;
                    boolean playableFound = false;
                    boolean savedSettled = false;
                    int probedCount = 0;
                    while (pending > 0) {
                        long now = SystemClock.elapsedRealtime();
                        long limit = graceDeadline > 0L && graceDeadline < deadline ? graceDeadline : deadline;
                        long wait = limit - now;
                        if (wait <= 0) {
                            break;
                        }
                        Future<Object> f;
                        try {
                            f = ecs.poll(wait, TimeUnit.MILLISECONDS);
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                            break;
                        }
                        if (f == null) {
                            continue;
                        }
                        Object done = null;
                        try {
                            done = f.get();
                        } catch (Exception ignored) {
                        }
                        pending--;
                        if (done instanceof SearchTaskResult) {
                            searchSettled = true;
                            SearchTaskResult sr = (SearchTaskResult) done;
                            if (sr.error != null) {
                                AppLog.w("Router", "并行搜索超时/失败 第" + episodeIndex + "集 "
                                        + (sr.error.getMessage() == null ? "timeout" : sr.error.getMessage()));
                            }
                            if (sr.json != null) {
                                List<Route> extra = parseCandidates(sr.json, result.title, keyword,
                                        result.year, target, source);
                                int added = 0;
                                for (Route r : extra) {
                                    if (result.routes.size() >= MAX_ROUTES) {
                                        break;
                                    }
                                    result.routes.add(r);
                                    added++;
                                    pending++;
                                    final Route candidate = r;
                                    ecs.submit(new Callable<Object>() {
                                        @Override
                                        public Object call() {
                                            probeOne(client, candidate, timeoutBudget, probeHttpTimeout, cancelled);
                                            return candidate;
                                        }
                                    });
                                }
                                AppLog.i("Router", "并行搜索返回 第" + episodeIndex + "集 新增候选=" + added
                                        + " 共" + result.routes.size() + "条");
                            }
                            if (playableFound && !preferSavedSource && graceDeadline == 0L) {
                                graceDeadline = SystemClock.elapsedRealtime() + PROBE_GRACE_MS;
                            }
                        } else if (done instanceof Route) {
                            Route settled = (Route) done;
                            probedCount++;
                            if (settled == saved || settled.savedSource) {
                                savedSettled = true;
                            }
                            if (tier(settled) <= 1) {
                                playableFound = true;
                            }
                            if (preferSavedSource && settled == saved) {
                                if (routeUsable(saved)) {
                                    AppLog.i("Router", "沿用上次线路可用 第" + episodeIndex + "集 -> "
                                            + saved.source + " 状态=" + saved.status + " 提前结束等待");
                                    break;
                                }
                                AppLog.i("Router", "上次线路不可用 第" + episodeIndex + "集 -> "
                                        + saved.source + " 状态=" + saved.status + " 原因="
                                        + (saved.failureKind.length() > 0 ? saved.failureKind : "failed")
                                        + " 继续等待其它候选");
                            }
                            if (playableFound && searchSettled && graceDeadline == 0L) {
                                graceDeadline = SystemClock.elapsedRealtime() + PROBE_GRACE_MS;
                            }
                        }
                    }

                    Collections.sort(result.routes, new Comparator<Route>() {
                        @Override
                        public int compare(Route a, Route b) {
                            return compareRoutes(a, b);
                        }
                    });
                    Route best = null;
                    if (preferSavedSource) {
                        // 优先沿用上一次线路（最近播放 / 自动下一集 / 切换选集），不可用时再按测速择优回退
                        for (Route r : result.routes) {
                            if (r.savedSource && routeUsable(r)) {
                                best = r;
                                break;
                            }
                        }
                    }
                    if (best == null) {
                        for (Route r : result.routes) {
                            if (routeUsable(r)) {
                                best = r;
                                break;
                            }
                        }
                    }
                    if (best == null) {
                        // 全部探测失败/超时：仍用原始地址兜底尝试一次，起播失败时客户端会自动搜索其它片源
                        for (Route r : result.routes) {
                            if (r.savedSource) {
                                best = r;
                                break;
                            }
                        }
                    }
                    if (best == null && !result.routes.isEmpty()) {
                        best = result.routes.get(0);
                    }
                    if (best != null && (best.playbackUrl == null || best.playbackUrl.length() == 0)) {
                        best.playbackUrl = best.episodeUrl;
                    }
                    AppLog.i("Router", (preferSavedSource ? "优先沿用上次线路" : "按测速择优")
                            + " -> " + (best == null ? "无" : best.source) + " 共" + result.routes.size()
                            + "条 探测=" + probedCount + " 耗时="
                            + (SystemClock.elapsedRealtime() - startedAt) + "ms"
                            + (preferSavedSource ? " 上次线路可用=" + routeUsable(saved) : ""));
                    result.best = best;
                } catch (Exception e) {
                    result.error = ServerClient.describeError(e, "加载失败");
                } finally {
                    cancelled.set(true);
                    if (pool != null) {
                        pool.shutdownNow();
                    }
                }
                postDone(main, callback, result);
            }
        }).start();
    }

    /** 搜索结果任务包装：与线路探测任务共用一个完成队列 */
    private static final class SearchTaskResult {
        final JSONObject json;
        final Exception error;

        SearchTaskResult(JSONObject json, Exception error) {
            this.json = json;
            this.error = error;
        }
    }

    /**
     * 手动「搜索所有源并测速」（V1.5.4）：仅由播放页线路面板的按钮触发，不影响起播速度。
     * 与 find() 的区别：不做 6 条截断、搜索等待放宽到 8 秒、全部候选并发测速且不早停，
     * 结果按测速排序返回给面板气泡展示，由用户自行选择最快的线路。
     */
    static void searchAllAndProbe(final ServerClient client, final String source, final String id,
                                  final String fallbackTitle, final String fallbackYear,
                                  final int episodeIndex, final String searchTitle,
                                  final List<Route> knownRoutes, final int probeTimeoutMs,
                                  final Callback callback) {
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() {
            @Override
            public void run() {
                final Result result = new Result();
                try {
                    postProgress(main, callback, "读取剧集信息…");
                    JSONObject detail = client.getJson("/api/detail?source=" + ServerClient.enc(source)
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
                    saved.playbackUrl = saved.episodeUrl;
                    result.routes.add(saved);

                    postProgress(main, callback, "搜索所有片源…");
                    String keyword = pickKeyword(searchTitle, fallbackTitle);
                    String q = (result.title != null && result.title.trim().length() > 0)
                            ? result.title.trim() : keyword;
                    if (q.length() > 0) {
                        try {
                            JSONObject search = client.getJson(
                                    "/api/search?q=" + ServerClient.enc(q) + "&adfilter=server&budgetMs="
                                          + (int) SEARCH_ALL_WAIT_MS,
                                    (int) SEARCH_ALL_WAIT_MS + 1000);
                            List<Route> extra = parseCandidates(search, result.title, keyword,
                                    result.year, target, source, MAX_ALL_ROUTES);
                            for (Route r : extra) {
                                if (result.routes.size() >= MAX_ALL_ROUTES) {
                                    break;
                                }
                                result.routes.add(r);
                            }
                        } catch (Exception ignored) {
                            // 全源搜索失败时仍保留已知线路继续测速
                        }
                    }
                    if (knownRoutes != null) {
                        for (Route old : knownRoutes) {
                            if (old == null || old.source == null || old.source.length() == 0) {
                                continue;
                            }
                            boolean exists = false;
                            for (Route r : result.routes) {
                                if (old.source.equals(r.source)) {
                                    exists = true;
                                    break;
                                }
                            }
                            if (!exists && result.routes.size() < MAX_ALL_ROUTES) {
                                Route copy = new Route();
                                copy.source = old.source;
                                copy.sourceName = old.sourceName;
                                copy.id = old.id;
                                copy.episodeUrl = old.episodeUrl;
                                copy.playbackUrl = (old.playbackUrl != null && old.playbackUrl.length() > 0)
                                        ? old.playbackUrl : old.episodeUrl;
                                copy.quality = old.quality;
                                copy.savedSource = old.savedSource;
                                result.routes.add(copy);
                            }
                        }
                    }

                    postProgress(main, callback, "测速中（" + result.routes.size() + " 条线路）…");
                    probeAll(client, result.routes, Math.max(2000, probeTimeoutMs),
                            PROBE_THREADS_ALL, false);

                    Collections.sort(result.routes, new Comparator<Route>() {
                        @Override
                        public int compare(Route a, Route b) {
                            return compareRoutes(a, b);
                        }
                    });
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
                    if (best == null && !result.routes.isEmpty()) {
                        best = result.routes.get(0);
                    }
                    if (best != null && (best.playbackUrl == null || best.playbackUrl.length() == 0)) {
                        best.playbackUrl = best.episodeUrl;
                    }
                    result.best = best;
                } catch (Exception e) {
                    result.error = ServerClient.describeError(e, "搜索测速失败");
                }
                postDone(main, callback, result);
            }
        }).start();
    }

    private static String pickKeyword(String searchTitle, String fallbackTitle) {
        if (searchTitle != null && searchTitle.trim().length() > 0) {
            return searchTitle.trim();
        }
        if (fallbackTitle != null && fallbackTitle.trim().length() > 0) {
            return fallbackTitle.trim();
        }
        return "";
    }

    private static List<Route> parseCandidates(JSONObject search, String title, String altTitle,
                                               String year, int targetEpisode, String savedSource) {
        return parseCandidates(search, title, altTitle, year, targetEpisode, savedSource, MAX_ROUTES - 1);
    }

    private static List<Route> parseCandidates(JSONObject search, String title, String altTitle,
                                               String year, int targetEpisode, String savedSource,
                                               int maxRoutes) {
        List<Route> list = new ArrayList<Route>();
        if (search == null) {
            return list;
        }
        JSONArray results = search.optJSONArray("results");
        if (results == null) {
            return list;
        }
        String normTitle = HistoryRecord.normalizeTitle(title == null ? "" : title);
        String normAlt = HistoryRecord.normalizeTitle(altTitle == null ? "" : altTitle);
        String normYear = HistoryRecord.normalizeYear(year == null ? "" : year);
        Set<String> seenSources = new HashSet<String>();
        seenSources.add(savedSource);
        for (int i = 0; i < results.length() && list.size() < maxRoutes; i++) {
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
            boolean titleMatch = titleCompatible(normResultTitle, normTitle)
                    || (normAlt.length() > 0 && titleCompatible(normResultTitle, normAlt));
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
            route.playbackUrl = url;
            seenSources.add(rSource);
            list.add(route);
        }
        return list;
    }

    private static boolean titleCompatible(String a, String b) {
        if (a.length() == 0 || b.length() == 0) {
            return false;
        }
        return a.equals(b) || a.contains(b) || b.contains(a);
    }

    private static void probeAll(final ServerClient client, final List<Route> routes,
                                 final int probeTimeoutMs, int maxThreads, final boolean earlyStop) {
        if (routes.isEmpty()) {
            return;
        }
        for (Route r : routes) {
            if (r.playbackUrl == null || r.playbackUrl.length() == 0) {
                r.playbackUrl = r.episodeUrl;
            }
        }
        int threads = Math.max(1, Math.min(maxThreads, routes.size()));
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        ExecutorCompletionService<Route> ecs = new ExecutorCompletionService<Route>(pool);
        final int httpTimeoutMs = probeTimeoutMs + (int) PROBE_SLACK_MS;
        for (final Route route : routes) {
            ecs.submit(new Callable<Route>() {
                @Override
                public Route call() {
                    probeOne(client, route, probeTimeoutMs, httpTimeoutMs);
                    return route;
                }
            });
        }
        long deadline = SystemClock.elapsedRealtime() + probeTimeoutMs + PROBE_SLACK_MS;
        long graceDeadline = 0L;
        int remaining = routes.size();
        while (remaining > 0) {
            long now = SystemClock.elapsedRealtime();
            long limit = (graceDeadline > 0 && graceDeadline < deadline) ? graceDeadline : deadline;
            long wait = limit - now;
            if (wait <= 0) {
                break;
            }
            Future<Route> f;
            try {
                f = ecs.poll(wait, TimeUnit.MILLISECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
            if (f == null) {
                break;
            }
            remaining--;
            try {
                Route done = f.get();
                if (earlyStop && done != null && graceDeadline == 0L && tier(done) <= 1) {
                    // 已有可播放线路：其余线路最多再等 PROBE_GRACE_MS，避免被慢线路拖住
                    graceDeadline = SystemClock.elapsedRealtime() + PROBE_GRACE_MS;
                }
            } catch (Exception ignored) {
            }
        }
        pool.shutdownNow();
    }

    private static void probeOne(ServerClient client, Route route, int probeTimeoutMs, int httpTimeoutMs) {
        probeOne(client, route, probeTimeoutMs, httpTimeoutMs, null);
    }

    private static void probeOne(ServerClient client, Route route, int probeTimeoutMs, int httpTimeoutMs,
                                 AtomicBoolean cancelled) {
        try {
            JSONObject p = client.getJson(
                    "/api/playback/probe?url=" + ServerClient.enc(route.episodeUrl)
                            + "&source=" + ServerClient.enc(route.source)
                            + "&timeoutMs=" + probeTimeoutMs,
                    httpTimeoutMs);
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
            if (cancelled == null || !cancelled.get()) {
                AppLog.w("Router", "探测失败 " + route.source + "/" + route.sourceName + " : "
                        + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()));
            }
            route.hasError = true;
            route.status = "failed";
            route.failureKind = "network";
            if (route.playbackUrl == null || route.playbackUrl.length() == 0) {
                route.playbackUrl = route.episodeUrl;
            }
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
