package com.gytv.tv;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * TV 端详情页 v1.2.0：
 *  - 顶部：海报 + 标题/来源/年份/集数 + 评分 + 标签 + 剧情简介
 *  - 中部：演职员、精彩短评（/api/media/info）
 *  - 底部：从第 1 集择优播放 / 选集播放（/api/detail 拉取剧集列表）
 *  - 支持仅带片名进入（首页热门点击）：自动 /api/search 聚合匹配片源后再拉取剧集
 */
public class DetailActivity extends Activity {

    private ServerClient client;
    private String source = "";
    private String id = "";
    private String fallbackTitle = "";
    private String fallbackYear = "";
    private String doubanId = "";
    private String tmdbId = "";
    private String fallbackPoster = "";

    private TextView tvTitle;
    private TextView tvMeta;
    private TextView tvRating;
    private TextView tvTags;
    private TextView tvSummary;
    private TextView tvCastTitle;
    private TextView tvCast;
    private TextView tvCommentsTitle;
    private TextView tvStatus;
    private LinearLayout llComments;
    private TextView tvRecTitle;
    private View hsRecs;
    private LinearLayout llRecs;
    private ImageView ivPoster;
    private Button btnEpisodes;

    private final List<String> episodes = new ArrayList<String>();
    private final List<String> titles = new ArrayList<String>();
    private String detailTitle = "";
    private String detailYear = "";
    private String detailSourceName = "";
    private String detailPoster = "";
    private ProgramInfo info;
    private boolean detailLoaded = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        client = new ServerClient(this);
        source = safe(getIntent().getStringExtra("source"));
        id = safe(getIntent().getStringExtra("id"));
        fallbackTitle = safe(getIntent().getStringExtra("title"));
        fallbackYear = safe(getIntent().getStringExtra("year"));
        doubanId = safe(getIntent().getStringExtra("douban_id"));
        tmdbId = safe(getIntent().getStringExtra("tmdb_id"));
        fallbackPoster = safe(getIntent().getStringExtra("poster"));

        setContentView(R.layout.activity_detail);
        TvAnim.fadeIn(findViewById(R.id.root_detail), 0L, 240L);
        tvTitle = (TextView) findViewById(R.id.tv_title);
        tvMeta = (TextView) findViewById(R.id.tv_meta);
        tvRating = (TextView) findViewById(R.id.tv_rating);
        tvTags = (TextView) findViewById(R.id.tv_tags);
        tvSummary = (TextView) findViewById(R.id.tv_summary);
        tvCastTitle = (TextView) findViewById(R.id.tv_cast_title);
        tvCast = (TextView) findViewById(R.id.tv_cast);
        tvCommentsTitle = (TextView) findViewById(R.id.tv_comments_title);
        tvStatus = (TextView) findViewById(R.id.tv_status);
        llComments = (LinearLayout) findViewById(R.id.ll_comments);
        tvRecTitle = (TextView) findViewById(R.id.tv_rec_title);
        hsRecs = findViewById(R.id.hs_recs);
        llRecs = (LinearLayout) findViewById(R.id.ll_recs);
        ivPoster = (ImageView) findViewById(R.id.iv_poster);
        btnEpisodes = (Button) findViewById(R.id.btn_episodes);
        Button btnBest = (Button) findViewById(R.id.btn_resume_best);

        tvTitle.setText(fallbackTitle);
        ImageLoader.load(this, client, fallbackPoster, ivPoster, dp(128), dp(182));

        findViewById(R.id.btn_back).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        TvAnim.focusScale(findViewById(R.id.btn_back));
        TvAnim.focusScale(btnBest);
        TvAnim.focusScale(btnEpisodes);
        btnBest.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (episodes.isEmpty()) {
                    tvStatus.setText(detailLoaded ? "没有可播放的剧集" : "剧集列表尚未加载完成");
                    return;
                }
                openPlayer(1, 0);
            }
        });
        btnEpisodes.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showEpisodePicker();
            }
        });

        loadProgramInfo();
        loadDetailAndEpisodes();
    }

    private static String safe(String v) {
        return v == null ? "" : v;
    }

    private static String normId(String v) {
        String s = safe(v).trim();
        if (s.length() == 0 || "0".equals(s) || "null".equalsIgnoreCase(s)) {
            return "";
        }
        return s;
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    // ==================== 节目信息 + 评论 ====================

    private void loadProgramInfo() {
        final String title = detailTitle.length() > 0 ? detailTitle : fallbackTitle;
        if (title.length() == 0 && doubanId.length() == 0) {
            return;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final ProgramInfo fetched = ProgramInfo.fetch(client, title, fallbackYear, doubanId, tmdbId);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (isFinishing()) {
                                return;
                            }
                            info = fetched;
                            renderInfo();
                        }
                    });
                } catch (Exception ignored) {
                    // 节目信息失败不影响选集播放
                }
            }
        }).start();
    }

    private void renderInfo() {
        if (info == null) {
            return;
        }
        if (info.title != null && info.title.length() > 0 && (detailTitle.length() == 0 || "".equals(detailTitle))) {
            tvTitle.setText(info.title);
        }
        String poster = info.bestPoster().length() > 0 ? info.bestPoster() : detailPoster;
        if (poster.length() == 0) {
            poster = fallbackPoster;
        }
        if (poster.length() > 0) {
            ImageLoader.load(this, client, poster, ivPoster, dp(128), dp(182));
        }
        if (info.year.length() > 0 && (fallbackYear.length() == 0 || "unknown".equals(fallbackYear))) {
            fallbackYear = info.year;
        }

        if (info.rating.length() > 0) {
            StringBuilder sb = new StringBuilder();
            sb.append("评分 ").append(info.rating);
            if (info.ratingCount > 0) {
                sb.append("  ·  ").append(info.ratingCount).append(" 人评价");
            }
            tvRating.setText(sb.toString());
            tvRating.setVisibility(View.VISIBLE);
        } else {
            tvRating.setVisibility(View.GONE);
        }

        if (!info.tags.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < info.tags.size(); i++) {
                if (i > 0) {
                    sb.append("  ·  ");
                }
                sb.append(info.tags.get(i));
            }
            tvTags.setText(sb.toString());
            tvTags.setVisibility(View.VISIBLE);
        } else {
            tvTags.setVisibility(View.GONE);
        }

        if (info.summary.length() > 0) {
            tvSummary.setText(info.summary);
            tvSummary.setVisibility(View.VISIBLE);
        }

        renderCast();
        renderComments();
        renderRecommends();
        renderMeta();
    }

    private void renderCast() {
        if (info == null) {
            return;
        }
        StringBuilder sb = new StringBuilder();
        if (!info.directors.isEmpty()) {
            sb.append("导演：");
            for (int i = 0; i < info.directors.size(); i++) {
                if (i > 0) {
                    sb.append(" / ");
                }
                sb.append(info.directors.get(i).name);
            }
        }
        if (!info.casts.isEmpty()) {
            if (sb.length() > 0) {
                sb.append("\n");
            }
            sb.append("主演：");
            int max = Math.min(info.casts.size(), 10);
            for (int i = 0; i < max; i++) {
                if (i > 0) {
                    sb.append("、");
                }
                ProgramInfo.Person p = info.casts.get(i);
                sb.append(p.name);
                if (p.role != null && p.role.length() > 0) {
                    sb.append("（").append(p.role).append("）");
                }
            }
        }
        if (sb.length() > 0) {
            tvCast.setText(sb.toString());
            tvCastTitle.setVisibility(View.VISIBLE);
            tvCast.setVisibility(View.VISIBLE);
        } else {
            tvCastTitle.setVisibility(View.GONE);
            tvCast.setVisibility(View.GONE);
        }
    }

    private void renderComments() {
        llComments.removeAllViews();
        if (info == null || info.comments.isEmpty()) {
            tvCommentsTitle.setText("精彩短评");
            return;
        }
        int total = Math.max(info.commentsTotal, info.comments.size());
        tvCommentsTitle.setText("精彩短评（" + total + "）");
        int max = Math.min(info.comments.size(), 8);
        for (int i = 0; i < max; i++) {
            ProgramInfo.Comment c = info.comments.get(i);
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(dp(14), dp(10), dp(14), dp(10));
            box.setBackgroundResource(R.drawable.card_bg);

            TextView header = new TextView(this);
            StringBuilder hs = new StringBuilder();
            hs.append(c.author);
            if (c.stars > 0) {
                hs.append("   ").append(ProgramInfo.stars(c.stars));
            }
            if (c.date != null && c.date.length() >= 10) {
                hs.append("   ").append(c.date.substring(0, 10));
            }
            header.setText(hs.toString());
            header.setTextColor(0xFFF5C451);
            header.setTextSize(14);
            box.addView(header);

            TextView body = new TextView(this);
            body.setText(c.content);
            body.setTextColor(0xFFE5EAF2);
            body.setTextSize(15);
            body.setLineSpacing(3f, 1f);
            body.setPadding(0, dp(4), 0, 0);
            box.addView(body);

            if (c.usefulCount > 0) {
                TextView useful = new TextView(this);
                useful.setText(c.usefulCount + " 人认为有用");
                useful.setTextColor(0xFF8A94A6);
                useful.setTextSize(12);
                useful.setPadding(0, dp(4), 0, 0);
                box.addView(useful);
            }

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(8);
            llComments.addView(box, lp);
        }
    }

    /** 相关推荐：横向海报卡片，点击进入对应节目详情页。 */
    private void renderRecommends() {
        if (llRecs == null || tvRecTitle == null || hsRecs == null) {
            return;
        }
        llRecs.removeAllViews();
        if (info == null || info.recommends.isEmpty()) {
            tvRecTitle.setVisibility(View.GONE);
            hsRecs.setVisibility(View.GONE);
            return;
        }
        int max = Math.min(info.recommends.size(), 10);
        for (int i = 0; i < max; i++) {
            final ProgramInfo.Recommend rec = info.recommends.get(i);
            View card = LayoutInflater.from(this).inflate(R.layout.item_poster, llRecs, false);
            TextView title = (TextView) card.findViewById(R.id.tv_poster_title);
            TextView meta = (TextView) card.findViewById(R.id.tv_poster_meta);
            ImageView poster = (ImageView) card.findViewById(R.id.iv_poster);
            title.setText(rec.title);
            meta.setText(rec.year == null ? "" : rec.year);
            ImageLoader.load(this, client, rec.poster, poster, dp(112), dp(158));
            TvAnim.focusScale(card);
            TvAnim.pressScale(card);
            card.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Intent intent = new Intent(DetailActivity.this, DetailActivity.class);
                    intent.putExtra("title", rec.title);
                    intent.putExtra("year", rec.year);
                    intent.putExtra("douban_id", rec.id);
                    intent.putExtra("poster", rec.poster);
                    startActivity(intent);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = dp(8);
            card.setLayoutParams(lp);
            llRecs.addView(card);
        }
        TvAnim.stagger(llRecs);
        tvRecTitle.setVisibility(View.VISIBLE);
        hsRecs.setVisibility(View.VISIBLE);
    }

    private void renderMeta() {
        StringBuilder meta = new StringBuilder();
        if (detailSourceName.length() > 0) {
            meta.append("片源：").append(detailSourceName);
        }
        String year = detailYear.length() > 0 && !"unknown".equals(detailYear) ? detailYear : fallbackYear;
        if (year.length() > 0 && !"unknown".equals(year)) {
            if (meta.length() > 0) {
                meta.append("  ·  ");
            }
            meta.append(year);
        }
        if (detailLoaded) {
            if (meta.length() > 0) {
                meta.append("  ·  ");
            }
            meta.append("共 ").append(episodes.size()).append(" 集");
        }
        if (info != null && !info.countries.isEmpty()) {
            if (meta.length() > 0) {
                meta.append("  ·  ");
            }
            for (int i = 0; i < info.countries.size(); i++) {
                if (i > 0) {
                    meta.append("/");
                }
                meta.append(info.countries.get(i));
            }
        }
        tvMeta.setText(meta.toString());
        btnEpisodes.setText(episodes.isEmpty() ? "选集播放" : "选集播放（共 " + episodes.size() + " 集）");
    }

    // ==================== 剧集列表 ====================

    private void loadDetailAndEpisodes() {
        tvStatus.setText("正在读取剧集列表…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    String useSource = source;
                    String useId = id;
                    String resolvedTitle = fallbackTitle;
                    String resolvedYear = fallbackYear;
                    String resolvedPoster = "";
                    if (useSource.length() == 0 || useId.length() == 0) {
                        postStatus("正在聚合匹配片源…");
                        JSONObject matched = resolveByTitle(fallbackTitle, fallbackYear);
                        if (matched == null) {
                            runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    detailLoaded = true;
                                    renderMeta();
                                    tvStatus.setText("暂未找到可播放片源，仅展示节目信息");
                                }
                            });
                            return;
                        }
                        useSource = matched.optString("source", "");
                        useId = matched.optString("id", "");
                        resolvedTitle = matched.optString("title", fallbackTitle);
                        resolvedYear = matched.optString("year", fallbackYear);
                        resolvedPoster = matched.optString("poster", "");
                        final String fs = useSource;
                        final String fi = useId;
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                source = fs;
                                id = fi;
                                renderMeta();
                            }
                        });
                    }
                    final JSONObject detail = client.getJson(
                            "/api/detail?source=" + ServerClient.enc(useSource)
                                    + "&id=" + ServerClient.enc(useId) + "&adfilter=server");
                    final String title = detail.optString("title", resolvedTitle);
                    final String year = detail.optString("year", resolvedYear);
                    final String sourceName = detail.optString("source_name", useSource);
                    final String poster = detail.optString("poster", resolvedPoster);
                    final String desc = detail.optString("desc", "");
                    final String dId = normId(detail.optString("douban_id", ""));
                    final String tId = normId(detail.optString("tmdb_id", ""));
                    final JSONArray eps = detail.optJSONArray("episodes");
                    final JSONArray epTitles = detail.optJSONArray("episodes_titles");
                    final List<String> urls = new ArrayList<String>();
                    final List<String> names = new ArrayList<String>();
                    if (eps != null) {
                        for (int i = 0; i < eps.length(); i++) {
                            String url = eps.optString(i, "");
                            if (url.length() > 0) {
                                urls.add(url);
                                String name = epTitles == null ? "" : epTitles.optString(i, "");
                                if (name == null || name.length() == 0) {
                                    name = "第 " + (i + 1) + " 集";
                                }
                                names.add(name);
                            }
                        }
                    }
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            detailLoaded = true;
                            detailTitle = title;
                            detailYear = year;
                            detailSourceName = sourceName;
                            detailPoster = poster;
                            boolean idChanged = false;
                            if (doubanId.length() == 0 && dId.length() > 0) {
                                doubanId = dId;
                                idChanged = true;
                            }
                            if (tmdbId.length() == 0 && tId.length() > 0) {
                                tmdbId = tId;
                                idChanged = true;
                            }
                            if (idChanged && (info == null || "none".equals(info.source))) {
                                // 详情接口补齐了豆瓣/TMDB ID，重新拉取节目信息与短评
                                loadProgramInfo();
                            }
                            if (title.length() > 0) {
                                tvTitle.setText(title);
                            }
                            if (poster.length() > 0 && (info == null || info.bestPoster().length() == 0)) {
                                ImageLoader.load(DetailActivity.this, client, poster, ivPoster, dp(128), dp(182));
                            }
                            episodes.clear();
                            episodes.addAll(urls);
                            titles.clear();
                            titles.addAll(names);
                            if ((info == null || info.summary.length() == 0) && desc.length() > 0) {
                                tvSummary.setText(desc);
                                tvSummary.setVisibility(View.VISIBLE);
                            }
                            renderMeta();
                            tvStatus.setText(urls.isEmpty() ? "没有可播放的剧集" : "选择「从第 1 集择优播放」或「选集播放」，播放时自动测速择优线路");
                        }
                    });
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            tvStatus.setText("读取详情失败：" + (e.getMessage() == null ? "网络错误" : e.getMessage()));
                        }
                    });
                }
            }
        }).start();
    }

    private void postStatus(final String message) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                tvStatus.setText(message);
            }
        });
    }

    /** 首页热门条目没有 CMS 源信息：用片名聚合搜索并挑选最匹配的片源 */
    private JSONObject resolveByTitle(String title, String year) throws Exception {
        if (title == null || title.trim().length() == 0) {
            return null;
        }
        JSONObject search = client.getJson("/api/search?q=" + ServerClient.enc(title.trim()) + "&adfilter=server");
        JSONArray results = search.optJSONArray("results");
        if (results == null) {
            return null;
        }
        String normTitle = HistoryRecord.normalizeTitle(title);
        String normYear = HistoryRecord.normalizeYear(year);
        JSONObject best = null;
        int bestScore = Integer.MIN_VALUE;
        for (int i = 0; i < results.length(); i++) {
            JSONObject item = results.optJSONObject(i);
            if (item == null) {
                continue;
            }
            String rTitle = item.optString("title", "");
            String normResultTitle = HistoryRecord.normalizeTitle(rTitle);
            if (normResultTitle.length() == 0) {
                continue;
            }
            int score = 0;
            if (normResultTitle.equals(normTitle)) {
                score += 100;
            } else if (normResultTitle.contains(normTitle) || normTitle.contains(normResultTitle)) {
                score += 50;
            } else {
                continue;
            }
            String rYear = HistoryRecord.normalizeYear(item.optString("year", ""));
            if (!"unknown".equals(normYear) && !"unknown".equals(rYear)) {
                if (normYear.equals(rYear)) {
                    score += 30;
                } else {
                    continue;
                }
            }
            JSONArray eps = item.optJSONArray("episodes");
            if (eps == null || eps.length() == 0) {
                continue;
            }
            if (eps.length() > 1) {
                score += 5;
            }
            if (score > bestScore) {
                bestScore = score;
                best = item;
            }
        }
        return best;
    }

    private void showEpisodePicker() {
        if (episodes.isEmpty()) {
            tvStatus.setText(detailLoaded ? "没有可播放的剧集" : "剧集列表尚未加载完成");
            return;
        }
        final String[] labels = new String[titles.size()];
        for (int i = 0; i < titles.size(); i++) {
            labels[i] = titles.get(i) + "  ·  第 " + (i + 1) + " 集";
        }
        new AlertDialog.Builder(this)
                .setTitle("选集播放（共 " + episodes.size() + " 集）")
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        openPlayer(which + 1, 0);
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void openPlayer(int episodeIndex, int playTime) {
        Intent intent = new Intent(this, PlayerActivity.class);
        intent.putExtra("source", source);
        intent.putExtra("id", id);
        intent.putExtra("title", detailTitle.length() > 0 ? detailTitle : fallbackTitle);
        intent.putExtra("year", detailYear.length() > 0 ? detailYear : fallbackYear);
        intent.putExtra("episode_index", episodeIndex);
        intent.putExtra("play_time", playTime);
        intent.putExtra("search_title", detailTitle.length() > 0 ? detailTitle : fallbackTitle);
        startActivity(intent);
    }
}
