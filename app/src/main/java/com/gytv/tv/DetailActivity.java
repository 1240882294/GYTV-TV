package com.gytv.tv;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Outline;
import android.os.Build;
import android.os.Bundle;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/**
 * TV 端影片详情页 T2.4.0（对齐手机端 V1.5.8~V1.5.9）：
 *  - 顶部头图：模糊海报背景 + 暗化渐变 + 返回 + 竖版小海报 + 片名/年份·类型·时长/金色评分，随整页滚动
 *  - 内容顺序：详细介绍（默认 4 行，可展开全文 / 收起）→ 演员信息（横滑圆形头像 + 姓名）
 *    → 继续播放 / 从头播放 / 收藏（读取 /api/playrecords 定位上次观看集数与进度）
 *    → 选集（每 50 集一组折叠，网格）→ 精彩短评
 */
public class DetailActivity extends Activity {

    private static final int SUMMARY_COLLAPSED_LINES = 4;
    private static final int EPISODE_PAGE_SIZE = 50;
    private static final int EPISODE_COLUMNS = 8; // TV 横屏宽屏：一行 8 集

    private static final ViewOutlineProvider OVAL_OUTLINE = new ViewOutlineProvider() {
        @Override
        public void getOutline(View view, Outline outline) {
            outline.setOval(0, 0, view.getWidth(), view.getHeight());
        }
    };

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
    private BlurBackdropView heroBackdrop;
    private ImageView ivPosterCard;
    private String lastBackdropUrl = "";
    private TextView tvSummary;
    private TextView tvSummaryToggle;
    private TextView tvStatus;
    private TextView tvLastWatch;
    private TextView tvBtnPlayMain;
    private TextView tvBtnRestart;
    private TextView tvBtnFavorite;
    private TextView tvEpisodesTitle;
    private TextView tvCommentsTitle;
    private HorizontalScrollView hsCast;
    private HorizontalScrollView hsEpisodeTabs;
    private LinearLayout llCast;
    private LinearLayout llEpisodeTabs;
    private LinearLayout llEpisodes;
    private LinearLayout llComments;

    private final List<String> episodes = new ArrayList<String>();
    private final List<String> titles = new ArrayList<String>();
    private String detailTitle = "";
    private String detailYear = "";
    private String detailSourceName = "";
    private String detailPoster = "";
    private String detailDesc = "";
    private ProgramInfo info;
    private boolean detailLoaded = false;

    private String summaryText = "";
    private boolean summaryExpanded = false;

    private int episodeGroup = 0;
    private boolean userPickedEpisodeGroup = false;

    private final List<HistoryRecord> watchRecords = new ArrayList<HistoryRecord>();
    private HistoryRecord currentRecord;
    private boolean recordsLoading = false;

    private final Set<String> favoriteKeys = new HashSet<String>();
    private String favoritesLoadedKey = "";
    private boolean favoriteBusy = false;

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
        AppLog.i("Detail", "打开详情 title=" + fallbackTitle + " year=" + fallbackYear
                + " source=" + source + " id=" + id + " douban=" + doubanId + " tmdb=" + tmdbId);

                setContentView(R.layout.activity_detail);
        LiquidBackdropDrawable.apply(findViewById(R.id.root_detail));
        LiquidGlass.circle(findViewById(R.id.btn_back), LiquidGlassDrawable.STYLE_GLASS, 3f, true);
        LiquidGlass.apply(findViewById(R.id.btn_play_main), 14f, LiquidGlassDrawable.STYLE_GOLD, 5f, true);
        LiquidGlass.apply(findViewById(R.id.btn_restart), 14f, LiquidGlassDrawable.STYLE_GLASS, 3f, false);
        LiquidGlass.apply(findViewById(R.id.btn_favorite), 14f, LiquidGlassDrawable.STYLE_GLASS, 3f, false);
        LiquidGlass.apply((View) findViewById(R.id.iv_poster_card).getParent(), 13f, LiquidGlassDrawable.STYLE_GLASS, 6f, true);
        TvAnim.fadeIn(findViewById(R.id.root_detail), 0L, 260L);

        tvTitle = (TextView) findViewById(R.id.tv_title);
        tvMeta = (TextView) findViewById(R.id.tv_meta);
        tvRating = (TextView) findViewById(R.id.tv_rating);
        heroBackdrop = (BlurBackdropView) findViewById(R.id.hero_backdrop);
        ivPosterCard = (ImageView) findViewById(R.id.iv_poster_card);
        tvSummary = (TextView) findViewById(R.id.tv_summary);
        tvSummaryToggle = (TextView) findViewById(R.id.tv_summary_toggle);
        tvStatus = (TextView) findViewById(R.id.tv_status);
        tvLastWatch = (TextView) findViewById(R.id.tv_last_watch);
        tvBtnPlayMain = (TextView) findViewById(R.id.btn_play_main);
        tvBtnRestart = (TextView) findViewById(R.id.btn_restart);
        tvBtnFavorite = (TextView) findViewById(R.id.btn_favorite);
        tvEpisodesTitle = (TextView) findViewById(R.id.tv_episodes_title);
        tvCommentsTitle = (TextView) findViewById(R.id.tv_comments_title);
        hsCast = (HorizontalScrollView) findViewById(R.id.hs_cast);
        hsEpisodeTabs = (HorizontalScrollView) findViewById(R.id.hs_episode_tabs);
        llCast = (LinearLayout) findViewById(R.id.ll_cast);
        llEpisodeTabs = (LinearLayout) findViewById(R.id.ll_episode_tabs);
        llEpisodes = (LinearLayout) findViewById(R.id.ll_episodes);
        llComments = (LinearLayout) findViewById(R.id.ll_comments);

        tvTitle.setText(fallbackTitle);
        tvMeta.setText("");

        TvGlyphView btnBack = (TvGlyphView) findViewById(R.id.btn_back);
        btnBack.setIcon(TvGlyphView.ICON_BACK);
        btnBack.setIconColor(0xFFFFFFFF);
        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        TvAnim.focusScale(btnBack);
        TvAnim.focusScale(tvBtnPlayMain);
        TvAnim.focusScale(tvBtnRestart);
        TvAnim.focusScale(tvBtnFavorite);
        TvAnim.focusScale(tvSummaryToggle);
        TvAnim.pressScale(tvBtnPlayMain);
        TvAnim.pressScale(tvBtnRestart);
        TvAnim.pressScale(tvBtnFavorite);

        if (Build.VERSION.SDK_INT >= 21) {
            final float posterRadius = 11f * getResources().getDisplayMetrics().density;
            ivPosterCard.setClipToOutline(true);
            ivPosterCard.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), posterRadius);
                }
            });
        }
        renderPosterUi();
        tvSummaryToggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleSummary();
            }
        });
        tvBtnPlayMain.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onPlayMainClicked();
            }
        });
        tvBtnRestart.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onRestartClicked();
            }
        });
        tvBtnFavorite.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onFavoriteClicked();
            }
        });

        refreshFavoriteUi();
        tvStatus.setText("正在读取剧集列表…");
        loadProgramInfo();
        loadDetailAndEpisodes();
        requestFavoritesIfNeeded();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // 从播放页返回后重新读取最近播放，刷新「继续播放 / 上次看到第 N 集」
        loadPlayRecords();
        requestFavoritesIfNeeded();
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

    // ==================== 最近播放（/api/playrecords） ====================

    private void loadPlayRecords() {
        if (recordsLoading || !client.hasSession()) {
            return;
        }
        recordsLoading = true;
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<HistoryRecord> parsed;
                try {
                    JSONObject root = client.getJson("/api/playrecords");
                    parsed = HistoryRecord.parseAll(root);
                } catch (Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            recordsLoading = false;
                        }
                    });
                    return;
                }
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        recordsLoading = false;
                        if (isFinishing()) {
                            return;
                        }
                        watchRecords.clear();
                        watchRecords.addAll(parsed);
                        refreshWatchUi();
                    }
                });
            }
        }).start();
    }

    private String titleForRecord() {
        if (detailTitle.length() > 0) {
            return detailTitle;
        }
        if (info != null && info.title != null && info.title.length() > 0) {
            return info.title;
        }
        return fallbackTitle;
    }

    private String yearForRecord() {
        if (detailYear.length() > 0) {
            return detailYear;
        }
        if (info != null && info.year != null && info.year.length() > 0) {
            return info.year;
        }
        return fallbackYear;
    }

    /** 从最近播放接口结果中定位当前影片的记录（优先 source+id，其次标题+年份 content_key） */
    private HistoryRecord findRecord() {
        if (watchRecords.isEmpty()) {
            return null;
        }
        if (source.length() > 0 && id.length() > 0) {
            for (int i = 0; i < watchRecords.size(); i++) {
                HistoryRecord r = watchRecords.get(i);
                if (source.equals(r.source) && id.equals(r.id)) {
                    return r;
                }
            }
        }
        String title = titleForRecord();
        String year = yearForRecord();
        String normTitle = HistoryRecord.normalizeTitle(title);
        if (normTitle.length() == 0) {
            return null;
        }
        String ck = HistoryRecord.contentKey(title, year);
        for (int i = 0; i < watchRecords.size(); i++) {
            HistoryRecord r = watchRecords.get(i);
            if (ck.equals(r.contentKey) || ck.equals(HistoryRecord.contentKey(r.title, r.year))) {
                return r;
            }
        }
        String normYear = HistoryRecord.normalizeYear(year);
        for (int i = 0; i < watchRecords.size(); i++) {
            HistoryRecord r = watchRecords.get(i);
            if (!normTitle.equals(HistoryRecord.normalizeTitle(r.title))) {
                continue;
            }
            String ry = HistoryRecord.normalizeYear(r.year);
            if ("unknown".equals(normYear) || "unknown".equals(ry) || normYear.equals(ry)) {
                return r;
            }
        }
        return null;
    }

    private void refreshWatchUi() {
        currentRecord = findRecord();
        if (currentRecord != null) {
            tvBtnPlayMain.setText("▶ 继续播放");
            tvBtnRestart.setVisibility(View.VISIBLE);
            int ep = Math.max(1, currentRecord.index);
            tvLastWatch.setText("上次看到 第 " + ep + " 集 · " + formatClock(currentRecord.playTime)
                    + "，点「继续播放」接着看");
            tvLastWatch.setVisibility(View.VISIBLE);
        } else {
            tvBtnPlayMain.setText("▶ 从第 1 集择优播放");
            tvBtnRestart.setVisibility(View.GONE);
            tvLastWatch.setVisibility(View.GONE);
        }
        if (!episodes.isEmpty()) {
            if (currentRecord != null && !userPickedEpisodeGroup) {
                int g = (Math.max(1, currentRecord.index) - 1) / EPISODE_PAGE_SIZE;
                int maxGroup = (episodes.size() - 1) / EPISODE_PAGE_SIZE;
                episodeGroup = Math.max(0, Math.min(g, maxGroup));
            }
            rebuildEpisodeSection();
        }
    }

    private void onPlayMainClicked() {
        if (currentRecord != null) {
            openRecord(currentRecord);
            return;
        }
        if (episodes.isEmpty()) {
            postStatus(detailLoaded ? "没有可播放的剧集" : "剧集列表尚未加载完成");
            return;
        }
        openPlayer(1, 0);
    }

    private void onRestartClicked() {
        if (source.length() > 0 && id.length() > 0) {
            openPlayer(1, 0);
            return;
        }
        if (currentRecord != null) {
            openPlayerFromRecord(currentRecord, 1, 0);
            return;
        }
        postStatus("剧集列表尚未加载完成");
    }

    private void onEpisodeClicked(int episodeNo) {
        if (episodeNo < 1) {
            return;
        }
        if (source.length() > 0 && id.length() > 0) {
            openPlayer(episodeNo, 0);
        } else if (currentRecord != null) {
            openPlayerFromRecord(currentRecord, episodeNo, 0);
        } else {
            postStatus("剧集列表尚未加载完成");
        }
    }

    private void openRecord(HistoryRecord record) {
        openPlayerFromRecord(record, Math.max(1, record.index), Math.max(0, record.playTime));
    }

    /** 按最近播放记录直接进入播放页，定位到该集与该播放进度 */
    private void openPlayerFromRecord(HistoryRecord record, int episodeIndex, int playTime) {
        Intent intent = new Intent(this, PlayerActivity.class);
        intent.putExtra("source", record.source);
        intent.putExtra("id", record.id);
        intent.putExtra("title", record.title.length() > 0 ? record.title : titleForRecord());
        intent.putExtra("year", record.year.length() > 0 ? record.year : yearForRecord());
        intent.putExtra("episode_index", Math.max(1, episodeIndex));
        intent.putExtra("play_time", Math.max(0, playTime));
        intent.putExtra("search_title", record.searchTitle.length() > 0 ? record.searchTitle : titleForRecord());
        intent.putExtra("prefer_route", true);
        startActivity(intent);
    }

    // ==================== 节目信息 + 简介 + 演员 + 评论 ====================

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
        if (info.title != null && info.title.length() > 0 && detailTitle.length() == 0) {
            tvTitle.setText(info.title);
        }
        if (info.year.length() > 0 && (fallbackYear.length() == 0 || "unknown".equals(fallbackYear))) {
            fallbackYear = info.year;
        }

        String summary = info.summary == null ? "" : info.summary;
        if (summary.length() == 0) {
            summary = detailDesc;
        }
        updateSummaryText(summary);

        renderPosterUi();
        renderCastAvatars();
        renderComments();
        renderMeta();
        refreshWatchUi();
        refreshFavoriteUi();
    }

    /** 顶部背景海报 + 竖版小海报：优先详情接口 poster，其次节目信息，其次首页传入的海报 */
    private void renderPosterUi() {
        String poster = "";
        if (detailPoster.length() > 0) {
            poster = detailPoster;
        } else if (info != null && info.bestPoster().length() > 0) {
            poster = info.bestPoster();
        } else if (fallbackPoster.length() > 0) {
            poster = fallbackPoster;
        }
        if (poster.length() == 0) {
            return;
        }
        if (ivPosterCard != null) {
            ImageLoader.load(this, client, poster, ivPosterCard, dp(260), dp(360));
        }
        if (heroBackdrop != null && !poster.equals(lastBackdropUrl)) {
            lastBackdropUrl = poster;
            final String requestUrl = poster;
            ImageLoader.loadBitmap(this, client, requestUrl, dp(160), dp(240), new ImageLoader.BitmapCallback() {
                @Override
                public void onBitmap(final Bitmap bitmap) {
                    if (bitmap == null || isFinishing() || heroBackdrop == null) {
                        return;
                    }
                    if (requestUrl.equals(lastBackdropUrl)) {
                        heroBackdrop.setBitmap(bitmap);
                    }
                }
            });
        }
    }

    private void updateSummaryText(String text) {
        String t = text == null ? "" : text.trim();
        if (t.length() == 0) {
            summaryText = "";
            tvSummary.setVisibility(View.GONE);
            tvSummaryToggle.setVisibility(View.GONE);
            return;
        }
        if (t.equals(summaryText)) {
            return;
        }
        summaryText = t;
        summaryExpanded = false;
        tvSummary.setText(t);
        tvSummary.setMaxLines(SUMMARY_COLLAPSED_LINES);
        tvSummary.setEllipsize(TextUtils.TruncateAt.END);
        tvSummary.setVisibility(View.VISIBLE);
        tvSummaryToggle.setText("展开全文");
        tvSummaryToggle.setVisibility(View.GONE);
        tvSummary.post(new Runnable() {
            @Override
            public void run() {
                checkSummaryOverflow();
            }
        });
    }

    private void checkSummaryOverflow() {
        if (tvSummary == null || summaryText.length() == 0) {
            return;
        }
        int width = tvSummary.getWidth() - tvSummary.getPaddingLeft() - tvSummary.getPaddingRight();
        if (width <= 0) {
            width = getResources().getDisplayMetrics().widthPixels - dp(64)
                    - tvSummary.getPaddingLeft() - tvSummary.getPaddingRight();
        }
        if (width <= 0) {
            return;
        }
        android.text.TextPaint paint = tvSummary.getPaint();
        StaticLayout layout = new StaticLayout(summaryText, paint, width,
                Layout.Alignment.ALIGN_NORMAL, 1f, tvSummary.getLineSpacingExtra(), false);
        boolean overflow = layout.getLineCount() > SUMMARY_COLLAPSED_LINES;
        tvSummaryToggle.setVisibility(overflow ? View.VISIBLE : View.GONE);
    }

    private void toggleSummary() {
        if (summaryText.length() == 0) {
            return;
        }
        summaryExpanded = !summaryExpanded;
        if (summaryExpanded) {
            tvSummary.setMaxLines(Integer.MAX_VALUE);
            tvSummary.setEllipsize(null);
            tvSummaryToggle.setText("收起");
        } else {
            tvSummary.setMaxLines(SUMMARY_COLLAPSED_LINES);
            tvSummary.setEllipsize(TextUtils.TruncateAt.END);
            tvSummaryToggle.setText("展开全文");
        }
    }

    /** 演员信息：横向滑动圆形头像 + 姓名（优先主演，无主演时展示导演） */
    private void renderCastAvatars() {
        if (llCast == null || hsCast == null) {
            return;
        }
        llCast.removeAllViews();
        if (info == null) {
            hsCast.setVisibility(View.GONE);
            return;
        }
        List<ProgramInfo.Person> people = !info.casts.isEmpty() ? info.casts : info.directors;
        if (people.isEmpty()) {
            hsCast.setVisibility(View.GONE);
            return;
        }
        int max = Math.min(people.size(), 20);
        for (int i = 0; i < max; i++) {
            final ProgramInfo.Person p = people.get(i);
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER_HORIZONTAL);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            ilp.rightMargin = dp(14);
            item.setLayoutParams(ilp);

            FrameLayout box = new FrameLayout(this);
            FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(dp(58), dp(58));
            box.setLayoutParams(blp);

            TextView placeholder = new TextView(this);
            placeholder.setLayoutParams(new FrameLayout.LayoutParams(dp(58), dp(58)));
            placeholder.setBackgroundResource(R.drawable.tv_detail_avatar_placeholder);
            placeholder.setGravity(Gravity.CENTER);
            placeholder.setTextColor(0xFFFFFFFF);
            placeholder.setTextSize(18);
            placeholder.setTypeface(null, android.graphics.Typeface.BOLD);
            placeholder.setText(firstChar(p.name));
            box.addView(placeholder);

            String avatar = safe(p.avatar).trim();
            if (avatar.length() > 0) {
                ImageView iv = new ImageView(this);
                iv.setLayoutParams(new FrameLayout.LayoutParams(dp(58), dp(58)));
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                if (Build.VERSION.SDK_INT >= 21) {
                    iv.setClipToOutline(true);
                    iv.setOutlineProvider(OVAL_OUTLINE);
                }
                ImageLoader.load(this, client, avatar, iv, dp(58), dp(58));
                box.addView(iv);
            }
            item.addView(box);

            TextView name = new TextView(this);
            name.setLayoutParams(new LinearLayout.LayoutParams(dp(74), LinearLayout.LayoutParams.WRAP_CONTENT));
            name.setGravity(Gravity.CENTER);
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            name.setText(p.name);
            name.setTextColor(0xFFE5EAF2);
            name.setTextSize(12);
            name.setPadding(0, dp(6), 0, 0);
            if (p.role != null && p.role.length() > 0) {
                name.setContentDescription(p.name + " " + p.role);
            }
            item.addView(name);

            llCast.addView(item);
        }
        hsCast.setVisibility(View.VISIBLE);
    }

    private static String firstChar(String name) {
        String s = name == null ? "" : name.trim();
        if (s.length() == 0) {
            return "?";
        }
        return s.substring(0, 1);
    }

    private void renderComments() {
        if (llComments == null || tvCommentsTitle == null) {
            return;
        }
        llComments.removeAllViews();
        if (info == null || info.comments.isEmpty()) {
            tvCommentsTitle.setVisibility(View.GONE);
            return;
        }
        int total = Math.max(info.commentsTotal, info.comments.size());
        tvCommentsTitle.setText("精彩短评（" + total + "）");
        tvCommentsTitle.setVisibility(View.VISIBLE);
        int max = Math.min(info.comments.size(), 10);
        for (int i = 0; i < max; i++) {
            ProgramInfo.Comment c = info.comments.get(i);
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(dp(16), dp(12), dp(16), dp(12));
            LiquidGlass.apply(box, 18f, LiquidGlassDrawable.STYLE_GLASS, 4f, false);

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
            header.setTextSize(15);
            header.setTypeface(null, android.graphics.Typeface.BOLD);
            box.addView(header);

            TextView body = new TextView(this);
            body.setText(c.content);
            body.setTextColor(0xFFE5EAF2);
            body.setTextSize(15);
            body.setLineSpacing(3f, 1f);
            body.setPadding(0, dp(6), 0, 0);
            box.addView(body);

            if (c.usefulCount > 0) {
                TextView useful = new TextView(this);
                useful.setText(c.usefulCount + " 人认为有用");
                useful.setTextColor(0xFF8A94A6);
                useful.setTextSize(12);
                useful.setPadding(0, dp(6), 0, 0);
                box.addView(useful);
            }

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(10);
            llComments.addView(box, lp);
        }
    }

    /** 顶部信息行（年份 · 类型 · 时长；评分单列金色展示） */
    private void renderMeta() {
        StringBuilder meta = new StringBuilder();
        String year = detailYear.length() > 0 && !"unknown".equals(detailYear) ? detailYear : fallbackYear;
        if (year.length() > 0 && !"unknown".equals(year)) {
            meta.append(year);
        }
        if (info != null) {
            if (!info.genres.isEmpty()) {
                StringBuilder genres = new StringBuilder();
                for (int i = 0; i < info.genres.size() && i < 3; i++) {
                    if (genres.length() > 0) {
                        genres.append(" / ");
                    }
                    genres.append(info.genres.get(i));
                }
                appendMeta(meta, genres.toString());
            } else if (!info.countries.isEmpty()) {
                appendMeta(meta, info.countries.get(0));
            }
            if (!info.durations.isEmpty()) {
                appendMeta(meta, info.durations.get(0));
            }
        }
        if (meta.length() == 0 && episodes.size() > 0) {
            appendMeta(meta, "共 " + episodes.size() + " 集");
        }
        tvMeta.setText(meta.toString());
        if (tvRating != null) {
            if (info != null && info.rating.length() > 0) {
                tvRating.setText("★ " + info.rating);
                tvRating.setVisibility(View.VISIBLE);
            } else {
                tvRating.setVisibility(View.GONE);
            }
        }
    }

    private static void appendMeta(StringBuilder meta, String value) {
        if (value == null || value.length() == 0) {
            return;
        }
        if (meta.length() > 0) {
            meta.append(" · ");
        }
        meta.append(value);
    }

    // ==================== 收藏（/api/favorites） ====================

    private String favoriteKey() {
        if (source.length() == 0 || id.length() == 0) {
            return "";
        }
        return source + "+" + id;
    }

    private void requestFavoritesIfNeeded() {
        final String key = favoriteKey();
        if (key.length() == 0 || key.equals(favoritesLoadedKey) || !client.hasSession()) {
            return;
        }
        favoritesLoadedKey = key;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final JSONObject all = client.getJson("/api/favorites");
                    final Set<String> keys = new HashSet<String>();
                    if (all != null) {
                        Iterator<String> it = all.keys();
                        while (it.hasNext()) {
                            keys.add(it.next());
                        }
                    }
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (isFinishing()) {
                                return;
                            }
                            favoriteKeys.clear();
                            favoriteKeys.addAll(keys);
                            refreshFavoriteUi();
                        }
                    });
                } catch (Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (key.equals(favoritesLoadedKey)) {
                                favoritesLoadedKey = "";
                            }
                        }
                    });
                }
            }
        }).start();
    }

    private void refreshFavoriteUi() {
        if (tvBtnFavorite == null) {
            return;
        }
        String key = favoriteKey();
        boolean fav = key.length() > 0 && favoriteKeys.contains(key);
        tvBtnFavorite.setText(fav ? "已收藏" : "收藏");
        tvBtnFavorite.setTextColor(fav ? 0xFFF5C451 : 0xFFFFFFFF);
        LiquidGlass.apply(tvBtnFavorite, 14f,
                fav ? LiquidGlassDrawable.STYLE_GOLD : LiquidGlassDrawable.STYLE_GLASS, 3f, false);
    }

    private void onFavoriteClicked() {
        final String key = favoriteKey();
        if (key.length() == 0) {
            postStatus("剧集信息尚未加载完成，请稍候再试");
            return;
        }
        if (favoriteBusy) {
            return;
        }
        final boolean wasFav = favoriteKeys.contains(key);
        favoriteBusy = true;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    if (wasFav) {
                        ServerClient.ApiResponse resp = client.request("DELETE",
                                "/api/favorites?key=" + ServerClient.enc(key), null, 15000);
                        if (resp.code < 200 || resp.code >= 300) {
                            throw new Exception("请求失败(" + resp.code + ")");
                        }
                    } else {
                        String title = titleForRecord();
                        JSONObject fav = new JSONObject();
                        fav.put("source_name", detailSourceName.length() > 0 ? detailSourceName : source);
                        fav.put("total_episodes", Math.max(1, episodes.size()));
                        fav.put("title", title);
                        fav.put("year", yearForRecord());
                        String cover = detailPoster.length() > 0 ? detailPoster
                                : (info != null ? info.bestPoster() : fallbackPoster);
                        fav.put("cover", cover == null ? "" : cover);
                        fav.put("save_time", System.currentTimeMillis());
                        fav.put("search_title", title);
                        JSONObject body = new JSONObject();
                        body.put("key", key);
                        body.put("favorite", fav);
                        client.postJson("/api/favorites", body);
                    }
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            favoriteBusy = false;
                            if (wasFav) {
                                favoriteKeys.remove(key);
                            } else {
                                favoriteKeys.add(key);
                            }
                            refreshFavoriteUi();
                            Toast.makeText(DetailActivity.this,
                                    wasFav ? "已取消收藏" : "已收藏", Toast.LENGTH_SHORT).show();
                        }
                    });
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            favoriteBusy = false;
                            String msg = ServerClient.describeError(e, "网络错误");
                            Toast.makeText(DetailActivity.this,
                                    (wasFav ? "取消收藏失败：" : "收藏失败：") + msg,
                                    Toast.LENGTH_SHORT).show();
                        }
                    });
                }
            }
        }).start();
    }

    // ==================== 剧集列表 + 分段折叠选集 ====================

    private void loadDetailAndEpisodes() {
        postStatus("正在读取剧集列表…");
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
                                    refreshWatchUi();
                                    postStatus("暂未找到可播放片源，仅展示节目信息");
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
                                requestFavoritesIfNeeded();
                                refreshFavoriteUi();
                            }
                        });
                    }
                    long detailStartAt = System.currentTimeMillis();
                    final JSONObject detail = client.getJson(
                            "/api/detail?source=" + ServerClient.enc(useSource)
                                    + "&id=" + ServerClient.enc(useId) + "&adfilter=server", 30000);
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
                    AppLog.i("Detail", "详情接口成功 " + (System.currentTimeMillis() - detailStartAt)
                            + "ms title=" + title + " 集数=" + urls.size());
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            detailLoaded = true;
                            detailTitle = title;
                            detailYear = year;
                            detailSourceName = sourceName;
                            detailPoster = poster;
                            detailDesc = desc;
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
                            episodes.clear();
                            episodes.addAll(urls);
                            titles.clear();
                            titles.addAll(names);
                            if ((info == null || info.summary.length() == 0) && desc.length() > 0) {
                                updateSummaryText(desc);
                            }
                            requestFavoritesIfNeeded();
                            refreshFavoriteUi();
                            renderPosterUi();
                            renderMeta();
                            refreshWatchUi();
                            if (urls.isEmpty()) {
                                postStatus("没有可播放的剧集");
                            } else {
                                tvStatus.setVisibility(View.GONE);
                            }
                        }
                    });
                } catch (final Exception e) {
                    AppLog.w("Detail", "详情加载失败 title=" + fallbackTitle + ": "
                            + ServerClient.describeError(e, "网络错误"));
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            postStatus("读取详情失败：" + ServerClient.describeError(e, "网络错误"));
                        }
                    });
                }
            }
        }).start();
    }

    private void rebuildEpisodeSection() {
        if (llEpisodes == null || tvEpisodesTitle == null || hsEpisodeTabs == null) {
            return;
        }
        if (episodes.isEmpty()) {
            tvEpisodesTitle.setVisibility(View.GONE);
            hsEpisodeTabs.setVisibility(View.GONE);
            llEpisodes.setVisibility(View.GONE);
            llEpisodes.removeAllViews();
            llEpisodeTabs.removeAllViews();
            return;
        }
        tvEpisodesTitle.setVisibility(View.VISIBLE);
        tvEpisodesTitle.setText("选集 · 共 " + episodes.size() + " 集");
        int total = episodes.size();
        int groups = (total + EPISODE_PAGE_SIZE - 1) / EPISODE_PAGE_SIZE;
        if (episodeGroup >= groups) {
            episodeGroup = groups - 1;
        }
        if (episodeGroup < 0) {
            episodeGroup = 0;
        }
        rebuildEpisodeTabs(groups, total);
        rebuildEpisodeGrid(total);
        hsEpisodeTabs.setVisibility(groups > 0 ? View.VISIBLE : View.GONE);
        llEpisodes.setVisibility(View.VISIBLE);
    }

    private void rebuildEpisodeTabs(int groups, int total) {
        llEpisodeTabs.removeAllViews();
        for (int i = 0; i < groups; i++) {
            final int groupIndex = i;
            int start = i * EPISODE_PAGE_SIZE + 1;
            int end = Math.min(total, (i + 1) * EPISODE_PAGE_SIZE);
            TextView tab = new TextView(this);
            tab.setText(start + "-" + end);
            tab.setTextSize(14);
            tab.setGravity(Gravity.CENTER);
            tab.setPadding(dp(18), dp(8), dp(18), dp(8));
            tab.setSingleLine(true);
            tab.setBackgroundResource(R.drawable.tv_detail_tab_bg);
            tab.setSelected(i == episodeGroup);
            tab.setTextColor(i == episodeGroup ? 0xFFF5C451 : 0xFFC7D2DE);
            tab.setTypeface(null, i == episodeGroup
                    ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
            tab.setClickable(true);
            tab.setFocusable(true);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = dp(10);
            tab.setLayoutParams(lp);
            TvAnim.focusScale(tab);
            tab.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (episodeGroup == groupIndex) {
                        return;
                    }
                    episodeGroup = groupIndex;
                    userPickedEpisodeGroup = true;
                    rebuildEpisodeSection();
                }
            });
            llEpisodeTabs.addView(tab);
        }
    }

    private void rebuildEpisodeGrid(int total) {
        llEpisodes.removeAllViews();
        int start = episodeGroup * EPISODE_PAGE_SIZE + 1;
        int end = Math.min(total, start + EPISODE_PAGE_SIZE - 1);
        int watchedIndex = currentRecord == null ? -1 : Math.max(1, currentRecord.index);
        int rows = (end - start + EPISODE_COLUMNS) / EPISODE_COLUMNS;
        for (int r = 0; r < rows; r++) {
            LinearLayout rowView = new LinearLayout(this);
            rowView.setOrientation(LinearLayout.HORIZONTAL);
            rowView.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            for (int c = 0; c < EPISODE_COLUMNS; c++) {
                final int ep = start + r * EPISODE_COLUMNS + c;
                LinearLayout.LayoutParams cellLp = new LinearLayout.LayoutParams(
                        0, dp(46), 1f);
                cellLp.setMargins(dp(4), dp(4), dp(4), dp(4));
                if (ep > end) {
                    View empty = new View(this);
                    empty.setLayoutParams(cellLp);
                    empty.setVisibility(View.INVISIBLE);
                    rowView.addView(empty);
                    continue;
                }
                TextView cell = new TextView(this);
                cell.setLayoutParams(cellLp);
                cell.setGravity(Gravity.CENTER);
                cell.setSingleLine(true);
                cell.setText("第" + ep + "集");
                cell.setTextSize(14);
                LiquidGlass.apply(cell, 14f, LiquidGlassDrawable.STYLE_GOLD_SOFT, 2f, false);
                boolean selected = ep == watchedIndex;
                cell.setSelected(selected);
                cell.setTextColor(selected ? 0xFF1A1200 : 0xFFE5EAF2);
                cell.setTypeface(null, selected
                        ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
                cell.setClickable(true);
                cell.setFocusable(true);
                TvAnim.focusScale(cell);
                cell.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        onEpisodeClicked(ep);
                    }
                });
                rowView.addView(cell);
            }
            llEpisodes.addView(rowView);
        }
    }

    private void postStatus(final String message) {
        final String text = cleanStatus(message);
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                tvStatus.setText(text);
                tvStatus.setVisibility(View.VISIBLE);
            }
        });
    }

    /** 状态栏只显示单行短消息，避免异常堆栈/原始响应撑爆布局导致卡死。 */
    private static String cleanStatus(String message) {
        if (message == null) {
            return "";
        }
        String s = message.replace('\r', ' ').replace('\n', ' ').trim();
        if (s.length() > 160) {
            s = s.substring(0, 160) + "…";
        }
        return s;
    }

    /** 首页热门条目没有 CMS 源信息：用片名聚合搜索并挑选最匹配的片源 */
    private JSONObject resolveByTitle(String title, String year) throws Exception {
        if (title == null || title.trim().length() == 0) {
            return null;
        }
        JSONObject search = client.getJson("/api/search?q=" + ServerClient.enc(title.trim()) + "&adfilter=server", 45000);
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

    private static String formatClock(int seconds) {
        int s = Math.max(0, seconds);
        int h = s / 3600;
        int m = (s % 3600) / 60;
        int sec = s % 60;
        if (h > 0) {
            return String.format(java.util.Locale.ROOT, "%d:%02d:%02d", h, m, sec);
        }
        return String.format(java.util.Locale.ROOT, "%02d:%02d", m, sec);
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
