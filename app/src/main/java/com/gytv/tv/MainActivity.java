package com.gytv.tv;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.Window;
import android.view.WindowManager;
import android.graphics.Outline;
import android.widget.FrameLayout;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * GYTV Android TV 客户端 T2.3.x
 *  - 首页布局与手机端对齐：顶栏（应用名 + 搜索/刷新/设置/账号），下方一行功能按键
 *    「最近播放 / 热门电影 / 热门剧集 / 热门综艺 / 今日新番」，海报以 4 列 × 2 行网格展示（每页 8 张）
 *  - 登录页固定服务器 https://tv.jypp.top:6433，仅需输入用户名和密码
 *  - 设置弹窗使用自绘可聚焦列表（修复系统 AlertDialog 同时 setMessage + setItems 时条目被挤出屏幕、
 *    遥控器无法选中「检查更新」等操作的问题）
 *  - 海报本地缓存（PosterCache，容量上限自动淘汰最旧海报），最近观看海报自动预取
 *  - 启动自动检查远程更新（/api/ota/check），以后全部通过服务器 OTA 推送
 */
public class MainActivity extends Activity {

    private static final int GRID_COLS = 6;
    private static final int GRID_ROWS = 2;
    private static final int GRID_PAGE_SIZE = GRID_COLS * GRID_ROWS;

    private static final int TAB_RECORDS = 0;
    private static final int TAB_MOVIES = 1;
    private static final int TAB_TV = 2;
    private static final int TAB_VARIETY = 3;
    private static final int TAB_BANGUMI = 4;

    private ServerClient client;
    private View setupPanel;
    private View mainPanel;
    private EditText etUsername;
    private EditText etPassword;
    private TextView tvSetupMessage;
    private GridView gvContent;
    private TextView tvEmpty;
    private TextView[] tabButtons;
    private int activeTab = TAB_RECORDS;
    private PosterGridAdapter gridAdapter;
    private final List<GridEntry> gridItems = new ArrayList<GridEntry>();

    private final List<HistoryRecord> records = new ArrayList<HistoryRecord>();
    private HomeFeed.Page homePage;
    private boolean otaChecked = false;
    private boolean loadingRecords = false;
    private boolean loadingHome = false;
    /** 会话代次：切换账号/登录/退出时递增，旧会话的异步结果一律丢弃，避免串号与旧海报残留 */
    private int sessionGeneration = 0;
    private final Handler main = new Handler(Looper.getMainLooper());
    private boolean longPressFired = false;
    private final Runnable longPressRunnable = new Runnable() {
        @Override
        public void run() {
            if (longPressFired || activeTab != TAB_RECORDS || gvContent == null) {
                return;
            }
            int pos = gvContent.getSelectedItemPosition();
            if (pos < 0) {
                pos = 0;
            }
            if (pos < gridItems.size() && gridItems.get(pos).record != null) {
                longPressFired = true;
                confirmDeleteRecord(gridItems.get(pos).record);
            }
        }
    };

    private static final ViewOutlineProvider CARD_OUTLINE = new ViewOutlineProvider() {
        @Override
        public void getOutline(View view, Outline outline) {
            float r = 14f * view.getResources().getDisplayMetrics().density;
            outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), r);
        }
    };

    private static final class GridEntry {
        String title = "";
        String rating = "";
        String meta = "";
        String poster = "";
        /** 服务端海报加载失败时回退的原始 cover */
        String fallbackPoster = "";
        int progress = -1;
        HistoryRecord record;
        HomeFeed.Item item;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        AppLog.init(this, ServerClient.versionName(this));
        client = new ServerClient(this);
                setContentView(R.layout.activity_main);
        LiquidBackdropDrawable.apply(findViewById(R.id.root_main));

        setupPanel = findViewById(R.id.setup_panel);
        mainPanel = findViewById(R.id.main_panel);
        etUsername = (EditText) findViewById(R.id.et_username);
        etPassword = (EditText) findViewById(R.id.et_password);
        tvSetupMessage = (TextView) findViewById(R.id.tv_setup_message);
        gvContent = (GridView) findViewById(R.id.gv_content);
        tvEmpty = (TextView) findViewById(R.id.tv_empty);
        gridAdapter = new PosterGridAdapter();
        gvContent.setAdapter(gridAdapter);
        gvContent.setFocusableInTouchMode(true);
        gvContent.setNextFocusUpId(R.id.tab_records);
        // 焦点由 GridView 自身持有、当前选中项由 onItemSelected 回调驱动放大高亮：
        // 这样方向键可原生在 4 列网格中移动，且选中卡片通过 translationZ + 关闭裁剪绘制在最上层
        gvContent.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                applyCardFocus(view);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
                clearCardFocus();
            }
        });
        gvContent.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                if (hasFocus) {
                    View selected = gvContent.getSelectedView();
                    if (selected == null && gvContent.getChildCount() > 0) {
                        selected = gvContent.getChildAt(0);
                    }
                    applyCardFocus(selected);
                } else {
                    clearCardFocus();
                }
            }
        });
        gvContent.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < gridItems.size()) {
                    openEntry(gridItems.get(position));
                }
            }
        });
        gvContent.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < gridItems.size()) {
                    GridEntry entry = gridItems.get(position);
                    if (entry.record != null) {
                        confirmDeleteRecord(entry.record);
                        return true;
                    }
                }
                return false;
            }
        });
        tabButtons = new TextView[] {
                (TextView) findViewById(R.id.tab_records),
                (TextView) findViewById(R.id.tab_movies),
                (TextView) findViewById(R.id.tab_tv),
                (TextView) findViewById(R.id.tab_variety),
                (TextView) findViewById(R.id.tab_bangumi)
        };
        applyLiquidGlass();
        for (int i = 0; i < tabButtons.length; i++) {
            final int index = i;
            tabButtons[i].setFocusableInTouchMode(true);
            tabButtons[i].setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectTab(index);
                }
            });
            tabButtons[i].setNextFocusDownId(R.id.gv_content);
            TvAnim.focusScale(tabButtons[i]);
        }
        int[] topBtnIds = new int[] { R.id.btn_search, R.id.btn_refresh, R.id.btn_settings, R.id.btn_users };
        for (int id : topBtnIds) {
            View b = findViewById(id);
            if (b != null) {
                b.setFocusableInTouchMode(true);
            }
        }

        etUsername.setText(client.getSavedUsername());

        findViewById(R.id.btn_login).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                doLogin();
            }
        });
        findViewById(R.id.btn_search).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, SearchActivity.class));
            }
        });
        findViewById(R.id.btn_refresh).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                refreshAll(false);
            }
        });
        findViewById(R.id.btn_settings).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showSettingsDialog();
            }
        });
        findViewById(R.id.btn_users).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showAccountsDialog();
            }
        });

        TvAnim.focusScale(findViewById(R.id.btn_search));
        TvAnim.focusScale(findViewById(R.id.btn_refresh));
        TvAnim.focusScale(findViewById(R.id.btn_settings));
        TvAnim.focusScale(findViewById(R.id.btn_users));
        TvAnim.focusScale(findViewById(R.id.btn_login));
        TvGlyphView brandGlyph = (TvGlyphView) findViewById(R.id.brand_glyph);
        if (brandGlyph != null) {
            brandGlyph.setIcon(TvGlyphView.ICON_PLAY);
            brandGlyph.setIconColor(0xFF052E1A);
        }
        TvGlyphView searchIcon = (TvGlyphView) findViewById(R.id.iv_search_icon);
        if (searchIcon != null) {
            searchIcon.setIcon(TvGlyphView.ICON_SEARCH);
            searchIcon.setIconColor(0xFF7E91A6);
        }
        TvGlyphView refreshIcon = (TvGlyphView) findViewById(R.id.btn_refresh);
        if (refreshIcon != null) {
            refreshIcon.setIcon(TvGlyphView.ICON_REPLAY);
            refreshIcon.setIconColor(0xFFFFFFFF);
        }
        TvGlyphView settingsIcon = (TvGlyphView) findViewById(R.id.btn_settings);
        if (settingsIcon != null) {
            settingsIcon.setIcon(TvGlyphView.ICON_GEAR);
            settingsIcon.setIconColor(0xFFFFFFFF);
        }
        TvGlyphView userIcon = (TvGlyphView) findViewById(R.id.btn_users);
        if (userIcon != null) {
            userIcon.setIcon(TvGlyphView.ICON_USER);
            userIcon.setIconColor(0xFFFFFFFF);
        }

        PosterCache.trimAsync(this, AppSettings.posterCacheMaxBytes(this));
        // 公共首页数据（热门电影/剧集/综艺/新番）同一份数据所有账号共用：先读本地固化快照秒开
        homePage = HomeFeed.loadLocal(this);
        AppLog.i("Main", "onCreate user=" + client.getSavedUsername() + " session=" + client.hasSession()
                + " 本地首页快照=" + pageSummary(homePage));
        if (homePage != null) {
            // 冷启动先从快照提前预热公共海报，等用户切到热门栏目时尽量直接磁盘命中
            prefetchHomePosters(homePage);
        }

        if (client.hasSession()) {
            showMain();
            refreshAll(true);
            checkUpdate(false);
            otaChecked = true;
        } else {
            showSetup("请先登录 GYTV 服务器");
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        AppLog.i("Main", "onResume session=" + client.hasSession() + " mainVisible="
                + (mainPanel != null && mainPanel.getVisibility() == View.VISIBLE) + " tab=" + tabName(activeTab));
        OtaUpdater.retryPendingInstall(this);
        if (client.hasSession() && mainPanel.getVisibility() == View.VISIBLE) {
            refreshAll(true);
        }
        if (!otaChecked) {
            checkUpdate(false);
            otaChecked = true;
        }
    }

    @Override
    protected void onDestroy() {
        AppLog.i("Main", "onDestroy finishing=" + isFinishing()
                + " changingConfigurations=" + isChangingConfigurations());
        super.onDestroy();
    }

    /**
     * 遥控器确认键：GridView 持有焦点时，短按打开当前选中海报（兼容触屏模式下 GridView 不回调 onItemClick），
     * 长按最近播放海报（约 600ms）弹出删除观看记录确认框。
     */
    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (gvContent != null && gvContent.isFocused() && mainPanel.getVisibility() == View.VISIBLE) {
            int keyCode = event.getKeyCode();
            boolean confirmKey = keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER
                    || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER || keyCode == KeyEvent.KEYCODE_BUTTON_A;
            if (confirmKey && event.getAction() == KeyEvent.ACTION_DOWN) {
                int pos = gvContent.getSelectedItemPosition();
                if (pos < 0) {
                    pos = 0;
                }
                if (event.getRepeatCount() == 0) {
                    longPressFired = false;
                    main.removeCallbacks(longPressRunnable);
                    main.postDelayed(longPressRunnable, 600L);
                    return true;
                }
                // 部分遥控器长按只发送重复 DOWN，不依赖定时器也能触发一次
                if (!longPressFired && activeTab == TAB_RECORDS && pos < gridItems.size()
                        && gridItems.get(pos).record != null) {
                    main.removeCallbacks(longPressRunnable);
                    longPressFired = true;
                    confirmDeleteRecord(gridItems.get(pos).record);
                }
                return true;
            }
            if (confirmKey && event.getAction() == KeyEvent.ACTION_UP) {
                main.removeCallbacks(longPressRunnable);
                if (longPressFired) {
                    longPressFired = false;
                    return true;
                }
                int pos = gvContent.getSelectedItemPosition();
                if (pos < 0) {
                    pos = 0;
                }
                if (pos < gridItems.size()) {
                    openEntry(gridItems.get(pos));
                }
                return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void showSetup(String message) {
        setupPanel.setVisibility(View.VISIBLE);
        mainPanel.setVisibility(View.GONE);
        TvAnim.fadeInUp(setupPanel, 0L);
        tvSetupMessage.setText(message);
        etUsername.setText(client.getSavedUsername().length() > 0 ? client.getSavedUsername() : etUsername.getText().toString());
        etPassword.setText("");
        if (etUsername.getText().length() > 0) {
            etPassword.requestFocus();
        } else {
            etUsername.requestFocus();
        }
    }

    private void showMain() {
        setupPanel.setVisibility(View.GONE);
        mainPanel.setVisibility(View.VISIBLE);
        TvAnim.fadeIn(mainPanel, 0L, 240L);
        // 登录成功后主动把遥控器焦点放到当前功能按键，避免触屏模式下无焦点、方向键无响应
        if (tabButtons != null && activeTab >= 0 && activeTab < tabButtons.length) {
            tabButtons[activeTab].setFocusableInTouchMode(true);
            tabButtons[activeTab].requestFocus();
        }
    }

    private String cacheSummary() {
        return PosterCache.formatSize(PosterCache.totalBytes(this)) + " / " + PosterCache.count(this)
                + " 张（上限 " + AppSettings.posterCacheMb(this) + " MB）";
    }

    private void doLogin() {
        // 登录地址固定为云端主服务器，登录页不再展示服务器地址输入框
        final String server = ServerClient.DEFAULT_SERVER;
        final String username = etUsername.getText().toString().trim();
        final String password = etPassword.getText().toString();
        if (username.length() == 0) {
            tvSetupMessage.setText("请填写用户名");
            return;
        }
        if (password.length() == 0) {
            tvSetupMessage.setText("请填写密码");
            return;
        }
        client.configure(server, username);
        tvSetupMessage.setText("正在登录…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    client.login(username, password);
                    AppLog.i("Session", "登录成功 user=" + username);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            AccountManager.addOrUpdate(MainActivity.this, username, password);
                            beginSessionChange();
                            showMain();
                            renderActiveTab();
                            refreshAll(false);
                            checkUpdate(false);
                            otaChecked = true;
                        }
                    });
                } catch (final Exception e) {
                    AppLog.w("Session", "登录失败 user=" + username + ": " + ServerClient.describeError(e, "网络错误"));
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            tvSetupMessage.setText("登录失败：" + ServerClient.describeError(e, "网络错误"));
                        }
                    });
                }
            }
        }).start();
    }

    private void refreshAll(final boolean silent) {
        loadRecords(silent);
        loadHome(silent);
    }

    /**
     * 会话变化（登录 / 切换账号 / 退出 / 登录过期）：
     *  - 递增代次，让上一账号仍在进行的异步请求结果全部失效
     *  - 重置加载标记与内存观看记录，避免 loading 卡住新账号刷新
     *  - 公共首页数据从本地快照恢复（所有账号共用），最近播放海报按新账号自己的目录读取
     */
    private void beginSessionChange() {
        AppLog.i("Session", "会话重置 -> user=" + client.getSavedUsername() + " gen=" + (sessionGeneration + 1));
        sessionGeneration++;
        loadingRecords = false;
        loadingHome = false;
        records.clear();
        homePage = HomeFeed.loadLocal(this);
    }

    private static String pageSummary(HomeFeed.Page page) {
        if (page == null) {
            return "无";
        }
        return "电影" + page.hotMovies.size() + "/剧集" + page.hotTvShows.size()
                + "/综艺" + page.hotVarietyShows.size() + "/新番" + page.bangumiToday.size();
    }

    private static String tabName(int tab) {
        switch (tab) {
            case TAB_MOVIES:
                return "热门电影";
            case TAB_TV:
                return "热门剧集";
            case TAB_VARIETY:
                return "热门综艺";
            case TAB_BANGUMI:
                return "今日新番";
            default:
                return "最近播放";
        }
    }

    private void handleAuthExpired(Exception e) {
        if (e instanceof ServerClient.ApiException && ((ServerClient.ApiException) e).code == 401) {
            client.clearSession();
            beginSessionChange();
            showSetup("登录已过期，请重新登录");
        }
    }

    // ==================== 最近观看 ====================

    private void loadRecords(final boolean silent) {
        if (!client.hasSession() || loadingRecords) {
            return;
        }
        loadingRecords = true;
        final int seq = sessionGeneration;
        final long startAt = System.currentTimeMillis();
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final JSONObject root = client.getJson("/api/playrecords");
                    final List<HistoryRecord> parsed = HistoryRecord.parseAll(root);
                    AppLog.i("Home", "观看记录 " + parsed.size() + " 条 "
                            + (System.currentTimeMillis() - startAt) + "ms");
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (seq != sessionGeneration) {
                                return;
                            }
                            loadingRecords = false;
                            records.clear();
                            records.addAll(parsed);
                            if (activeTab == TAB_RECORDS) {
                                renderActiveTab();
                            }
                            prefetchRecordPosters();
                        }
                    });
                } catch (final Exception e) {
                    AppLog.w("Home", "加载观看记录失败 "
                            + (System.currentTimeMillis() - startAt) + "ms: "
                            + ServerClient.describeError(e, "网络错误"));
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (seq != sessionGeneration) {
                                return;
                            }
                            loadingRecords = false;
                            handleAuthExpired(e);
                            if (!silent) {
                                Toast.makeText(MainActivity.this, "加载观看记录失败：" + ServerClient.describeError(e, "网络错误"), Toast.LENGTH_SHORT).show();
                            }
                        }
                    });
                }
            }
        }).start();
    }

    private void prefetchRecordPosters() {
        List<String> urls = new ArrayList<String>();
        for (int i = 0; i < records.size() && i < 24; i++) {
            HistoryRecord r = records.get(i);
            String cover = r.preferredCover();
            if (cover != null && cover.length() > 0) {
                urls.add(cover);
            }
        }
        if (!urls.isEmpty()) {
            // 最近播放海报按当前账号固化到各自本地目录
            AppLog.i("Home", "预热最近播放海报 " + urls.size() + " 张 user=" + client.getSavedUsername());
            PosterCache.prefetchUserRecords(getApplicationContext(), client,
                    client.getSavedUsername(), urls, 16);
        }
    }

    /** 公共首页（电影/剧集/综艺/新番）海报后台预热固化到公共目录，切换账号/标签直接读本地。 */
    private void prefetchHomePosters(HomeFeed.Page page) {
        if (page == null) {
            return;
        }
        List<String> urls = new ArrayList<String>();
        collectPosterUrls(page.hotMovies, urls);
        collectPosterUrls(page.hotTvShows, urls);
        collectPosterUrls(page.hotVarietyShows, urls);
        collectPosterUrls(page.bangumiToday, urls);
        if (!urls.isEmpty()) {
            AppLog.i("Home", "预热首页海报 " + urls.size() + " 张");
            PosterCache.prefetchRecent(getApplicationContext(), client, urls, 30);
        }
    }

    private static void collectPosterUrls(List<HomeFeed.Item> list, List<String> out) {
        if (list == null) {
            return;
        }
        for (int i = 0; i < list.size(); i++) {
            HomeFeed.Item item = list.get(i);
            String poster = item.bestPoster();
            if (poster != null && poster.length() > 0) {
                out.add(poster);
            }
        }
    }

    // ==================== 功能按键 + 4 列海报网格 ====================

    private void selectTab(int index) {
        if (index < 0 || index >= tabButtons.length) {
            return;
        }
        activeTab = index;
        AppLog.i("Main", "切换栏目 -> " + tabName(index));
        for (int i = 0; i < tabButtons.length; i++) {
            boolean selected = i == index;
            LiquidGlass.apply(tabButtons[i], 18f, LiquidGlassDrawable.STYLE_TEAL, 2f, false);
            tabButtons[i].setSelected(selected);
            tabButtons[i].setTextColor(selected ? 0xFF052E1A : 0xFFC7D2DE);
            tabButtons[i].setTypeface(null, selected ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        }
        if (index != TAB_RECORDS) {
            if (homePage == null) {
                // 本地固化的公共数据快照优先，缺失才向服务器请求
                homePage = HomeFeed.loadLocal(this);
            }
            if (homePage == null && !loadingHome) {
                loadHome(true);
            }
        }
        gvContent.setNextFocusUpId(tabButtons[index].getId());
        renderActiveTab();
        TvAnim.fadeIn(gvContent, 0L, 220L);
    }

    private void renderActiveTab() {
        if (gvContent == null || gridAdapter == null) {
            return;
        }
        gridItems.clear();
        if (activeTab == TAB_RECORDS) {
            for (int i = 0; i < records.size() && i < GRID_PAGE_SIZE; i++) {
                HistoryRecord r = records.get(i);
                GridEntry entry = new GridEntry();
                entry.title = r.title == null ? "" : r.title;
                StringBuilder meta = new StringBuilder();
                meta.append("第 ").append(r.index).append(" 集");
                if (r.totalEpisodes > 1) {
                    meta.append(" / 共 ").append(r.totalEpisodes).append(" 集");
                }
                if (r.totalTime > 0) {
                    int percent = (int) Math.min(100, r.playTime * 100 / Math.max(1, r.totalTime));
                    meta.append(" · ").append(percent).append("%");
                }
                if (r.sourceName != null && r.sourceName.length() > 0) {
                    meta.append(" · ").append(r.sourceName);
                }
                entry.meta = meta.toString();
                if (r.totalTime > 0) {
                    entry.progress = (int) Math.max(0, Math.min(100, r.playTime * 100L / Math.max(1, r.totalTime)));
                }
                entry.poster = r.preferredCover();
                entry.fallbackPoster = r.cover;
                entry.record = r;
                gridItems.add(entry);
            }
            showEmpty(gridItems.isEmpty(), "暂无播放记录，可按「搜索」找片");
        } else {
            List<HomeFeed.Item> list = null;
            if (homePage != null) {
                if (activeTab == TAB_MOVIES) {
                    list = homePage.hotMovies;
                } else if (activeTab == TAB_TV) {
                    list = homePage.hotTvShows;
                } else if (activeTab == TAB_VARIETY) {
                    list = homePage.hotVarietyShows;
                } else if (activeTab == TAB_BANGUMI) {
                    list = homePage.bangumiToday;
                }
            }
            if (list != null) {
                for (int i = 0; i < list.size() && i < GRID_PAGE_SIZE; i++) {
                    HomeFeed.Item item = list.get(i);
                    GridEntry entry = new GridEntry();
                    entry.title = item.title == null ? "" : item.title;
                    // 海报风格对齐 Web/手机端：评分放海报左上角角标，标题居中放在海报下方，不再显示副信息行
                    entry.rating = item.rate == null ? "" : item.rate.trim();
                    entry.meta = "";
                    entry.poster = item.bestPoster();
                    entry.item = item;
                    gridItems.add(entry);
                }
            }
            String tip = (homePage == null && loadingHome) ? "正在加载…" : "暂无数据";
            showEmpty(gridItems.isEmpty(), tip);
        }
        updateSectionHeader();
        AppLog.i("Main", "渲染栏目 " + tabName(activeTab) + " " + gridItems.size() + " 项");
        scaledCard = null;
        gridAdapter.notifyDataSetChanged();
        gvContent.post(new Runnable() {
            @Override
            public void run() {
                gridAdapter.notifyDataSetChanged();
            }
        });
    }

    private View scaledCard;

    /** 放大并高亮当前选中的海报卡片（不清除其他卡片状态，GridView 回收复用时会自然复位）。 */
    private void applyCardFocus(View view) {
        if (view == null || view == scaledCard) {
            return;
        }
        clearCardFocus();
        scaledCard = view;
        TvAnim.applyFocusVisual(view, true);
    }

    private void clearCardFocus() {
        if (scaledCard != null) {
            final View old = scaledCard;
            scaledCard = null;
            TvAnim.applyFocusVisual(old, false);
        }
    }

    /** 栏目标题行：栏目名 + 数量徽标 + 右侧提示语（对齐手机端 V1.5.9） */
    private void updateSectionHeader() {
        TextView tvTitle = (TextView) findViewById(R.id.tv_section_title);
        TextView tvCount = (TextView) findViewById(R.id.tv_section_count);
        TextView tvTip = (TextView) findViewById(R.id.tv_section_tip);
        String title;
        String tip;
        switch (activeTab) {
            case TAB_MOVIES:
                title = getString(R.string.title_hot_movies);
                tip = "高分佳片 · 每日更新";
                break;
            case TAB_TV:
                title = getString(R.string.title_hot_tv);
                tip = "热播好剧 · 一次看爽";
                break;
            case TAB_VARIETY:
                title = getString(R.string.title_hot_variety);
                tip = "下饭综艺 · 实时热播";
                break;
            case TAB_BANGUMI:
                title = getString(R.string.title_bangumi);
                tip = "新番速递 · 追番不迷路";
                break;
            default:
                title = getString(R.string.title_recent_play);
                tip = "长按海报删除观看记录";
                break;
        }
        if (tvTitle != null) {
            tvTitle.setText(title);
        }
        if (tvTip != null) {
            tvTip.setText(tip);
        }
        if (tvCount != null) {
            int count = gridItems.size();
            if (count > 0 && !(activeTab != TAB_RECORDS && homePage == null)) {
                tvCount.setText(count + (activeTab == TAB_RECORDS ? " 条" : " 部"));
                tvCount.setVisibility(View.VISIBLE);
            } else {
                tvCount.setVisibility(View.GONE);
            }
        }
    }

    private void showEmpty(boolean empty, String text) {
        if (tvEmpty != null) {
            tvEmpty.setText(text);
            tvEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        }
        if (gvContent != null) {
            gvContent.setVisibility(empty ? View.GONE : View.VISIBLE);
        }
    }

    private void openEntry(GridEntry entry) {
        if (entry == null) {
            return;
        }
        if (entry.record != null) {
            openRecord(entry.record);
        } else if (entry.item != null) {
            openProgram(entry.item);
        }
    }

    private int lastPosterHeight = 0;

    /** 按 16:9 电视屏幕实际宽高计算海报高度：扣除卡片 6dp 内缩留边，保持 2:3 竖版比例，2 行完整显示不裁切。 */
    private int computePosterHeight() {
        int gridW = gvContent != null ? gvContent.getWidth() : 0;
        if (gridW <= 0) {
            gridW = getResources().getDisplayMetrics().widthPixels - dp(92);
        }
        int gridH = gvContent != null ? gvContent.getHeight() : 0;
        int spacing = dp(8);
        int padding = dp(4);
        int colW = (gridW - padding * 2 - spacing * (GRID_COLS - 1)) / GRID_COLS;
        int posterW = Math.max(dp(50), colW - dp(12));
        int h = posterW * 3 / 2;
        if (gridH > 0) {
            int maxH = (gridH - padding * 2 - spacing * (GRID_ROWS - 1) - dp(12) * GRID_ROWS - dp(28) * GRID_ROWS) / GRID_ROWS;
            if (maxH > dp(60) && h > maxH) {
                h = maxH;
            }
        }
        return Math.max(dp(80), h);
    }

    /** T2.4.13-beta：液态悬浮玻璃 — 顶栏搜索胶囊、圆形按钮、分区 Tab、登录面板与主按钮 */
    private void applyLiquidGlass() {
        LiquidGlass.apply(findViewById(R.id.btn_search), 24f, LiquidGlassDrawable.STYLE_GLASS, 5f, true);
        LiquidGlass.circle(findViewById(R.id.btn_refresh), LiquidGlassDrawable.STYLE_GLASS, 4f, true);
        LiquidGlass.circle(findViewById(R.id.btn_settings), LiquidGlassDrawable.STYLE_GLASS, 4f, true);
        LiquidGlass.circle(findViewById(R.id.btn_users), LiquidGlassDrawable.STYLE_GLASS, 4f, true);
        for (TextView tab : tabButtons) {
            LiquidGlass.apply(tab, 18f, LiquidGlassDrawable.STYLE_TEAL, 2f, false);
        }
        LiquidGlass.apply(findViewById(R.id.setup_panel), 24f, LiquidGlassDrawable.STYLE_GLASS, 12f, true);
        LiquidGlass.apply(findViewById(R.id.btn_login), 12f, LiquidGlassDrawable.STYLE_BLUE, 4f, true);
        if (gvContent != null) {
            gvContent.setClipChildren(false);
            gvContent.setClipToPadding(false);
        }
    }

    private class PosterGridAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return gridItems.size();
        }

        @Override
        public Object getItem(int position) {
            return gridItems.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View card = convertView;
            if (card == null) {
                card = LayoutInflater.from(MainActivity.this).inflate(R.layout.item_poster_grid, parent, false);
                LiquidGlass.apply(card, 16f, LiquidGlassDrawable.STYLE_GLASS, 4f, false);
            }
            final GridEntry entry = gridItems.get(position);
            TextView tvTitle = (TextView) card.findViewById(R.id.tv_poster_title);
            TextView tvMeta = (TextView) card.findViewById(R.id.tv_poster_meta);
            TextView tvRating = (TextView) card.findViewById(R.id.tv_poster_rating);
            View posterWrap = card.findViewById(R.id.poster_wrap);
            ImageView ivPoster = (ImageView) card.findViewById(R.id.iv_poster);
            tvTitle.setText(entry.title);
            if (entry.meta != null && entry.meta.length() > 0) {
                tvMeta.setText(entry.meta);
                tvMeta.setVisibility(View.VISIBLE);
            } else {
                tvMeta.setVisibility(View.GONE);
            }
            if (entry.rating != null && entry.rating.length() > 0) {
                tvRating.setText("★ " + entry.rating);
                tvRating.setVisibility(View.VISIBLE);
            } else {
                tvRating.setVisibility(View.GONE);
            }
            View progressTrack = card.findViewById(R.id.poster_progress_track);
            View progressFill = card.findViewById(R.id.poster_progress_fill);
            View progressRest = card.findViewById(R.id.poster_progress_rest);
            if (entry.progress >= 0) {
                progressTrack.setVisibility(View.VISIBLE);
                int percent = Math.max(0, Math.min(100, entry.progress));
                LinearLayout.LayoutParams fillLp = (LinearLayout.LayoutParams) progressFill.getLayoutParams();
                fillLp.weight = percent;
                progressFill.setLayoutParams(fillLp);
                LinearLayout.LayoutParams restLp = (LinearLayout.LayoutParams) progressRest.getLayoutParams();
                restLp.weight = 100 - percent;
                progressRest.setLayoutParams(restLp);
            } else {
                progressTrack.setVisibility(View.GONE);
            }
            int gridW = gvContent.getWidth();
            int spacing = dp(8);
            int padding = dp(4);
            int colW = gridW > 0 ? (gridW - padding * 2 - spacing * (GRID_COLS - 1)) / GRID_COLS : dp(138);
            int posterW = Math.max(dp(50), colW - dp(12));
            int posterH = computePosterHeight();
            lastPosterHeight = posterH;
            ViewGroup.LayoutParams wrapLp = posterWrap.getLayoutParams();
            if (wrapLp != null && (wrapLp.height != posterH || wrapLp.width != ViewGroup.LayoutParams.MATCH_PARENT)) {
                wrapLp.width = ViewGroup.LayoutParams.MATCH_PARENT;
                wrapLp.height = posterH;
                posterWrap.setLayoutParams(wrapLp);
            }
            if (Build.VERSION.SDK_INT >= 21) {
                // 圆角裁剪加在整张卡片上；卡片内缩 6dp 留边，海报四角完整落在圆角内不被裁切
                card.setClipToOutline(true);
                card.setOutlineProvider(CARD_OUTLINE);
            }
            // 最近播放海报按当前账号读取本地固化目录；公共海报共用公共目录
            ImageLoader.load(MainActivity.this, client, client.getSavedUsername(),
                    entry.poster, entry.fallbackPoster, ivPoster, Math.max(1, posterW), Math.max(1, posterH));
            return card;
        }
    }

    // ==================== 首页热门 ====================

    private void loadHome(final boolean silent) {
        if (!client.hasSession() || loadingHome) {
            return;
        }
        loadingHome = true;
        final int seq = sessionGeneration;
        final long startAt = System.currentTimeMillis();
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final HomeFeed.Page page = HomeFeed.fetch(MainActivity.this, client, 20);
                    AppLog.i("Home", "首页刷新成功 " + (System.currentTimeMillis() - startAt) + "ms "
                            + pageSummary(page));
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (seq != sessionGeneration) {
                                return;
                            }
                            loadingHome = false;
                            homePage = page;
                            if (activeTab != TAB_RECORDS) {
                                renderActiveTab();
                            }
                            prefetchHomePosters(page);
                        }
                    });
                } catch (final Exception e) {
                    AppLog.w("Home", "首页刷新失败 " + (System.currentTimeMillis() - startAt) + "ms: "
                            + ServerClient.describeError(e, "网络错误"));
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (seq != sessionGeneration) {
                                return;
                            }
                            loadingHome = false;
                            handleAuthExpired(e);
                            if (activeTab != TAB_RECORDS) {
                                renderActiveTab();
                            }
                            if (!silent) {
                                Toast.makeText(MainActivity.this, "加载首页热门失败：" + ServerClient.describeError(e, "网络错误"), Toast.LENGTH_SHORT).show();
                            }
                        }
                    });
                }
            }
        }).start();
    }

    // ==================== 删除观看记录（长按海报） ====================

    /** 长按最近播放海报：弹出深色确认框，确认后调用 DELETE /api/playrecords?key= 删除记录。 */
    private void confirmDeleteRecord(final HistoryRecord record) {
        if (record == null || record.key == null || record.key.length() == 0 || isFinishing()) {
            return;
        }
        View content = getLayoutInflater().inflate(R.layout.dialog_account_confirm, null, false);
        final Dialog dialog = new Dialog(this, R.style.AppDialog);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(content);
        dialog.setCanceledOnTouchOutside(true);
        ((TextView) content.findViewById(R.id.tv_confirm_title)).setText("删除观看记录");
        ((TextView) content.findViewById(R.id.tv_confirm_message)).setText(
                "确定删除《" + record.title + "》的观看记录吗？\n\n删除后该片将从「最近播放」中移除，无法恢复。");
        ((TextView) content.findViewById(R.id.btn_confirm_ok)).setText("删除");
        View cancel = content.findViewById(R.id.btn_confirm_cancel);
        View ok = content.findViewById(R.id.btn_confirm_ok);
        TvAnim.focusScale(cancel);
        TvAnim.focusScale(ok);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        ok.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                deleteRecord(record);
            }
        });
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface d) {
                if (gvContent != null && gvContent.getVisibility() == View.VISIBLE) {
                    gvContent.requestFocus();
                }
            }
        });
        dialog.show();
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int screenW = getResources().getDisplayMetrics().widthPixels;
            int width = Math.min(dp(560), (int) (screenW * 0.86f));
            window.setLayout(width, WindowManager.LayoutParams.WRAP_CONTENT);
            window.setGravity(Gravity.CENTER);
            WindowManager.LayoutParams lp = window.getAttributes();
            lp.dimAmount = 0.68f;
            window.setAttributes(lp);
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }
        View card = content;
        if (content instanceof ViewGroup && ((ViewGroup) content).getChildCount() > 0) {
            card = ((ViewGroup) content).getChildAt(0);
        }
        TvAnim.popIn(card);
        cancel.requestFocus();
    }

    private void deleteRecord(final HistoryRecord record) {
        final String key = record.key;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    client.deleteJson("/api/playrecords?key=" + ServerClient.enc(key));
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            for (int i = records.size() - 1; i >= 0; i--) {
                                HistoryRecord r = records.get(i);
                                if (key.equals(r.key)) {
                                    records.remove(i);
                                }
                            }
                            if (activeTab == TAB_RECORDS) {
                                renderActiveTab();
                            }
                            Toast.makeText(MainActivity.this, "已删除观看记录", Toast.LENGTH_SHORT).show();
                            if (gvContent.getVisibility() == View.VISIBLE) {
                                gvContent.requestFocus();
                            }
                        }
                    });
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            handleAuthExpired(e);
                            Toast.makeText(MainActivity.this,
                                    "删除失败：" + ServerClient.describeError(e, "网络错误"),
                                    Toast.LENGTH_SHORT).show();
                        }
                    });
                }
            }
        }).start();
    }

    private void openProgram(HomeFeed.Item item) {
        Intent intent = new Intent(this, DetailActivity.class);
        intent.putExtra("title", item.title);
        intent.putExtra("year", item.year);
        intent.putExtra("douban_id", item.fromDouban ? item.id : "");
        intent.putExtra("poster", item.bestPoster());
        startActivity(intent);
    }

    // ==================== 设置（自绘可聚焦列表，遥控器可操作） ====================

    private void showSettingsDialog() {
        final String bufferLabel = AppSettings.bufferModeLabel(AppSettings.bufferMode(this));
        String details = "版本：" + ServerClient.versionName(this)
                + "\n账号：" + (client.getSavedUsername().length() > 0 ? client.getSavedUsername() : "未登录")
                + "\n海报缓存：" + cacheSummary()
                + "\n缓冲模式：" + bufferLabel;
        final String[] items = new String[] {
                "切换缓冲模式",
                "设置海报缓存上限",
                "清理海报缓存",
                "检查更新",
                "查看运行日志",
                "退出登录"
        };

        final LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(20);
        box.setPadding(pad, dp(12), pad, dp(8));

        TextView tvDetails = new TextView(this);
        tvDetails.setText(details);
        tvDetails.setTextColor(0xFFB7C4D3);
        tvDetails.setTextSize(13);
        tvDetails.setLineSpacing(dp(1), 1f);
        box.addView(tvDetails);

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(box, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("设置")
                .setView(scroll)
                .setNegativeButton("关闭", null)
                .create();

        for (int i = 0; i < items.length; i++) {
            final int which = i;
            TextView row = new TextView(this);
            row.setText(items[i]);
            row.setTextColor(0xFFFFFFFF);
            row.setTextSize(15);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(16), dp(8), dp(16), dp(8));
            row.setBackgroundResource(R.drawable.btn_ghost_bg);
            row.setFocusable(true);
            row.setFocusableInTouchMode(true);
            row.setClickable(true);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(5);
            row.setLayoutParams(lp);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dialog.dismiss();
                    if (which == 0) {
                        showBufferModeDialog();
                    } else if (which == 1) {
                        showCacheLimitDialog();
                    } else if (which == 2) {
                        confirmClearCache();
                    } else if (which == 3) {
                        checkUpdate(true);
                    } else if (which == 4) {
                        showLogsDialog();
                    } else if (which == 5) {
                        confirmLogout();
                    }
                }
            });
            box.addView(row);
        }
        dialog.show();
    }

    private void confirmSwitchAccount() {
        new AlertDialog.Builder(this)
                .setTitle("切换账号 / 重新登录")
                .setMessage("将退出当前账号并返回登录界面，云端观看记录不会丢失。")
                .setPositiveButton("确定退出", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        logoutToSetup("请重新登录");
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void confirmLogout() {
        final String user = client.getSavedUsername();
        String message = user.length() > 0
                ? "确定退出账号「" + user + "」吗？退出后需要重新输入用户名和密码登录。"
                : "确定退出登录吗？";
        new AlertDialog.Builder(this)
                .setTitle("退出登录")
                .setMessage(message)
                .setPositiveButton("退出登录", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        logoutToSetup("已退出登录");
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void logoutToSetup(String message) {
        client.clearSession();
        beginSessionChange();
        showSetup(message);
    }

    private void showBufferModeDialog() {
        final String[] modes = new String[] { AppSettings.BUFFER_STANDARD, AppSettings.BUFFER_ENHANCED, AppSettings.BUFFER_MAX };
        final String[] labels = new String[] {
                "默认模式（标准缓冲，适合大多数网络）",
                "增强模式（1.5 倍缓冲，适合普通家庭网络）",
                "强力模式（3 倍大缓冲，适合不稳定网络）"
        };
        int checked = 0;
        String current = AppSettings.bufferMode(this);
        for (int i = 0; i < modes.length; i++) {
            if (modes[i].equals(current)) {
                checked = i;
            }
        }
        new AlertDialog.Builder(this)
                .setTitle("播放缓冲模式")
                .setSingleChoiceItems(labels, checked, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        AppSettings.setBufferMode(MainActivity.this, modes[which]);
                        dialog.dismiss();
                        Toast.makeText(MainActivity.this, "已切换为" + AppSettings.bufferModeLabel(modes[which]), Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void showCacheLimitDialog() {
        final int[] choices = AppSettings.CACHE_MB_CHOICES;
        final String[] labels = new String[choices.length];
        int checked = 0;
        int current = AppSettings.posterCacheMb(this);
        for (int i = 0; i < choices.length; i++) {
            labels[i] = choices[i] + " MB";
            if (choices[i] == current) {
                checked = i;
            }
        }
        new AlertDialog.Builder(this)
                .setTitle("海报缓存上限（超出后自动删除最久未使用的海报）")
                .setSingleChoiceItems(labels, checked, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        AppSettings.setPosterCacheMb(MainActivity.this, choices[which]);
                        PosterCache.trim(MainActivity.this, AppSettings.posterCacheMaxBytes(MainActivity.this));
                        dialog.dismiss();
                        Toast.makeText(MainActivity.this, "海报缓存上限已设为 " + choices[which] + " MB", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void confirmClearCache() {
        new AlertDialog.Builder(this)
                .setTitle("清理海报缓存")
                .setMessage("将删除本地已缓存的 " + PosterCache.count(this) + " 张海报（"
                        + PosterCache.formatSize(PosterCache.totalBytes(this)) + "），下次浏览时会重新下载。")
                .setPositiveButton("清理", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        PosterCache.clear(MainActivity.this);
                        Toast.makeText(MainActivity.this, "海报缓存已清空", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    // ==================== 运行日志 ====================

    private void showLogsDialog() {
        final View content = getLayoutInflater().inflate(R.layout.dialog_logs, null, false);
        final Dialog dialog = new Dialog(this, R.style.AppDialog);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(content);
        dialog.setCanceledOnTouchOutside(true);

        final TextView tvContent = (TextView) content.findViewById(R.id.tv_logs_content);
        final TextView tvPath = (TextView) content.findViewById(R.id.tv_logs_path);
        final ScrollView scroll = (ScrollView) content.findViewById(R.id.scroll_logs);
        final View btnCopy = content.findViewById(R.id.btn_logs_copy);
        final View btnClear = content.findViewById(R.id.btn_logs_clear);
        final View btnClose = content.findViewById(R.id.btn_logs_close);
        final Runnable refresh = new Runnable() {
            @Override
            public void run() {
                tvContent.setText(AppLog.readTail(MainActivity.this));
                tvPath.setText(AppLog.logDirPath(MainActivity.this) + "/gytv.log · "
                        + PosterCache.formatSize(AppLog.logSize(MainActivity.this)));
                scroll.post(new Runnable() {
                    @Override
                    public void run() {
                        scroll.fullScroll(View.FOCUS_DOWN);
                    }
                });
            }
        };
        refresh.run();

        btnCopy.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean ok = AppLog.copyToClipboard(MainActivity.this,
                        AppLog.readTail(MainActivity.this));
                Toast.makeText(MainActivity.this,
                        ok ? "日志已复制到剪贴板" : "复制失败", Toast.LENGTH_SHORT).show();
            }
        });
        btnClear.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                AppLog.clear(MainActivity.this);
                refresh.run();
                Toast.makeText(MainActivity.this, "日志已清空", Toast.LENGTH_SHORT).show();
            }
        });
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface d) {
                if (gvContent != null && gvContent.getVisibility() == View.VISIBLE) {
                    gvContent.requestFocus();
                }
            }
        });

        dialog.show();
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int screenW = getResources().getDisplayMetrics().widthPixels;
            int width = Math.min(dp(860), (int) (screenW * 0.9f));
            window.setLayout(width, WindowManager.LayoutParams.WRAP_CONTENT);
            window.setGravity(Gravity.CENTER);
            WindowManager.LayoutParams lp = window.getAttributes();
            lp.dimAmount = 0.68f;
            window.setAttributes(lp);
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }
        View card = content;
        if (content instanceof ViewGroup && ((ViewGroup) content).getChildCount() > 0) {
            card = ((ViewGroup) content).getChildAt(0);
        }
        TvAnim.popIn(card);
        btnCopy.setFocusableInTouchMode(true);
        btnClear.setFocusableInTouchMode(true);
        btnClose.setFocusableInTouchMode(true);
        btnCopy.requestFocus();
    }

    // ==================== 账号管理（本机账号，与手机端对齐） ====================

    private void showAccountsDialog() {
        AccountManager.showDialog(this, client, new AccountManager.Listener() {
            @Override
            public void onAccountSwitched(String username) {
                AppLog.i("Session", "账号切换完成 -> " + username);
                if (client.hasSession()) {
                    // 切换账号：清空上一账号的内存记录并递增会话代次，公共缓存继续复用
                    beginSessionChange();
                    showMain();
                    renderActiveTab();
                    refreshAll(true);
                }
            }
        });
    }

    // ==================== 更新与播放 ====================

    private void checkUpdate(final boolean interactive) {
        final String current = ServerClient.versionName(this);
        OtaUpdater.check(client, current, new OtaUpdater.CheckCallback() {
            @Override
            public void onResult(final OtaUpdater.UpdateInfo info, final String latestVersion) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing()) {
                            return;
                        }
                        if (info != null) {
                            OtaUpdater.showUpdateDialog(MainActivity.this, client, info);
                        } else if (interactive) {
                            Toast.makeText(MainActivity.this,
                                    latestVersion.length() == 0 ? "服务器上还没有 TV 端安装包"
                                            : "当前已是最新版本 " + latestVersion,
                                    Toast.LENGTH_LONG).show();
                        }
                    }
                });
            }

            @Override
            public void onError(final String message) {
                if (interactive) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            Toast.makeText(MainActivity.this, "检查更新失败：" + message, Toast.LENGTH_LONG).show();
                        }
                    });
                }
            }
        });
    }

    private void openRecord(HistoryRecord record) {
        Intent intent = new Intent(this, PlayerActivity.class);
        intent.putExtra("source", record.source);
        intent.putExtra("id", record.id);
        intent.putExtra("title", record.title);
        intent.putExtra("year", record.year);
        intent.putExtra("episode_index", record.index);
        intent.putExtra("play_time", record.playTime);
        intent.putExtra("search_title", record.searchTitle);
        intent.putExtra("prefer_route", true);
        startActivity(intent);
    }
}
