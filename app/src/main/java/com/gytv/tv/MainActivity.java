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
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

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

    private static final int GRID_COLS = 7;
    private static final int GRID_ROWS = 2;
    private static final int GRID_PAGE_SIZE = GRID_COLS * GRID_ROWS;

    private static final int TAB_RECORDS = 0;
    private static final int TAB_MOVIES = 1;
    private static final int TAB_TV = 2;
    private static final int TAB_VARIETY = 3;
    /** T2.4.17：最近播放独立栏目（同电影/剧集一样铺开海报墙）；T2.4.25 移除动漫标签 */
    private static final int TAB_RECENT = 4;

    private ServerClient client;
    private View setupPanel;
    private View mainPanel;
    private EditText etUsername;
    private EditText etPassword;
    private TextView tvSetupMessage;
    private GridView gvContent;
    private TextView tvEmpty;
    private View[] navButtons;
    private View homeBackdrop;
    private View homePanel;
    private View sectionPanel;
    private View heroInfo;
    private ImageView ivHeroBg;
    private View btnHeroPlay;
    private View btnHeroDelete;
    private TextView tvHeroEyebrow;
    private TextView tvHeroTitle;
    private TextView tvHeroMeta;
    private TextView tvHeroPlayLabel;
    private TextView tvHeroPlayEp;
    private TextView tvHomeEmpty;
    private TextView tvRowSub;
    private HorizontalScrollView svRecords;
    private LinearLayout llRecords;
    private TextView tvClock;
    private HistoryRecord heroRecord;
    private String heroBgKey = "";
    private int sectionTotal = 0;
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
    private final Runnable clockRunnable = new Runnable() {
        @Override
        public void run() {
            updateClock();
            main.postDelayed(this, 30000L);
        }
    };
    private boolean longPressFired = false;
    private final Runnable longPressRunnable = new Runnable() {
        @Override
        public void run() {
            if (longPressFired || (activeTab != TAB_RECORDS && activeTab != TAB_RECENT) || gvContent == null) {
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
        /** T2.4.28：右上角标（播放记录显示总集数，如「全 32 集」） */
        String badge = "";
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
        // T2.4.17：Apple TV 风格极简桌面（深空底 + Top Shelf 主视觉 + 继续观看横向卡片 + 极简海报墙）
        getWindow().setBackgroundDrawableResource(R.drawable.tv_home_bg);
        // 极简桌面隐藏系统状态栏，由右上角自绘时钟承担时间显示
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        setContentView(R.layout.activity_main);

        setupPanel = findViewById(R.id.setup_panel);
        mainPanel = findViewById(R.id.main_panel);
        etUsername = (EditText) findViewById(R.id.et_username);
        etPassword = (EditText) findViewById(R.id.et_password);
        tvSetupMessage = (TextView) findViewById(R.id.tv_setup_message);
        gvContent = (GridView) findViewById(R.id.gv_content);
        tvEmpty = (TextView) findViewById(R.id.tv_empty);
        homeBackdrop = findViewById(R.id.home_backdrop);
        homePanel = findViewById(R.id.home_panel);
        sectionPanel = findViewById(R.id.section_panel);
        heroInfo = findViewById(R.id.hero_info);
        ivHeroBg = (ImageView) findViewById(R.id.iv_hero_bg);
        btnHeroPlay = findViewById(R.id.btn_hero_play);
        btnHeroDelete = findViewById(R.id.btn_hero_delete);
        tvHeroEyebrow = (TextView) findViewById(R.id.tv_hero_eyebrow);
        tvHeroTitle = (TextView) findViewById(R.id.tv_hero_title);
        tvHeroMeta = (TextView) findViewById(R.id.tv_hero_meta);
        tvHeroPlayLabel = (TextView) findViewById(R.id.tv_hero_play_label);
        tvHeroPlayEp = (TextView) findViewById(R.id.tv_hero_play_ep);
        tvHomeEmpty = (TextView) findViewById(R.id.tv_home_empty);
        tvRowSub = (TextView) findViewById(R.id.tv_row_sub);
        svRecords = (HorizontalScrollView) findViewById(R.id.sv_records);
        llRecords = (LinearLayout) findViewById(R.id.ll_records);
        tvClock = (TextView) findViewById(R.id.tv_clock);

        gridAdapter = new PosterGridAdapter();
        gvContent.setAdapter(gridAdapter);
        gvContent.setFocusableInTouchMode(true);
        // 焦点由 GridView 自身持有、当前选中项由 onItemSelected 回调驱动放大高亮
        gvContent.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                // 焦点在导航上自动切栏目时 GridView 尚未聚焦，不提前高亮选中卡片
                if (gvContent.isFocused()) {
                    applyCardFocus(view);
                }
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
                    // 进入海报墙默认从第 1 张开始；post 到焦点事件处理完后再定位，避免被 GridView 按导航水平位置选中中间列
                    gvContent.post(new Runnable() {
                        @Override
                        public void run() {
                            if (!gvContent.isFocused()) {
                                return;
                            }
                            gvContent.setSelection(0);
                            View selected = gvContent.getSelectedView();
                            if (selected == null && gvContent.getChildCount() > 0) {
                                selected = gvContent.getChildAt(0);
                            }
                            applyCardFocus(selected);
                        }
                    });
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

        // 顶部极简文字导航：首页 / 电影 / 剧集 / 综艺 / 最近播放（T2.4.25 移除动漫）
        navButtons = new View[] {
                findViewById(R.id.nav_home),
                findViewById(R.id.nav_movies),
                findViewById(R.id.nav_tv),
                findViewById(R.id.nav_variety),
                findViewById(R.id.nav_recent)
        };
        for (int i = 0; i < navButtons.length; i++) {
            final int index = i;
            navButtons[i].setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectTab(index, true);
                }
            });
            // T2.4.17：遥控器光标移到导航标签即自动切换栏目，无需按确认键
            navButtons[i].setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override
                public void onFocusChange(View v, boolean hasFocus) {
                    if (hasFocus && !v.isInTouchMode() && index != activeTab) {
                        selectTab(index, false);
                    }
                }
            });
        }
        int[] topBtnIds = new int[] { R.id.btn_search, R.id.btn_refresh, R.id.btn_settings, R.id.btn_users };
        for (int id : topBtnIds) {
            View b = findViewById(id);
            TvAnim.focusScale(b);
            TvAnim.pressScale(b);
        }
        TvAnim.focusScale(btnHeroPlay);
        TvAnim.focusScale(btnHeroDelete);
        TvAnim.pressScale(btnHeroPlay);
        TvAnim.pressScale(btnHeroDelete);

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
        btnHeroPlay.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (heroRecord != null) {
                    openRecord(heroRecord);
                }
            }
        });
        btnHeroDelete.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (heroRecord != null) {
                    confirmDeleteRecord(heroRecord);
                }
            }
        });

        TvGlyphView brandGlyph = (TvGlyphView) findViewById(R.id.brand_glyph);
        if (brandGlyph != null) {
            brandGlyph.setIcon(TvGlyphView.ICON_PLAY);
            brandGlyph.setIconColor(0xFF05070B);
        }
        TvGlyphView searchIcon = (TvGlyphView) findViewById(R.id.iv_search_glyph);
        if (searchIcon != null) {
            searchIcon.setIcon(TvGlyphView.ICON_SEARCH);
            searchIcon.setIconColor(0xCCFFFFFF);
        }
        TvGlyphView refreshIcon = (TvGlyphView) findViewById(R.id.iv_refresh_glyph);
        if (refreshIcon != null) {
            refreshIcon.setIcon(TvGlyphView.ICON_REPLAY);
            refreshIcon.setIconColor(0xCCFFFFFF);
        }
        TvGlyphView settingsIcon = (TvGlyphView) findViewById(R.id.iv_settings_glyph);
        if (settingsIcon != null) {
            settingsIcon.setIcon(TvGlyphView.ICON_GEAR);
            settingsIcon.setIconColor(0xCCFFFFFF);
        }
        TvGlyphView userIcon = (TvGlyphView) findViewById(R.id.iv_users_glyph);
        if (userIcon != null) {
            userIcon.setIcon(TvGlyphView.ICON_USER);
            userIcon.setIconColor(0xCCFFFFFF);
        }
        TvGlyphView heroPlayIcon = (TvGlyphView) findViewById(R.id.hero_play_icon);
        if (heroPlayIcon != null) {
            heroPlayIcon.setIcon(TvGlyphView.ICON_PLAY);
            heroPlayIcon.setIconColor(0xFF05070B);
        }
        TvGlyphView heroDeleteIcon = (TvGlyphView) findViewById(R.id.hero_delete_icon);
        if (heroDeleteIcon != null) {
            heroDeleteIcon.setIcon(TvGlyphView.ICON_TRASH);
            heroDeleteIcon.setIconColor(0xFFFFFFFF);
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
        updateNavSelection();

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
        updateClock();
        main.removeCallbacks(clockRunnable);
        main.postDelayed(clockRunnable, 30000L);
        if (client.hasSession() && mainPanel.getVisibility() == View.VISIBLE) {
            refreshAll(true);
        }
        if (!otaChecked) {
            checkUpdate(false);
            otaChecked = true;
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        // 更新弹窗等系统对话框关闭后焦点可能丢失：回到主界面时给内容一个默认焦点，保证遥控器可继续操作
        if (hasFocus && client != null && mainPanel != null
                && mainPanel.getVisibility() == View.VISIBLE && getCurrentFocus() == null) {
            restoreContentFocus();
        }
    }

    @Override
    protected void onPause() {
        main.removeCallbacks(clockRunnable);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        main.removeCallbacks(clockRunnable);
        main.removeCallbacks(longPressRunnable);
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
                if (!longPressFired && (activeTab == TAB_RECORDS || activeTab == TAB_RECENT)
                        && pos < gridItems.size() && gridItems.get(pos).record != null) {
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

    /** 弹窗关闭 / 删除记录后，把焦点还给当前内容（首页卡片行或海报网格），避免遥控器无处可去。 */
    private void restoreContentFocus() {
        if (activeTab == TAB_RECORDS) {
            if (llRecords != null && llRecords.getChildCount() > 0) {
                llRecords.getChildAt(0).requestFocus();
            } else if (navButtons != null && navButtons.length > 0) {
                navButtons[0].requestFocus();
            }
        } else if (gvContent != null && gvContent.getVisibility() == View.VISIBLE) {
            gvContent.requestFocus();
        } else if (navButtons != null && activeTab >= 0 && activeTab < navButtons.length) {
            navButtons[activeTab].requestFocus();
        }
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
        updateClock();
        renderActiveTab();
        TvAnim.fadeIn(mainPanel, 0L, 240L);
        // 登录成功后主动把遥控器焦点放到当前内容/导航，避免触屏模式下无焦点、方向键无响应
        if (activeTab == TAB_RECORDS && llRecords != null && llRecords.getChildCount() > 0) {
            llRecords.getChildAt(0).requestFocus();
        } else if (navButtons != null && activeTab >= 0 && activeTab < navButtons.length) {
            navButtons[activeTab].requestFocus();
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
                return "电影";
            case TAB_TV:
                return "剧集";
            case TAB_VARIETY:
                return "综艺";
            case TAB_RECENT:
                return "最近播放";
            default:
                return "首页";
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
                            if (activeTab == TAB_RECORDS || activeTab == TAB_RECENT) {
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

    // ==================== 极简导航 + 首页 Top Shelf + 海报墙 ====================

    private void updateClock() {
        if (tvClock != null) {
            tvClock.setText(new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date()));
        }
    }

    private void updateNavSelection() {
        if (navButtons == null) {
            return;
        }
        for (int i = 0; i < navButtons.length; i++) {
            if (navButtons[i] != null) {
                navButtons[i].setSelected(i == activeTab);
            }
        }
    }

    private void updateNavFocusTargets() {
        if (navButtons == null) {
            return;
        }
        // 下方向键统一进入当前可见的内容区（首页 → 主按钮；分区 → 海报网格），避免指向隐藏视图导致焦点丢失
        int downId = activeTab == TAB_RECORDS
                ? (records.isEmpty() ? View.NO_ID : R.id.btn_hero_play)
                : R.id.gv_content;
        for (int i = 0; i < navButtons.length; i++) {
            if (navButtons[i] != null) {
                navButtons[i].setNextFocusDownId(downId);
            }
        }
        if (gvContent != null && activeTab >= 0 && activeTab < navButtons.length) {
            gvContent.setNextFocusUpId(navButtons[activeTab].getId());
        }
    }

    /**
     * 切换栏目。
     * @param takeContentFocus true：点击/确认切换，焦点交给内容区；false：遥控器光标移动自动切换，焦点留在导航标签上
     */
    private void selectTab(int index, boolean takeContentFocus) {
        if (index < 0 || navButtons == null || index >= navButtons.length) {
            return;
        }
        if (!client.hasSession()) {
            return;
        }
        if (index != activeTab) {
            // T2.4.26：切换栏目前先复位上一栏目可能残留的焦点放大（网格海报与继续观看卡片）
            clearCardFocus();
            resetRecordVisuals();
        }
        activeTab = index;
        AppLog.i("Main", "切换栏目 -> " + tabName(index) + (takeContentFocus ? "" : "（焦点自动）"));
        updateNavSelection();
        if (index != TAB_RECORDS && index != TAB_RECENT) {
            if (homePage == null) {
                homePage = HomeFeed.loadLocal(this);
            }
            if (homePage == null && !loadingHome) {
                loadHome(true);
            }
        }
        if (index == TAB_RECENT && records.isEmpty() && !loadingRecords) {
            loadRecords(true);
        }
        renderActiveTab();
        TvAnim.fadeIn(index == TAB_RECORDS ? homePanel : sectionPanel, 0L, 160L);
        if (!takeContentFocus) {
            // 光标移到导航即自动切换：不抢焦点，保持在导航上继续左右移动
            if (index != TAB_RECORDS && gvContent != null) {
                gvContent.setSelection(0);
            }
            return;
        }
        // 点击/确认切换栏目后把焦点交给内容区（非触摸模式下生效），遥控器可直接继续操作
        if (index == TAB_RECORDS) {
            if (llRecords != null && llRecords.getChildCount() > 0) {
                llRecords.getChildAt(0).requestFocus();
            } else if (heroInfo != null && heroInfo.getVisibility() == View.VISIBLE && btnHeroPlay != null) {
                btnHeroPlay.requestFocus();
            } else {
                navButtons[index].requestFocus();
            }
        } else if (gvContent != null && gvContent.getVisibility() == View.VISIBLE) {
            gvContent.setSelection(0);
            gvContent.requestFocus();
        } else {
            navButtons[index].requestFocus();
        }
    }

    private GridEntry entryForRecord(HistoryRecord r) {
        GridEntry entry = new GridEntry();
        entry.title = r.title == null ? "" : r.title;
        // T2.4.28：角标显示总集数，底部显示看到第几集 + 观看百分比进度
        entry.badge = "全 " + Math.max(1, r.totalEpisodes) + " 集";
        StringBuilder meta = new StringBuilder();
        meta.append("看到第 ").append(Math.max(1, r.index)).append(" 集");
        if (r.totalTime > 0) {
            int percent = (int) Math.max(0, Math.min(100, r.playTime * 100L / Math.max(1, r.totalTime)));
            meta.append(" · ").append(percent).append("%");
        }
        entry.meta = meta.toString();
        if (r.totalTime > 0) {
            entry.progress = (int) Math.max(0, Math.min(100, r.playTime * 100L / Math.max(1, r.totalTime)));
        }
        entry.poster = r.preferredCover();
        entry.fallbackPoster = r.cover;
        entry.record = r;
        return entry;
    }

    private void renderHome() {
        if (homePanel == null || llRecords == null || heroInfo == null) {
            return;
        }
        // 刷新/删除记录会重建卡片：先记住当前聚焦卡片，重建后恢复焦点，避免遥控器焦点丢失
        Object focusedTag = null;
        View cur = getCurrentFocus();
        if (cur != null && llRecords.indexOfChild(cur) >= 0) {
            focusedTag = cur.getTag();
        }
        llRecords.removeAllViews();
        int n = Math.min(records.size(), 24);
        if (n == 0) {
            heroRecord = null;
            heroBgKey = "";
            heroInfo.setVisibility(View.GONE);
            tvHomeEmpty.setVisibility(View.VISIBLE);
            svRecords.setVisibility(View.GONE);
            tvRowSub.setText("");
            ivHeroBg.setImageDrawable(null);
            ivHeroBg.setBackgroundResource(R.drawable.tv_hero_fallback);
            updateNavFocusTargets();
            return;
        }
        heroInfo.setVisibility(View.VISIBLE);
        tvHomeEmpty.setVisibility(View.GONE);
        svRecords.setVisibility(View.VISIBLE);
        tvRowSub.setText(records.size() + " 部未看完");
        int screenW = getResources().getDisplayMetrics().widthPixels;
        int gap = dp(14);
        int cardW = Math.max(dp(90), (screenW - dp(42) * 2 - gap * 4) / 5);
        int thumbH = cardW * 9 / 16;
        for (int i = 0; i < n; i++) {
            final HistoryRecord r = records.get(i);
            final GridEntry entry = entryForRecord(r);
            final View card = LayoutInflater.from(this).inflate(R.layout.item_record_card, llRecords, false);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(cardW, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) {
                lp.leftMargin = gap;
            }
            card.setLayoutParams(lp);
            card.setTag(r.key);
            View cardFrame = card.findViewById(R.id.card_frame);
            ViewGroup.LayoutParams flp = cardFrame.getLayoutParams();
            flp.height = thumbH;
            cardFrame.setLayoutParams(flp);
            TextView tvTitle = (TextView) card.findViewById(R.id.tv_card_title);
            TextView tvSub = (TextView) card.findViewById(R.id.tv_card_sub);
            TextView tvBadge = (TextView) card.findViewById(R.id.tv_card_badge);
            tvTitle.setText(entry.title);
            tvSub.setText(entry.meta);
            if (entry.badge != null && entry.badge.length() > 0) {
                tvBadge.setText(entry.badge);
                tvBadge.setVisibility(View.VISIBLE);
            } else {
                tvBadge.setVisibility(View.GONE);
            }
            View track = card.findViewById(R.id.card_progress_track);
            if (entry.progress >= 0) {
                track.setVisibility(View.VISIBLE);
                int percent = Math.max(0, Math.min(100, entry.progress));
                View fill = card.findViewById(R.id.card_progress_fill);
                LinearLayout.LayoutParams fillLp = (LinearLayout.LayoutParams) fill.getLayoutParams();
                fillLp.weight = Math.max(1, percent);
                fill.setLayoutParams(fillLp);
                View rest = card.findViewById(R.id.card_progress_rest);
                LinearLayout.LayoutParams restLp = (LinearLayout.LayoutParams) rest.getLayoutParams();
                restLp.weight = Math.max(1, 100 - percent);
                rest.setLayoutParams(restLp);
            } else {
                track.setVisibility(View.GONE);
            }
            final View cardThumb = card.findViewById(R.id.card_thumb);
            if (Build.VERSION.SDK_INT >= 21) {
                cardThumb.setOutlineProvider(new ViewOutlineProvider() {
                    @Override
                    public void getOutline(View view, Outline outline) {
                        outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(),
                                getResources().getDisplayMetrics().density * 8f);
                    }
                });
                cardThumb.setClipToOutline(true);
            }
            ImageView iv = (ImageView) card.findViewById(R.id.iv_card_thumb);
            ImageLoader.load(MainActivity.this, client, client.getSavedUsername(),
                    entry.poster, entry.fallbackPoster, iv, cardW, thumbH);
            card.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    openRecord(r);
                }
            });
            card.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    confirmDeleteRecord(r);
                    return true;
                }
            });
            // T2.4.26：只放大封面图区域（card_frame），片名/进度文字保持原尺寸，不再整卡缩放导致字体裁切
            card.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override
                public void onFocusChange(View v, boolean hasFocus) {
                    v.setSelected(hasFocus);
                    TvAnim.applyCardImageFocus(v.findViewById(R.id.card_frame), hasFocus);
                    if (Build.VERSION.SDK_INT >= 21) {
                        v.setTranslationZ(0f);
                    }
                    if (hasFocus) {
                        bindHero(r, true);
                        scrollCardIntoView(v);
                    }
                }
            });
            llRecords.addView(card);
        }
        bindHero(records.get(0), false);
        updateNavFocusTargets();
        if (focusedTag instanceof String) {
            for (int i = 0; i < llRecords.getChildCount(); i++) {
                View child = llRecords.getChildAt(i);
                if (focusedTag.equals(child.getTag())) {
                    child.requestFocus();
                    break;
                }
            }
        }
    }

    private void scrollCardIntoView(final View card) {
        if (svRecords == null || card == null) {
            return;
        }
        svRecords.post(new Runnable() {
            @Override
            public void run() {
                int sl = svRecords.getScrollX();
                int w = svRecords.getWidth();
                int l = card.getLeft();
                int r = card.getRight();
                if (l < sl + dp(10)) {
                    svRecords.smoothScrollTo(Math.max(0, l - dp(10)), 0);
                } else if (r > sl + w - dp(10)) {
                    svRecords.smoothScrollTo(Math.max(0, r - w + dp(10)), 0);
                }
            }
        });
    }

    private void bindHero(final HistoryRecord r, boolean fromFocus) {
        if (r == null || tvHeroTitle == null) {
            return;
        }
        heroRecord = r;
        int percent = r.totalTime > 0
                ? (int) Math.max(0, Math.min(100, r.playTime * 100L / Math.max(1, r.totalTime))) : 0;
        tvHeroEyebrow.setText("GYTV 精选 · 第 " + r.index + " 集");
        tvHeroTitle.setText(r.title == null ? "" : r.title);
        StringBuilder meta = new StringBuilder();
        if (r.totalEpisodes > 1) {
            meta.append("共 ").append(r.totalEpisodes).append(" 集");
        }
        if (r.totalTime > 0) {
            if (meta.length() > 0) {
                meta.append(" · ");
            }
            meta.append("已看 ").append(percent).append("%");
        }
        if (r.sourceName != null && r.sourceName.length() > 0) {
            if (meta.length() > 0) {
                meta.append(" · ");
            }
            meta.append(r.sourceName);
        }
        tvHeroMeta.setText(meta.toString());
        tvHeroPlayLabel.setText(r.playTime > 0 ? getString(R.string.action_play_continue) : "播放");
        tvHeroPlayEp.setText("第 " + r.index + " 集");
        String key = (r.preferredCover() == null ? "" : r.preferredCover())
                + "|" + (r.cover == null ? "" : r.cover);
        if (!key.equals(heroBgKey) || heroBgKey.length() == 0) {
            heroBgKey = key;
            int screenW = getResources().getDisplayMetrics().widthPixels;
            int screenH = getResources().getDisplayMetrics().heightPixels;
            ivHeroBg.setBackgroundResource(R.drawable.tv_hero_fallback);
            ImageLoader.load(MainActivity.this, client, client.getSavedUsername(),
                    r.preferredCover(), r.cover, ivHeroBg, screenW, screenH);
        }
    }

    private void renderActiveTab() {
        if (gvContent == null || gridAdapter == null || homePanel == null) {
            return;
        }
        updateNavSelection();
        if (activeTab == TAB_RECORDS) {
            homeBackdrop.setVisibility(View.VISIBLE);
            homePanel.setVisibility(View.VISIBLE);
            sectionPanel.setVisibility(View.GONE);
            renderHome();
            return;
        }
        homeBackdrop.setVisibility(View.GONE);
        homePanel.setVisibility(View.GONE);
        sectionPanel.setVisibility(View.VISIBLE);
        gridItems.clear();
        sectionTotal = 0;
        List<HomeFeed.Item> list = null;
        if (activeTab == TAB_RECENT) {
            // 最近播放：与电影/剧集相同的 7 列 2 行海报墙，数据来自观看记录
            sectionTotal = records.size();
            for (int i = 0; i < records.size() && i < GRID_PAGE_SIZE; i++) {
                HistoryRecord r = records.get(i);
                // T2.4.28：最近播放（总播放记录）与继续观看一致：角标总集数 + 底部看到第几集 + 百分比 + 进度条
                gridItems.add(entryForRecord(r));
            }
        } else if (homePage != null) {
            if (activeTab == TAB_MOVIES) {
                list = homePage.hotMovies;
            } else if (activeTab == TAB_TV) {
                list = homePage.hotTvShows;
            } else if (activeTab == TAB_VARIETY) {
                list = homePage.hotVarietyShows;
            }
        }
        if (list != null) {
            sectionTotal = list.size();
            for (int i = 0; i < list.size() && i < GRID_PAGE_SIZE; i++) {
                HomeFeed.Item item = list.get(i);
                GridEntry entry = new GridEntry();
                entry.title = item.title == null ? "" : item.title;
                entry.rating = item.rate == null ? "" : item.rate.trim();
                entry.meta = "";
                entry.poster = item.bestPoster();
                entry.item = item;
                gridItems.add(entry);
            }
        }
        String tip;
        if (activeTab == TAB_RECENT) {
            tip = (records.isEmpty() && loadingRecords) ? "正在加载…" : "暂无播放记录";
        } else {
            tip = (homePage == null && loadingHome) ? "正在加载…" : "暂无数据";
        }
        showEmpty(gridItems.isEmpty(), tip);
        updateSectionHeader();
        AppLog.i("Main", "渲染栏目 " + tabName(activeTab) + " " + gridItems.size() + " 项");
        // T2.4.26：重绘前先复位焦点缩放并清掉所有复用卡片残留（修复切换界面后旧海报仍保持放大）
        clearCardFocus();
        gridAdapter.notifyDataSetChanged();
        gvContent.post(new Runnable() {
            @Override
            public void run() {
                gridAdapter.notifyDataSetChanged();
                // 网格仍持有焦点（数据刷新/重载）时，重绘后给当前选中项重新套用放大
                if (gvContent.isFocused()) {
                    View selected = gvContent.getSelectedView();
                    if (selected == null && gvContent.getChildCount() > 0) {
                        selected = gvContent.getChildAt(0);
                    }
                    applyCardFocus(selected);
                }
            }
        });
        updateNavFocusTargets();
    }

    private View scaledCard;

    private void applyCardFocus(View view) {
        if (view == null || view == scaledCard) {
            return;
        }
        clearCardFocus();
        scaledCard = view;
        view.setSelected(true);
        // T2.4.26：只放大海报图（poster_wrap），下方片名/评分不缩放，避免放大后字体被裁切
        TvAnim.applyCardImageFocus(view.findViewById(R.id.poster_wrap), true);
    }

    private void clearCardFocus() {
        View old = null;
        if (scaledCard != null) {
            old = scaledCard;
            scaledCard = null;
            old.setSelected(false);
            TvAnim.applyCardImageFocus(old.findViewById(R.id.poster_wrap), false);
        }
        resetGridVisuals(old);
    }

    /** 兜底：复位网格内除当前焦点卡外的所有海报缩放/层级/选中态（视图复用或旧引用丢失时不会残留放大）。 */
    private void resetGridVisuals(View exclude) {
        if (gvContent == null) {
            return;
        }
        for (int i = 0; i < gvContent.getChildCount(); i++) {
            View child = gvContent.getChildAt(i);
            if (child == exclude) {
                continue;
            }
            View poster = child.findViewById(R.id.poster_wrap);
            if (poster != null) {
                poster.animate().cancel();
                poster.setScaleX(1f);
                poster.setScaleY(1f);
            }
            // 兼容旧版整卡缩放可能留下的状态
            child.animate().cancel();
            child.setScaleX(1f);
            child.setScaleY(1f);
            if (Build.VERSION.SDK_INT >= 21) {
                child.setTranslationZ(0f);
            }
            child.setSelected(false);
        }
    }

    /** 首页「继续观看」横滑卡片焦点放大复位（切换栏目时调用）。 */
    private void resetRecordVisuals() {
        if (llRecords == null) {
            return;
        }
        for (int i = 0; i < llRecords.getChildCount(); i++) {
            View card = llRecords.getChildAt(i);
            card.animate().cancel();
            card.setScaleX(1f);
            card.setScaleY(1f);
            card.setSelected(false);
            View frame = card.findViewById(R.id.card_frame);
            if (frame != null) {
                frame.animate().cancel();
                frame.setScaleX(1f);
                frame.setScaleY(1f);
            }
        }
    }

    /** 栏目标题行：栏目名 + 数量徽标 + 右侧提示语（对齐手机端 V1.5.9） */
    /** 栏目标题行：大标题 + 数量 + 右侧提示语（Apple TV 极简风格） */
    private void updateSectionHeader() {
        TextView tvTitle = (TextView) findViewById(R.id.tv_section_title);
        TextView tvCount = (TextView) findViewById(R.id.tv_section_count);
        TextView tvTip = (TextView) findViewById(R.id.tv_section_tip);
        String title;
        String tip;
        switch (activeTab) {
            case TAB_MOVIES:
                title = getString(R.string.nav_movies);
                tip = "高分佳片 · 每日更新";
                break;
            case TAB_TV:
                title = getString(R.string.nav_tv);
                tip = "热播好剧 · 一次看爽";
                break;
            case TAB_VARIETY:
                title = getString(R.string.nav_variety);
                tip = "下饭综艺 · 实时热播";
                break;
            case TAB_RECENT:
                title = getString(R.string.nav_recent);
                tip = "看到哪 · 接着播";
                break;
            default:
                title = getString(R.string.nav_home);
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
            if (sectionTotal > 0) {
                tvCount.setText("共 " + sectionTotal + " 部");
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

    /** 按 7 列海报墙计算海报高度：2:3 竖版，两行完整显示不裁切（配合 fitCenter 完整缩小显示海报，不裁掉海报自带文字）。 */
    private int computePosterHeight() {
        int gridW = gvContent != null ? gvContent.getWidth() : 0;
        if (gridW <= 0) {
            gridW = getResources().getDisplayMetrics().widthPixels - dp(84);
        }
        int spacing = dp(9);
        int colW = (gridW - spacing * (GRID_COLS - 1)) / GRID_COLS;
        // V2.4.22：海报铺满卡片（仅 1dp 描边留白），按 2:3 原始比例计算框高，不再扣除大内边距
        int posterW = Math.max(dp(40), colW - dp(6) - dp(2));
        int h = posterW * 3 / 2;
        int gridH = gvContent != null ? gvContent.getHeight() : 0;
        if (gridH > 0) {
            int maxH = (gridH - dp(4) - dp(6) * (GRID_ROWS - 1) - dp(28) * GRID_ROWS) / GRID_ROWS;
            if (maxH > dp(50) && h > maxH) {
                h = maxH;
            }
        }
        return Math.max(dp(60), h);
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
            }
            // T2.4.26：每次绑定都先把复用卡片复位（取消动画 + 清除缩放/层级/选中），防止残留放大
            TvAnim.resetCardVisual(card, R.id.poster_wrap);
            final GridEntry entry = gridItems.get(position);
            TextView tvTitle = (TextView) card.findViewById(R.id.tv_poster_title);
            TextView tvMeta = (TextView) card.findViewById(R.id.tv_poster_meta);
            TextView tvRating = (TextView) card.findViewById(R.id.tv_poster_rating);
            TextView tvBadge = (TextView) card.findViewById(R.id.tv_poster_badge);
            View posterWrap = card.findViewById(R.id.poster_wrap);
            ImageView ivPoster = (ImageView) card.findViewById(R.id.iv_poster);
            tvTitle.setText(entry.title);
            if (entry.meta != null && entry.meta.length() > 0) {
                tvMeta.setText(entry.meta);
                tvMeta.setVisibility(View.VISIBLE);
            } else {
                tvMeta.setVisibility(View.GONE);
            }
            // T2.4.28：最近播放记录显示总集数角标与底部进度条；电影/剧集/综艺普通海报隐藏
            if (entry.badge != null && entry.badge.length() > 0) {
                tvBadge.setText(entry.badge);
                tvBadge.setVisibility(View.VISIBLE);
            } else {
                tvBadge.setVisibility(View.GONE);
            }
            View gridTrack = card.findViewById(R.id.poster_progress_track);
            View gridFill = card.findViewById(R.id.poster_progress_fill);
            View gridRest = card.findViewById(R.id.poster_progress_rest);
            if (entry.progress >= 0) {
                gridTrack.setVisibility(View.VISIBLE);
                int percent = Math.max(0, Math.min(100, entry.progress));
                LinearLayout.LayoutParams fillLp = (LinearLayout.LayoutParams) gridFill.getLayoutParams();
                fillLp.weight = Math.max(1, percent);
                gridFill.setLayoutParams(fillLp);
                LinearLayout.LayoutParams restLp = (LinearLayout.LayoutParams) gridRest.getLayoutParams();
                restLp.weight = Math.max(1, 100 - percent);
                gridRest.setLayoutParams(restLp);
            } else {
                gridTrack.setVisibility(View.GONE);
            }
            if (entry.rating != null && entry.rating.length() > 0) {
                tvRating.setText("★ " + entry.rating);
                tvRating.setVisibility(View.VISIBLE);
            } else {
                tvRating.setVisibility(View.GONE);
            }
            int gridW = gvContent.getWidth();
            int spacing = dp(9);
            int colW = gridW > 0 ? (gridW - spacing * (GRID_COLS - 1)) / GRID_COLS : dp(110);
            int posterW = Math.max(dp(40), colW - dp(6));
            // V2.4.24：卡片统一 1.72:1 竖版比例，整墙等高齐平（cover 铺满，9:16 主流剧集海报仅上下微裁，文字完整）
            int posterInnerH = Math.max(1, Math.round(posterW * 1.72f));
            lastPosterHeight = posterInnerH;
            ViewGroup.LayoutParams wrapLp = posterWrap.getLayoutParams();
            wrapLp.height = posterInnerH;
            posterWrap.setLayoutParams(wrapLp);
            final float corner = dp(8);
            ivPoster.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), corner);
                }
            });
            ivPoster.setClipToOutline(true);
            // 最近播放海报按当前账号读取本地固化目录；公共海报共用公共目录
            ImageLoader.load(MainActivity.this, client, client.getSavedUsername(),
                    entry.poster, entry.fallbackPoster, ivPoster, Math.max(1, posterW), posterInnerH);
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
                restoreContentFocus();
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
                            if (activeTab == TAB_RECORDS || activeTab == TAB_RECENT) {
                                renderActiveTab();
                            }
                            Toast.makeText(MainActivity.this, "已删除观看记录", Toast.LENGTH_SHORT).show();
                            restoreContentFocus();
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
                restoreContentFocus();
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
