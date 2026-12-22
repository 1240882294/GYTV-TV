package com.gytv.tv;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.TrafficStats;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.animation.Animation;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.view.animation.RotateAnimation;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.FileReader;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.StringTokenizer;

/**
 * TV 端播放页（T2.4.11：详情返回即探测当前源并并行搜索（流水线）、沿用线路不可用自动补搜其它片源、补全起播/失败/重试日志；
 * T2.4.10：自动播放下一集/切换选集沿用当前线路，最近播放/继续播放优先沿用上一次线路；
 * T2.3.1：画面以原视频宽高比完整显示（letterbox / pillarbox），不拉伸、不裁切；
 * T2.3.0 对齐手机端 V1.5.4，Java + 系统 MediaPlayer，零第三方依赖，兼容 API 14）：
 *  - UI 对齐 Web 端播放器：进入加载动画（Logo/圆环/进度条/「准备就绪，即将开始播放…」）、
 *    顶部标题 + 「播放中：线路」，底部玻璃拟态 dock（进度条 + 播放/暂停/上一集/下一集/音量/时间/倍速/选集/线路/设置），
 *    缓冲提示「视频加载中…」、底部上滑面板（选集按 50 集分组网格 / 换源 / 播放设置）。
 *  - 遥控器控制：
 *    · 确认键：播放 / 暂停（控制栏显示且焦点在按钮上时执行对应按钮）
 *    · 播放中左右键：直接快退 / 快进 10 秒（HUD 提示，不打断全屏）
 *    · 上 / 下键：呼出控制栏并聚焦播放按钮；控制栏内左右键切换按钮；
 *      聚焦进度条时左右键快退 / 快进 10 秒，上键回返回按钮，下键回到控制栏，再按下键收起控制栏
 *    · 播放结束后左右键 / 确认键：重新起播（并自动播放下一集）
 *    · 菜单 / 信息键：打开播放设置；返回键：收起面板 / 控制栏，再按退出
 *    · 媒体键（播放暂停 / 快进快退 / 上一曲下一曲）与数字键（输入集数跳转，1 秒后生效）
 *  - 保留观看记录 15 秒防呆：画面渲染后累计观看满 15 秒才写入；秒开秒退不写入、不丢旧记录；换源重置计时。
 */
public class PlayerActivity extends Activity implements SurfaceHolder.Callback {

    private static final long MIN_WATCH_MS = 15000L;
    private static final long COMMIT_INTERVAL_MS = 15000L;
    private static final long AUTO_HIDE_MS = 4000L;
    private static final int SEEK_STEP_SEC = 10;

    private static final int PANEL_NONE = 0;
    private static final int PANEL_EPISODES = 1;
    private static final int PANEL_ROUTES = 2;
    private static final int PANEL_SETTINGS = 3;

    private static final float[] SPEED_VALUES = new float[] { 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f };

    private ServerClient client;
    private AudioManager audioManager;

    // 视图
    private FrameLayout rootView;
    private SurfaceView surfaceView;
    private SurfaceHolder surfaceHolder;
    private boolean surfaceReady = false;
    // T2.3.1：以原视频比例显示 —— 记录视频宽高，按播放区域计算最大内接矩形并居中（黑边填充，不拉伸、不裁切）
    private int videoWidth = 0;
    private int videoHeight = 0;
    private LinearLayout loadingOverlay;
    private ProgressBar loadingBar;
    private TextView loadingText;
    private TextView loadingSub;
    private LoadingAnimView loadingSpinner;
    private View loadingContent;
    private ValueAnimator loadingBarAnimator;
    private LinearLayout bufferingBox;
    private TvGlyphView bufferingSpinner;
    private LinearLayout topBar;
    private LinearLayout bottomDock;
    private TvGlyphView btnBack;
    private TvGlyphView btnPlay;
    private TvGlyphView btnPrev;
    private TvGlyphView btnNext;
    private TvGlyphView btnVolume;
    private TvGlyphView btnSettings;
    private TvGlyphView btnPanelClose;
    private TvGlyphView hudIcon;
    private TextView tvTitle;
    private TextView tvMeta;
    private TextView tvTime;
    private TextView btnSpeed;
    private TextView btnEpisodes;
    private TextView btnSource;
    private TextView btnPanelEpisodes;
    private TextView btnPanelSource;
    private TvSeekBar seekBar;
    private LinearLayout hudBox;
    private TextView hudText;
    private TextView hudSub;
    private View hudProgressTrack;
    private View hudProgressFill;
    private boolean hudShowing = false;
    private View panelScrim;
    private LinearLayout panelSheet;
    private TextView tvPanelTitle;
    private LinearLayout panelEpisodesBox;
    private LinearLayout panelSettingsBox;
    private LinearLayout llEpisodeGroups;
    private LinearLayout llSpeeds;
    private LinearLayout panelRoutesBox;
    private GridView gvRoutes;
    private TextView btnSearchAllRoutes;
    private TextView tvRoutesHint;
    private RouteBubbleAdapter routeAdapter;
    private View routeFocusedCard;
    private GridView gvEpisodes;
    private TextView tvNetSpeed;

    // 播放参数
    private String source = "";
    private String id = "";
    /** T2.4.10：是否优先沿用上一次线路（最近播放/继续播放/自动下一集） */
    private boolean preferAnchorRoute = false;
    /** T2.4.11：沿用线路不可用且无其它候选时，是否已自动补搜其它片源（每集只触发一次） */
    private boolean autoFallbackTried = false;
    private String fallbackTitle = "";
    private String fallbackYear = "";
    private String searchTitle = "";
    private int episodeIndex = 1;
    private int initialPlayTime = 0;

    private String detailTitle = "";
    private String detailYear = "";
    private String detailCover = "";
    private int totalEpisodes = 1;

    private final List<RouteFinder.Route> routes = new ArrayList<RouteFinder.Route>();
    private RouteFinder.Route currentRoute;
    private RouteFinder.Route pendingRoute;
    private int pendingStartPos = 0;
    private boolean routeLoaded = false;
    private boolean initialStarted = false;
    private boolean restartAfterSurface = false;
    private int restartPosSec = 0;
    private final Set<String> triedSources = new HashSet<String>();

    // 播放器
    private MediaPlayer player;
    private boolean prepared = false;
    private boolean renderingStarted = false;

    // 防呆计时
    private long watchedMs = 0L;
    private long lastTickElapsed = 0L;
    private long lastCommitElapsed = 0L;
    private long playStartedElapsed = 0L;
    private int lastPosSec = 0;
    private int lastDurSec = 0;
    private long seekGraceUntil = 0L;
    // V1.5.4 防呆：只有拿到首帧（或播放位置连续前进满 1 秒）才开始累计观看时长；
    // 续播基准位置在首帧前不被 0 位置回写，重试/切备用源时从续播位置继续。
    private int resumeBasePosSec = 0;
    private boolean userSeeked = false;
    private int lastTickPosMs = -1;
    private int advancedMs = 0;

    // 线路面板：手动全源测速状态
    private boolean routesSearching = false;
    private boolean routesMeasured = false;
    private String routeSearchMessage = "";
    private int routeSearchSeq = 0;

    // 右上角实时网速（T2.4.14：MediaPlayer 拉流走系统媒体服务，UID 统计恒为 0，改为整机接收字节）
    private static final long NET_SPEED_MIN_INTERVAL_MS = 900L;
    private static final long NET_SPEED_UNKNOWN = -1L;
    private long lastRxBytes = NET_SPEED_UNKNOWN;
    private long lastSpeedElapsed = 0L;

    // UI 状态
    private boolean controlsVisible = false;
    private int panelMode = PANEL_NONE;
    private boolean loadingVisible = true;
    private boolean bufferingWanted = false;
    private boolean pausedByLifecycle = false;
    private float currentSpeed = 1.0f;
    private int muteSavedVolume = -1;

    // 面板初始焦点
    private View routeFocusTarget;
    private View speedFocusTarget;

    // 数字键选集
    private final StringBuilder digitBuffer = new StringBuilder();
    private int digitDraft = 0;

    private final Handler handler = new Handler(Looper.getMainLooper());

    /** 起播（prepareAsync）超时：超过后主动切换备用线路，避免一直停留在加载遮罩 */
    private static final long PREPARE_TIMEOUT_MS = 12000L;
    /** 备用线路起播超时（首条线路已等待 12s，后续线路缩短等待，尽快给出结果） */
    private static final long PREPARE_RETRY_TIMEOUT_MS = 7000L;
    private int prepareAttempts = 0;
    private boolean playbackFailed = false;
    /** 剧集/线路加载代次：避免切集后旧的失败重试回调误触发 */
    private int loadGeneration = 0;

    private void postFailover(long delayMs) {
        final int gen = loadGeneration;
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (isFinishing() || gen != loadGeneration) {
                    return;
                }
                tryNextRoute();
            }
        }, delayMs);
    }

    private final Runnable prepareTimeoutRunnable = new Runnable() {
        @Override
        public void run() {
            if (isFinishing() || player == null || prepared) {
                return;
            }
            AppLog.w("Player", "起播超时 第" + episodeIndex + "集 source="
                    + (currentRoute == null ? "" : currentRoute.source) + " 已试=" + triedSources.size()
                    + " 尝试备用线路");
            releasePlayer();
            showBuffering(false);
            if (tvMeta != null) {
                tvMeta.setText("线路起播超时，尝试备用线路…");
            }
            if (loadingSub != null && loadingVisible) {
                loadingSub.setText("起播超时，正在切换备用线路…");
            }
            postFailover(AppSettings.failoverDelayMs(PlayerActivity.this));
        }
    };

    private final Runnable autoHideRunnable = new Runnable() {
        @Override
        public void run() {
            if (controlsVisible && panelMode == PANEL_NONE) {
                boolean playing = false;
                try {
                    playing = player != null && prepared && player.isPlaying();
                } catch (Exception ignored) {
                }
                if (playing) {
                    hideControls(true);
                }
            }
        }
    };

    private final Runnable digitCommitRunnable = new Runnable() {
        @Override
        public void run() {
            if (digitBuffer.length() == 0) {
                return;
            }
            int ep = digitDraft;
            digitBuffer.setLength(0);
            digitDraft = 0;
            if (ep >= 1 && ep <= totalEpisodes) {
                selectEpisode(ep);
            } else {
                showHud(TvGlyphView.ICON_LIST, "没有第 " + ep + " 集", "当前共 " + totalEpisodes + " 集");
            }
        }
    };

    private final Runnable hudHideRunnable = new Runnable() {
        @Override
        public void run() {
            if (hudBox == null || hudBox.getVisibility() != View.VISIBLE) {
                hudShowing = false;
                return;
            }
            hudShowing = false;
            hudBox.animate().setListener(null).alpha(0f).setDuration(180).setListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    hudBox.setVisibility(View.GONE);
                    hudBox.setAlpha(1f);
                }
            }).start();
        }
    };

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            handler.postDelayed(this, 500L);
            try {
                updateNetSpeed();
                if (player == null || !prepared) {
                    return;
                }
                boolean playing = false;
                try {
                    playing = player.isPlaying();
                } catch (Exception ignored) {
                }
                long now = SystemClock.elapsedRealtime();
                int posMs = -1;
                try {
                    posMs = player.getCurrentPosition();
                } catch (Exception ignored) {
                }
                // V1.5.4：用「播放位置是否连续前进」判断真实播放，替代墙钟 1.5s 伪渲染判断
                int deltaMs = 0;
                if (posMs >= 0 && lastTickPosMs >= 0 && posMs > lastTickPosMs) {
                    deltaMs = posMs - lastTickPosMs;
                    if (deltaMs > 4000) {
                        // 一次性跳变（如续播 seek 完成）不算连续播放
                        deltaMs = 0;
                    }
                }
                lastTickPosMs = posMs;
                if (playing) {
                    // 防呆（V1.5.4）：只有拿到首帧（MEDIA_INFO_VIDEO_RENDERING_START）才开始累计观看时长；
                    // 个别设备不回调首帧时，以「播放位置连续前进满 1 秒」作为兜底，绝不在未出画面时计时。
                    if (!renderingStarted && deltaMs > 0) {
                        advancedMs += deltaMs;
                        if (advancedMs >= 1000) {
                            markRenderingStarted();
                        }
                    }
                    if (renderingStarted) {
                        if (deltaMs > 0) {
                            if (lastTickElapsed > 0) {
                                watchedMs += Math.min(now - lastTickElapsed, 2500L);
                            }
                            lastTickElapsed = now;
                            if (watchedMs >= MIN_WATCH_MS
                                    && (lastCommitElapsed == 0 || now - lastCommitElapsed >= COMMIT_INTERVAL_MS)) {
                                lastCommitElapsed = now;
                                saveProgress(false);
                            }
                        } else {
                            // 卡顿/缓冲中播放位置没有前进，不累计观看时长
                            lastTickElapsed = 0;
                        }
                    }
                } else {
                    lastTickElapsed = 0;
                }
                updateProgressUi();
            } catch (Exception ignored) {
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        client = new ServerClient(this);
        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);

        source = safe(getIntent().getStringExtra("source"));
        id = safe(getIntent().getStringExtra("id"));
        fallbackTitle = safe(getIntent().getStringExtra("title"));
        fallbackYear = safe(getIntent().getStringExtra("year"));
        searchTitle = safe(getIntent().getStringExtra("search_title"));
        if (searchTitle.length() == 0) {
            searchTitle = fallbackTitle;
        }
        episodeIndex = Math.max(1, getIntent().getIntExtra("episode_index", 1));
        initialPlayTime = Math.max(0, getIntent().getIntExtra("play_time", 0));
        preferAnchorRoute = getIntent().getBooleanExtra("prefer_route", false);
        String memTitle = fallbackTitle.length() > 0 ? fallbackTitle : searchTitle;
        RouteMemory.Entry remembered = RouteMemory.load(this, client.getSavedUsername(),
                memTitle, fallbackYear);
        if (remembered == null && searchTitle.length() > 0 && !searchTitle.equals(memTitle)) {
            remembered = RouteMemory.load(this, client.getSavedUsername(), searchTitle, fallbackYear);
        }
        if (remembered != null) {
            source = remembered.source;
            id = remembered.id;
            preferAnchorRoute = true;
        }
        AppLog.i("Player", "打开播放 title=" + fallbackTitle + " source=" + source + " id=" + id
                + " 集=" + episodeIndex + " 续播=" + initialPlayTime + "s"
                + " 沿用上次线路=" + preferAnchorRoute
                + (remembered != null ? "(" + remembered.sourceName + ")" : ""));

                setContentView(R.layout.activity_player);
        LiquidBackdropDrawable.apply(findViewById(R.id.loading_overlay));
        View glassDock = findViewById(R.id.bottom_dock);
        if (glassDock instanceof ViewGroup && ((ViewGroup) glassDock).getChildCount() > 0) {
            LiquidGlass.apply(((ViewGroup) glassDock).getChildAt(0), 24f, LiquidGlassDrawable.STYLE_GLASS, 8f, true);
        }
        LiquidGlass.apply(findViewById(R.id.panel_sheet), 26f, LiquidGlassDrawable.STYLE_GLASS, 10f, true);
        LiquidGlass.apply(findViewById(R.id.top_bar), 24f, LiquidGlassDrawable.STYLE_GLASS, 4f, true);
        bindViews();
        setupUi();
        updateTitleText();
        updateEpisodeButtons();

        handler.post(ticker);
        loadRoutesForEpisode(episodeIndex, initialPlayTime, true);
    }

    private static String safe(String v) {
        return v == null ? "" : v;
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void bindViews() {
        rootView = (FrameLayout) findViewById(R.id.root_player);
        surfaceView = (SurfaceView) findViewById(R.id.surface);
        surfaceHolder = surfaceView.getHolder();
        surfaceHolder.addCallback(this);
        // T2.3.1：播放区域尺寸变化（首帧布局 / 横竖屏切换）时重新按原视频比例适配
        rootView.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int left, int top, int right, int bottom,
                                       int oldLeft, int oldTop, int oldRight, int oldBottom) {
                applyVideoFitLayout();
            }
        });
        loadingOverlay = (LinearLayout) findViewById(R.id.loading_overlay);
        loadingBar = (ProgressBar) findViewById(R.id.loading_bar);
        loadingText = (TextView) findViewById(R.id.loading_text);
        loadingSub = (TextView) findViewById(R.id.loading_sub);
        loadingSpinner = (LoadingAnimView) findViewById(R.id.loading_spinner);
        loadingContent = findViewById(R.id.loading_content);
        bufferingBox = (LinearLayout) findViewById(R.id.buffering_box);
        bufferingSpinner = (TvGlyphView) findViewById(R.id.buffering_spinner);
        topBar = (LinearLayout) findViewById(R.id.top_bar);
        bottomDock = (LinearLayout) findViewById(R.id.bottom_dock);
        tvTitle = (TextView) findViewById(R.id.tv_title);
        tvMeta = (TextView) findViewById(R.id.tv_meta);
        tvTime = (TextView) findViewById(R.id.tv_time);
        btnBack = (TvGlyphView) findViewById(R.id.btn_back);
        btnPlay = (TvGlyphView) findViewById(R.id.btn_play);
        btnPrev = (TvGlyphView) findViewById(R.id.btn_prev);
        btnNext = (TvGlyphView) findViewById(R.id.btn_next);
        btnVolume = (TvGlyphView) findViewById(R.id.btn_volume);
        btnSettings = (TvGlyphView) findViewById(R.id.btn_settings);
        btnSpeed = (TextView) findViewById(R.id.btn_speed);
        btnEpisodes = (TextView) findViewById(R.id.btn_episodes);
        btnSource = (TextView) findViewById(R.id.btn_source);
        seekBar = (TvSeekBar) findViewById(R.id.seek_bar);
        hudBox = (LinearLayout) findViewById(R.id.hud_box);
        hudIcon = (TvGlyphView) findViewById(R.id.hud_icon);
        hudText = (TextView) findViewById(R.id.hud_text);
        hudSub = (TextView) findViewById(R.id.hud_sub);
        hudProgressTrack = findViewById(R.id.hud_progress_track);
        hudProgressFill = findViewById(R.id.hud_progress_fill);
        panelScrim = findViewById(R.id.panel_scrim);
        panelSheet = (LinearLayout) findViewById(R.id.panel_sheet);
        tvPanelTitle = (TextView) findViewById(R.id.tv_panel_title);
        btnPanelClose = (TvGlyphView) findViewById(R.id.btn_panel_close);
        panelEpisodesBox = (LinearLayout) findViewById(R.id.panel_episodes_box);
        panelRoutesBox = (LinearLayout) findViewById(R.id.panel_routes_box);
        panelSettingsBox = (LinearLayout) findViewById(R.id.panel_settings_box);
        llEpisodeGroups = (LinearLayout) findViewById(R.id.ll_episode_groups);
        gvEpisodes = (GridView) findViewById(R.id.gv_episodes);
        gvRoutes = (GridView) findViewById(R.id.gv_routes);
        btnSearchAllRoutes = (TextView) findViewById(R.id.btn_search_all_routes);
        tvRoutesHint = (TextView) findViewById(R.id.tv_routes_hint);
        tvNetSpeed = (TextView) findViewById(R.id.tv_net_speed);
        llSpeeds = (LinearLayout) findViewById(R.id.ll_speeds);
        btnPanelEpisodes = (TextView) findViewById(R.id.btn_panel_episodes);
        btnPanelSource = (TextView) findViewById(R.id.btn_panel_source);
    }

    // ==================== 初始化 ====================

    private void setupUi() {
        btnBack.setIcon(TvGlyphView.ICON_BACK);
        btnPlay.setIcon(TvGlyphView.ICON_PAUSE);
        btnPrev.setIcon(TvGlyphView.ICON_PREV);
        btnNext.setIcon(TvGlyphView.ICON_NEXT);
        btnVolume.setIcon(TvGlyphView.ICON_VOLUME);
        btnSettings.setIcon(TvGlyphView.ICON_GEAR);
        btnPanelClose.setIcon(TvGlyphView.ICON_CLOSE);
        bufferingSpinner.setIcon(TvGlyphView.ICON_LOADING);
        bufferingSpinner.setIconColor(0xFF06B6D4);
        hudIcon.setIcon(TvGlyphView.ICON_PLAY);
        startRotate(bufferingSpinner);

        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        btnPlay.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                togglePause();
                scheduleAutoHide();
            }
        });
        btnPrev.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onPrevEpisode();
            }
        });
        btnNext.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onNextEpisode();
            }
        });
        btnVolume.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleMute();
            }
        });
        btnSpeed.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showPanel(PANEL_SETTINGS);
            }
        });
        btnEpisodes.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showPanel(PANEL_EPISODES);
            }
        });
        btnSource.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showPanel(PANEL_ROUTES);
            }
        });
        btnSettings.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showPanel(PANEL_SETTINGS);
            }
        });
        btnPanelClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hidePanel();
            }
        });
        btnPanelEpisodes.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showPanel(PANEL_EPISODES);
            }
        });
        btnPanelSource.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showPanel(PANEL_ROUTES);
            }
        });
        // 遥控器在 GridView 上按确认键时由 GridView 触发条目点击（子项点击仅用于触屏）
        gvEpisodes.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                selectEpisode(position + 1);
            }
        });
        // 线路气泡网格：触屏点击切换；遥控器确认键在 dispatchKeyEvent / onKeyDown 中拦截
        gvRoutes.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < routes.size()) {
                    switchToRoute(routes.get(position));
                }
            }
        });
        gvRoutes.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                applyRouteCardFocus(view);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
                clearRouteCardFocus();
            }
        });
        gvRoutes.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                if (hasFocus) {
                    applyRouteCardFocus(gvRoutes.getSelectedView());
                } else {
                    clearRouteCardFocus();
                }
            }
        });
        // 手动「搜索所有源并测速」：只有点击按钮才触发，不影响起播快速路径
        btnSearchAllRoutes.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startSearchAllRoutes();
            }
        });
        TvAnim.focusScale(btnSearchAllRoutes);

        // 控制栏左右焦点链：播放 → 上一集 → 下一集 → 音量 → 倍速 → 选集 → 线路 → 设置（两端夹紧）
        btnPlay.setNextFocusLeftId(R.id.btn_play);
        btnPlay.setNextFocusRightId(R.id.btn_prev);
        btnPrev.setNextFocusLeftId(R.id.btn_play);
        btnPrev.setNextFocusRightId(R.id.btn_next);
        btnNext.setNextFocusLeftId(R.id.btn_prev);
        btnNext.setNextFocusRightId(R.id.btn_volume);
        btnVolume.setNextFocusLeftId(R.id.btn_next);
        btnVolume.setNextFocusRightId(R.id.btn_speed);
        btnSpeed.setNextFocusLeftId(R.id.btn_volume);
        btnSpeed.setNextFocusRightId(R.id.btn_episodes);
        btnEpisodes.setNextFocusLeftId(R.id.btn_speed);
        btnEpisodes.setNextFocusRightId(R.id.btn_source);
        btnSource.setNextFocusLeftId(R.id.btn_episodes);
        btnSource.setNextFocusRightId(R.id.btn_settings);
        btnSettings.setNextFocusLeftId(R.id.btn_source);
        btnSettings.setNextFocusRightId(R.id.btn_settings);

        TvAnim.focusScale(btnBack);
        TvAnim.focusScale(btnPlay);
        TvAnim.focusScale(btnPrev);
        TvAnim.focusScale(btnNext);
        TvAnim.focusScale(btnVolume);
        TvAnim.focusScale(btnSettings);
        TvAnim.focusScale(btnSpeed);
        TvAnim.focusScale(btnEpisodes);
        TvAnim.focusScale(btnSource);
        TvAnim.focusScale(btnPanelClose);
        TvAnim.focusScale(btnPanelEpisodes);
        TvAnim.focusScale(btnPanelSource);

        buildSpeedChips();
        refreshSpeedChips();
        updatePlayButtonIcon();
        updateVolumeButton();
    }

    private void startRotate(View v) {
        if (v == null) {
            return;
        }
        RotateAnimation anim = new RotateAnimation(0f, 360f, Animation.RELATIVE_TO_SELF, 0.5f,
                Animation.RELATIVE_TO_SELF, 0.5f);
        anim.setDuration(900);
        anim.setRepeatCount(Animation.INFINITE);
        anim.setInterpolator(new LinearInterpolator());
        v.startAnimation(anim);
    }

    /** 让指定控件拿到遥控器焦点（兼容触屏模式下的模拟器/触屏电视）。 */
    private void focusView(View target) {
        if (target == null) {
            return;
        }
        target.setFocusableInTouchMode(true);
        target.requestFocus();
    }

    // ==================== 遥控器按键 ====================

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN && controlsVisible && panelMode == PANEL_NONE) {
            scheduleAutoHide();
        }
        // 错误终态（所有线路不可用 / 起播超时）：控制栏焦点按钮会吞掉确认键，需在分发到子控件前拦截，
        // 按确认键/空格直接重新加载当前剧集线路（遥控器确认键 / 回车 / 小键盘回车 / 空格）。
        if (playbackFailed && panelMode == PANEL_NONE && (player == null || !prepared)
                && event.getAction() == KeyEvent.ACTION_DOWN
                && (isConfirmKey(event.getKeyCode()) || event.getKeyCode() == KeyEvent.KEYCODE_SPACE)) {
            retryPlayback();
            return true;
        }
        // 线路面板打开且焦点在线路气泡网格：确认键直接切换当前选中线路
        if (panelMode == PANEL_ROUTES && isConfirmKey(event.getKeyCode()) && gvRoutes != null
                && gvRoutes.isFocused()) {
            if (event.getAction() == KeyEvent.ACTION_DOWN) {
                int pos = gvRoutes.getSelectedItemPosition();
                if (pos < 0) {
                    pos = 0;
                }
                if (pos < routes.size()) {
                    switchToRoute(routes.get(pos));
                }
            }
            return true;
        }
        // 选集面板打开且焦点在 GridView：确认键会被 GridView 自身消费而不触发条目点击，
        // 在分发前直接拦截并播放当前选中格（遥控器确认键 / 回车 / 小键盘回车）。
        if (panelMode == PANEL_EPISODES && isConfirmKey(event.getKeyCode()) && gvEpisodes != null
                && gvEpisodes.isFocused()) {
            if (event.getAction() == KeyEvent.ACTION_DOWN) {
                int pos = gvEpisodes.getSelectedItemPosition();
                if (pos < 0) {
                    pos = episodeIndex - 1;
                }
                selectEpisode(pos + 1);
            }
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        // 线路全部失败 / 起播超时后（加载遮罩已收起）：按确认键重新加载当前剧集线路。
        // 必须在下方按键 switch 之前拦截，否则确认键会被控制栏焦点（播放/设置等）或默认分支吞掉。
        if (playbackFailed && panelMode == PANEL_NONE && (player == null || !prepared)
                && (isConfirmKey(keyCode) || keyCode == KeyEvent.KEYCODE_SPACE)) {
            retryPlayback();
            return true;
        }
        // 媒体键 / 菜单键：任何状态下都可用
        switch (keyCode) {
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                if (player != null && prepared) {
                    togglePause();
                    return true;
                }
                break;
            case KeyEvent.KEYCODE_MEDIA_PLAY:
                if (player != null && prepared) {
                    resumePlayback();
                    return true;
                }
                break;
            case KeyEvent.KEYCODE_MEDIA_PAUSE:
                if (player != null && prepared) {
                    pausePlayback();
                    return true;
                }
                break;
            case KeyEvent.KEYCODE_MEDIA_NEXT:
                onNextEpisode();
                return true;
            case KeyEvent.KEYCODE_MEDIA_PREVIOUS:
                onPrevEpisode();
                return true;
            case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD:
                seekBy(SEEK_STEP_SEC);
                return true;
            case KeyEvent.KEYCODE_MEDIA_REWIND:
                seekBy(-SEEK_STEP_SEC);
                return true;
            case KeyEvent.KEYCODE_MENU:
            case KeyEvent.KEYCODE_INFO:
            case KeyEvent.KEYCODE_SETTINGS:
                if (loadingVisible && (player == null || !prepared)) {
                    return true;
                }
                if (panelMode == PANEL_SETTINGS) {
                    hidePanel();
                } else {
                    showPanel(PANEL_SETTINGS);
                }
                return true;
            default:
                break;
        }

        if (keyCode == KeyEvent.KEYCODE_BACK) {
            // 返回键统一交给 onBackPressed（Activity 在按键抬起时触发一次），避免按下/抬起重复执行
            return super.onKeyDown(keyCode, event);
        }

        // 面板打开时：方向键 / 确认键交给系统焦点导航（选集网格、线路行、倍速按钮）
        if (panelMode != PANEL_NONE) {
            // 选集网格：遥控器确认键直接播放 GridView 当前选中集数（兼容触屏模式下 GridView 不触发条目点击的情况）
            if (panelMode == PANEL_EPISODES && isConfirmKey(keyCode)) {
                View gf = getCurrentFocus();
                if (gf == gvEpisodes || (gf != null && gf.getParent() == gvEpisodes)) {
                    int pos = gvEpisodes.getSelectedItemPosition();
                    if (pos < 0) {
                        pos = episodeIndex - 1;
                    }
                    selectEpisode(pos + 1);
                    return true;
                }
            }
            if (panelMode == PANEL_ROUTES) {
                View gf = getCurrentFocus();
                boolean onRoutes = gf == gvRoutes || (gf != null && gf.getParent() == gvRoutes);
                if (isConfirmKey(keyCode) && onRoutes) {
                    int pos = gvRoutes.getSelectedItemPosition();
                    if (pos < 0) {
                        pos = 0;
                    }
                    if (pos < routes.size()) {
                        switchToRoute(routes.get(pos));
                    }
                    return true;
                }
                if (keyCode == KeyEvent.KEYCODE_DPAD_UP && onRoutes
                        && gvRoutes.getSelectedItemPosition() >= 0 && gvRoutes.getSelectedItemPosition() < 4) {
                    focusView(btnSearchAllRoutes);
                    return true;
                }
                if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN && btnSearchAllRoutes != null
                        && gf == btnSearchAllRoutes) {
                    focusView(gvRoutes);
                    return true;
                }
            }
            return super.onKeyDown(keyCode, event);
        }

        // 加载遮罩显示中（尚未起播）：除返回键外不响应
        if (loadingVisible && (player == null || !prepared)) {
            return true;
        }

        View focused = getCurrentFocus();
        boolean seekFocused = focused != null && focused.getId() == R.id.seek_bar;
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_LEFT:
                if (!controlsVisible || seekFocused) {
                    seekBy(-SEEK_STEP_SEC);
                    return true;
                }
                return super.onKeyDown(keyCode, event);
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                if (!controlsVisible || seekFocused) {
                    seekBy(SEEK_STEP_SEC);
                    return true;
                }
                return super.onKeyDown(keyCode, event);
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_SPACE:
                if (!controlsVisible || focused == null || seekFocused) {
                    if (player != null && prepared) {
                        togglePause();
                        if (!controlsVisible) {
                            showControls(true, true);
                        }
                    }
                    return true;
                }
                return super.onKeyDown(keyCode, event);
            case KeyEvent.KEYCODE_DPAD_UP:
                if (!controlsVisible) {
                    showControls(true, true);
                    return true;
                }
                if (focused != null && focused.getId() == R.id.btn_back) {
                    hideControls(true);
                    return true;
                }
                return super.onKeyDown(keyCode, event);
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (!controlsVisible) {
                    showControls(true, true);
                    return true;
                }
                if (isDockRowFocused(focused)) {
                    hideControls(true);
                    return true;
                }
                return super.onKeyDown(keyCode, event);
            default:
                break;
        }

        // 数字键：输入集数后 1 秒自动跳转（遥控器选集）
        int digit = digitForKeyCode(keyCode);
        if (digit >= 0 && totalEpisodes > 1) {
            handleDigit(digit);
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    private static boolean isConfirmKey(int keyCode) {
        return keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER
                || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER;
    }

    private boolean isDockRowFocused(View v) {
        if (v == null) {
            return false;
        }
        int id = v.getId();
        return id == R.id.btn_play || id == R.id.btn_prev || id == R.id.btn_next || id == R.id.btn_volume
                || id == R.id.btn_speed || id == R.id.btn_episodes || id == R.id.btn_source
                || id == R.id.btn_settings;
    }

    private static int digitForKeyCode(int keyCode) {
        if (keyCode >= KeyEvent.KEYCODE_0 && keyCode <= KeyEvent.KEYCODE_9) {
            return keyCode - KeyEvent.KEYCODE_0;
        }
        if (keyCode >= KeyEvent.KEYCODE_NUMPAD_0 && keyCode <= KeyEvent.KEYCODE_NUMPAD_9) {
            return keyCode - KeyEvent.KEYCODE_NUMPAD_0;
        }
        return -1;
    }

    private void handleDigit(int digit) {
        if (digitBuffer.length() >= 4) {
            digitBuffer.setLength(0);
            digitDraft = 0;
        }
        digitBuffer.append(digit);
        digitDraft = digitDraft * 10 + digit;
        handler.removeCallbacks(digitCommitRunnable);
        if (digitDraft > totalEpisodes) {
            handler.post(digitCommitRunnable);
            return;
        }
        showHud(TvGlyphView.ICON_LIST, "第 " + digitDraft + " 集",
                "共 " + totalEpisodes + " 集 · 1 秒后自动跳转", 1000L);
        handler.postDelayed(digitCommitRunnable, 1000L);
    }

    // ==================== 线路加载 ====================

    private void updateTitleText() {
        if (tvTitle == null) {
            return;
        }
        String t = detailTitle.length() > 0 ? detailTitle : fallbackTitle;
        if (t.length() == 0) {
            t = "正在播放";
        }
        boolean multi = totalEpisodes > 1 || episodeIndex > 1;
        tvTitle.setText(multi ? t + "  第" + episodeIndex + "集" : t);
    }

    private void updateEpisodeButtons() {
        if (btnPrev != null) {
            btnPrev.setAlpha(episodeIndex > 1 ? 1f : 0.35f);
        }
        if (btnNext != null) {
            btnNext.setAlpha(episodeIndex < totalEpisodes ? 1f : 0.35f);
        }
        if (btnEpisodes != null) {
            btnEpisodes.setText("选集" + (totalEpisodes > 1 ? "·" + episodeIndex : ""));
        }
    }

    private void loadRoutesForEpisode(final int epIndex, final int startPosSec, boolean showSplash) {
        episodeIndex = Math.max(1, epIndex);
        resumeBasePosSec = Math.max(0, startPosSec); // V1.5.4：记住本集续播基准，重试/切线路沿用它
        userSeeked = false;
        routeSearchSeq++;
        routesSearching = false;
        routesMeasured = false;
        routeSearchMessage = "";
        initialStarted = false;
        routeLoaded = false;
        playbackFailed = false;
        autoFallbackTried = false;
        prepareAttempts = 0;
        loadGeneration++;
        pendingRoute = null;
        handler.removeCallbacks(prepareTimeoutRunnable);
        routes.clear();
        triedSources.clear();
        currentRoute = null;
        releasePlayer();
        resetGate();
        lastPosSec = resumeBasePosSec; // V1.5.4：保留续播位置，不再被 resetGate 清零
        lastDurSec = 0;
        if (showSplash) {
            showLoading("正在准备第 " + episodeIndex + " 集…", "正在优选播放线路…");
        }
        updateTitleText();
        updateEpisodeButtons();
        if (tvMeta != null) {
            tvMeta.setText("正在优选播放线路…");
        }
        final int timeout = AppSettings.probeTimeoutMs(this);
        RouteFinder.find(client, source, id, fallbackTitle, fallbackYear, episodeIndex, searchTitle,
                timeout, preferAnchorRoute, new RouteFinder.Callback() {
                    @Override
                    public void onProgress(final String message) {
                        if (loadingSub != null && loadingVisible) {
                            loadingSub.setText(message);
                        }
                        if (tvMeta != null) {
                            tvMeta.setText(message);
                        }
                    }

                    @Override
                    public void onDone(RouteFinder.Result result) {
                        if (isFinishing()) {
                            return;
                        }
                        if (result.error != null && result.error.length() > 0) {
                            AppLog.w("Player", "加载线路失败 第" + episodeIndex + "集：" + result.error);
                            showPlaybackError("加载失败", result.error);
                            return;
                        }
                        detailTitle = result.title;
                        detailYear = result.year;
                        detailCover = result.cover;
                        if (detailCover != null && detailCover.length() > 0) {
                            // 播放页海报同步落盘缓存（LRU 上限由「设置」控制），便于首页最近观看海报直接命中
                            ImageLoader.prefetch(getApplicationContext(), client, detailCover);
                        }
                        totalEpisodes = Math.max(1, result.totalEpisodes);
                        routes.clear();
                        routes.addAll(result.routes);
                        routeLoaded = true;
                        if (episodeIndex > totalEpisodes) {
                            episodeIndex = totalEpisodes;
                        }
                        updateTitleText();
                        updateEpisodeButtons();
                        if (panelMode == PANEL_EPISODES) {
                            rebuildEpisodePanels();
                        }
                        if (panelMode == PANEL_ROUTES) {
                            rebuildRoutesPanel();
                        }
                        if (result.best == null) {
                            AppLog.w("Player", "没有可用播放线路 第" + episodeIndex + "集");
                            showPlaybackError("没有找到可用播放线路", "请返回重试或切换其它片源");
                            return;
                        }
                        AppLog.i("Player", "线路选择 第" + episodeIndex + "集 best=" + result.best.source
                                + " 共" + result.routes.size() + "条 沿用=" + preferAnchorRoute
                                + " title=" + result.title);
                        setLoadingProgress(72);
                        if (loadingSub != null) {
                            loadingSub.setText("线路已就绪，正在起播…");
                        }
                        pendingRoute = result.best;
                        pendingStartPos = startPosSec;
                        tvMeta.setText("已优选线路：" + activeLabel(result.best));
                        maybeStartInitial();
                    }
                });
    }

    private void maybeStartInitial() {
        if (initialStarted || !surfaceReady || pendingRoute == null) {
            return;
        }
        initialStarted = true;
        RouteFinder.Route route = pendingRoute;
        int pos = pendingStartPos;
        pendingRoute = null;
        startPlayback(route, pos, true);
    }

    private void resetGate() {
        watchedMs = 0L;
        lastTickElapsed = 0L;
        lastCommitElapsed = 0L;
        playStartedElapsed = 0L;
        renderingStarted = false;
        prepared = false;
        lastTickPosMs = -1;
        advancedMs = 0;
        seekGraceUntil = 0L;
        // V1.5.4：不清空 lastPosSec / lastDurSec —— 续播位置由 startPlayback / loadRoutesForEpisode 显式设置，
        // 避免超时切备用源或点击重试时续播位置被重置为 0（从零开始播放）。
    }

    private void releasePlayer() {
        handler.removeCallbacks(prepareTimeoutRunnable);
        if (player != null) {
            try {
                player.reset();
            } catch (Exception ignored) {
            }
            try {
                player.release();
            } catch (Exception ignored) {
            }
            player = null;
        }
        prepared = false;
        renderingStarted = false;
        lastTickElapsed = 0L;
        playStartedElapsed = 0L;
    }

    /** 正在使用的线路文案：探测超时但已成功起播时，不追加「不可用」字样以免误导。 */
    private String activeLabel(RouteFinder.Route route) {
        if (route == null) {
            return "";
        }
        return route.label().replace(" · 不可用", "");
    }

    private void startPlayback(final RouteFinder.Route route, final int startPosSec, boolean initial) {
        if (route == null) {
            return;
        }
        String url = route.playbackUrl;
        if (url == null || url.length() == 0) {
            url = route.episodeUrl;
        }
        if (url == null || url.length() == 0) {
            tvMeta.setText("该线路没有可用播放地址");
            return;
        }
        if (route.source != null && route.source.length() > 0
                && route.id != null && route.id.length() > 0) {
            source = route.source;
            id = route.id;
        }
        preferAnchorRoute = true;
        AppLog.i("Player", "起播线路 第" + episodeIndex + "集 source=" + route.source + " id=" + route.id
                + " name=" + route.sourceName + " 续播=" + startPosSec + "s");
        // 切换源：重置防呆计时（旧记录保留在服务端，直到新源拿到首帧并看满 15 秒才覆盖）
        releasePlayer();
        resetGate();
        lastPosSec = Math.max(0, startPosSec); // V1.5.4：切换/回退时保留续播位置，不再被清零
        currentRoute = route;
        prepareAttempts++;
        restartAfterSurface = false;
        triedSources.add(route.source == null ? "" : route.source);
        currentSpeed = currentSpeed <= 0f ? 1.0f : currentSpeed;
        tvMeta.setText("正在加载：" + activeLabel(route));
        showBuffering(true);
        if (!surfaceReady || surfaceHolder == null) {
            restartAfterSurface = true;
            restartPosSec = startPosSec;
            pendingRoute = route;
            initialStarted = false;
            return;
        }
        try {
            final MediaPlayer mp = new MediaPlayer();
            player = mp;
            mp.setAudioStreamType(AudioManager.STREAM_MUSIC);
            mp.setDisplay(surfaceHolder);
            // T2.3.1：拿到视频真实宽高后按原比例裁剪显示区域（默认全屏 Surface 会把画面拉伸铺满，导致视觉上被放大）
            mp.setOnVideoSizeChangedListener(new MediaPlayer.OnVideoSizeChangedListener() {
                @Override
                public void onVideoSizeChanged(MediaPlayer m, int width, int height) {
                    if (m != player) {
                        return;
                    }
                    applyVideoAspect(m, width, height);
                }
            });
            mp.setDataSource(url);
            mp.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override
                public void onPrepared(MediaPlayer m) {
                    if (m != player) {
                        return;
                    }
                    handler.removeCallbacks(prepareTimeoutRunnable);
                    prepared = true;
                    // T2.3.1：onVideoSizeChanged 为主路径，onPrepared 再按 getVideoWidth/Height 兜底一次
                    applyVideoAspect(m, m.getVideoWidth(), m.getVideoHeight());
                    int dur = 0;
                    try {
                        dur = m.getDuration();
                    } catch (Exception ignored) {
                    }
                    try {
                        if (startPosSec > 0 && dur > 0 && startPosSec * 1000 < dur - 3000) {
                            m.seekTo(startPosSec * 1000);
                            // V1.5.4：等续播 seek 生效后再读位置，避免 updateProgressUi 把 lastPosSec 回写成 0
                            seekGraceUntil = SystemClock.elapsedRealtime() + 3000L;
                        }
                    } catch (Exception ignored) {
                    }
                    lastPosSec = Math.max(0, startPosSec);
                    try {
                        m.start();
                    } catch (Exception e) {
                        AppLog.w("Player", "起播失败(onPrepared start) 第" + episodeIndex + "集 source="
                                + route.source + " : " + ServerClient.describeError(e, "未知错误"));
                        tvMeta.setText("起播失败：" + ServerClient.describeError(e, "未知错误"));
                        showBuffering(false);
                        releasePlayer();
                        postFailover(AppSettings.failoverDelayMs(PlayerActivity.this));
                        return;
                    }
                    if (supportsSpeedControl() && Math.abs(currentSpeed - 1.0f) > 0.01f) {
                        try {
                            applyPlayerSpeed(m, currentSpeed);
                        } catch (Exception ignored) {
                        }
                    }
                    playStartedElapsed = SystemClock.elapsedRealtime();
                    renderingStarted = false;
                    watchedMs = 0L;
                    lastTickElapsed = 0L;
                    lastCommitElapsed = 0L;
                    if (dur > 0) {
                        lastDurSec = dur / 1000;
                        seekBar.setMaxValue(dur);
                        seekBar.setProgressValue(startPosSec > 0 ? startPosSec * 1000 : 0);
                        if (tvTime != null) {
                            tvTime.setText(formatTime(startPosSec) + " / " + formatTime(lastDurSec));
                        }
                    }
                    tvMeta.setText("缓冲画面中：" + activeLabel(route));
                    updatePlayButtonIcon();
                    updateVolumeButton();
                    hideLoading();
                    showBuffering(false);
                    showControls(true, true);
                }
            });
            mp.setOnInfoListener(new MediaPlayer.OnInfoListener() {
                @Override
                public boolean onInfo(MediaPlayer m, int what, int extra) {
                    if (m != player) {
                        return false;
                    }
                    if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                        markRenderingStarted();
                    } else if (what == MediaPlayer.MEDIA_INFO_BUFFERING_START) {
                        if (prepared) {
                            showBuffering(true);
                        }
                    } else if (what == MediaPlayer.MEDIA_INFO_BUFFERING_END) {
                        showBuffering(false);
                    }
                    return false;
                }
            });
            mp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override
                public void onCompletion(MediaPlayer m) {
                    if (m != player) {
                        return;
                    }
                    renderingStarted = false;
                    if (watchedMs >= MIN_WATCH_MS) {
                        saveProgress(true);
                    }
                    showBuffering(false);
                    if (episodeIndex < totalEpisodes) {
                        showHud(TvGlyphView.ICON_NEXT, "播放结束 · 自动播放下一集",
                                "第 " + (episodeIndex + 1) + " / " + totalEpisodes + " 集");
                        AppLog.i("Player", "自动播放下一集 第" + (episodeIndex + 1) + "集 沿用线路="
                                + (currentRoute == null ? "" : currentRoute.source) + "/"
                                + (currentRoute == null ? "" : currentRoute.sourceName));
                        loadRoutesForEpisode(episodeIndex + 1, 0, true);
                    } else {
                        tvMeta.setText("播放结束 · " + activeLabel(currentRoute));
                        showHud(TvGlyphView.ICON_REPLAY, "播放结束",
                                totalEpisodes > 1 ? "已播放到最后一集 · 按确认键重新播放" : null);
                        updatePlayButtonIcon();
                        showControls(true, true);
                    }
                }
            });
            mp.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override
                public boolean onError(MediaPlayer m, int what, int extra) {
                    if (m != player) {
                        return true;
                    }
                    AppLog.w("Player", "播放失败 onError 第" + episodeIndex + "集 source="
                            + (currentRoute == null ? "" : currentRoute.source) + " what=" + what
                            + " extra=" + extra + " 尝试备用线路");
                    releasePlayer();
                    showBuffering(false);
                    tvMeta.setText("当前线路播放失败（" + what + "），尝试备用线路…");
                    postFailover(AppSettings.failoverDelayMs(PlayerActivity.this));
                    return true;
                }
            });
            mp.prepareAsync();
            handler.removeCallbacks(prepareTimeoutRunnable);
            handler.postDelayed(prepareTimeoutRunnable,
                    prepareAttempts <= 1 ? PREPARE_TIMEOUT_MS : PREPARE_RETRY_TIMEOUT_MS);
        } catch (Exception e) {
            AppLog.w("Player", "播放初始化异常 第" + episodeIndex + "集 source=" + route.source + " : "
                    + ServerClient.describeError(e, "未知错误"));
            releasePlayer();
            tvMeta.setText("播放初始化失败：" + ServerClient.describeError(e, "未知错误"));
            postFailover(AppSettings.failoverDelayMs(this));
        }
    }

    /** 记住当前起播线路（按账号 + 内容维度），下次自动下一集或从最近播放进入时沿用 */
    private void rememberRoute(RouteFinder.Route route) {
        if (route == null) {
            return;
        }
        String s = safe(route.source);
        String rid = safe(route.id);
        if (s.length() == 0 || rid.length() == 0) {
            return;
        }
        String title = detailTitle.length() > 0 ? detailTitle : fallbackTitle;
        String year = detailYear.length() > 0 ? detailYear : fallbackYear;
        if (title.length() == 0) {
            return;
        }
        RouteMemory.save(this, client.getSavedUsername(), title, year, s, rid, safe(route.sourceName));
    }

    private void markRenderingStarted() {
        if (renderingStarted) {
            return;
        }
        renderingStarted = true;
        watchedMs = 0L;
        lastTickElapsed = SystemClock.elapsedRealtime();
        lastCommitElapsed = 0L;
        showBuffering(false);
        hideLoading();
        tvMeta.setText("播放中：" + activeLabel(currentRoute));
        rememberRoute(currentRoute);
        AppLog.i("Player", "首帧渲染 第" + episodeIndex + "集 source="
                + (currentRoute == null ? "" : currentRoute.source) + " 已确认线路并记住");
    }

    private void tryNextRoute() {
        for (RouteFinder.Route r : routes) {
            if (r == currentRoute || triedSources.contains(r.source == null ? "" : r.source)) {
                continue;
            }
            String url = (r.playbackUrl != null && r.playbackUrl.length() > 0) ? r.playbackUrl : r.episodeUrl;
            if (url != null && url.length() > 0) {
                AppLog.i("Player", "切换备用线路 -> " + r.source + "/" + r.sourceName
                        + " 第" + episodeIndex + "集");
                startPlayback(r, lastPosSec, false);
                return;
            }
        }
        if (!autoFallbackTried) {
            autoFallbackTried = true;
            AppLog.i("Player", "已知线路均已尝试，自动补搜其它片源 第" + episodeIndex + "集 已试="
                    + triedSources.size());
            autoFallbackSearch();
            return;
        }
        showPlaybackError("所有线路均不可用", "按确认键重试，或使用菜单键换源 / 返回重选剧集");
    }

    /**
     * T2.4.11：当前线路（含沿用上次线路）无法起播且无其它已知候选时，自动做一次全源搜索 + 测速，
     * 找到可用线路后直接切换起播；仍然没有可用线路才提示“所有线路均不可用”。
     */
    private void autoFallbackSearch() {
        final int gen = loadGeneration;
        final int seq = ++routeSearchSeq;
        final int timeout = AppSettings.probeTimeoutMs(this);
        routesSearching = true;
        routesMeasured = false;
        routeSearchMessage = "当前线路不可用，正在自动搜索其它片源…";
        updateRoutesHint();
        updateSearchAllButton();
        if (tvMeta != null) {
            tvMeta.setText("当前线路不可用，正在自动搜索其它片源…");
        }
        AppLog.i("Player", "自动补搜其它片源 第" + episodeIndex + "集 source=" + source
                + " id=" + id + " 已试=" + triedSources.size());
        final List<RouteFinder.Route> known = new ArrayList<RouteFinder.Route>(routes);
        RouteFinder.searchAllAndProbe(client, source, id, fallbackTitle, fallbackYear,
                episodeIndex, searchTitle, known, timeout, new RouteFinder.Callback() {
                    @Override
                    public void onProgress(final String message) {
                        if (seq != routeSearchSeq || gen != loadGeneration || isFinishing()) {
                            return;
                        }
                        routeSearchMessage = message;
                        updateRoutesHint();
                        if (tvMeta != null) {
                            tvMeta.setText(message);
                        }
                    }

                    @Override
                    public void onDone(final RouteFinder.Result result) {
                        if (seq != routeSearchSeq || gen != loadGeneration || isFinishing()) {
                            return;
                        }
                        routesSearching = false;
                        routeSearchMessage = "";
                        if (result.error != null && result.error.length() > 0) {
                            updateRoutesHint();
                            updateSearchAllButton();
                            AppLog.w("Player", "自动补搜失败 第" + episodeIndex + "集：" + result.error);
                            showPlaybackError("所有线路均不可用", "自动搜索其它片源失败 · 按确认键重试");
                            return;
                        }
                        if (result.routes == null || result.routes.isEmpty()) {
                            updateRoutesHint();
                            updateSearchAllButton();
                            AppLog.w("Player", "自动补搜无结果 第" + episodeIndex + "集");
                            showPlaybackError("所有线路均不可用", "没有搜索到其它可用片源 · 按确认键重试");
                            return;
                        }
                        routesMeasured = true;
                        routeLoaded = true;
                        routes.clear();
                        routes.addAll(result.routes);
                        if (panelMode == PANEL_ROUTES) {
                            rebuildRoutesPanel();
                        }
                        updateRoutesHint();
                        updateSearchAllButton();
                        RouteFinder.Route next = null;
                        for (RouteFinder.Route r : routes) {
                            if (r == currentRoute || triedSources.contains(r.source == null ? "" : r.source)) {
                                continue;
                            }
                            if (r.hasError || "failed".equals(r.status)) {
                                continue;
                            }
                            String url = (r.playbackUrl != null && r.playbackUrl.length() > 0)
                                    ? r.playbackUrl : r.episodeUrl;
                            if (url != null && url.length() > 0) {
                                next = r;
                                break;
                            }
                        }
                        if (next == null) {
                            AppLog.w("Player", "自动补搜后仍无未尝试的可用线路 第" + episodeIndex
                                    + "集 共" + routes.size() + "条");
                            showPlaybackError("所有线路均不可用", "自动搜索其它片源仍不可用 · 按确认键重试");
                            return;
                        }
                        AppLog.i("Player", "自动补搜切换备用线路 -> " + next.source + "/" + next.sourceName
                                + " 第" + episodeIndex + "集");
                        startPlayback(next, lastPosSec, false);
                    }
                });
    }

    /** 播放失败终态：退出加载遮罩并展示错误提示，按确认键可重新加载线路。 */
    private void showPlaybackError(String title, String detail) {
        AppLog.i("Player", "播放失败提示 第" + episodeIndex + "集 " + title + " 已试="
                + triedSources.size() + " title=" + (detailTitle.length() > 0 ? detailTitle : fallbackTitle));
        playbackFailed = true;
        showBuffering(false);
        hideLoading();
        String tip = detail == null ? "" : detail;
        if (tvMeta != null) {
            tvMeta.setText(tip.length() > 0 ? title + "：" + tip : title);
        }
        showHud(TvGlyphView.ICON_REPLAY, title, (tip.length() > 0 ? tip + " · " : "") + "按确认键重试", 3200L);
        showControls(true, true);
    }

    /** 重新加载当前剧集线路（错误态按确认键触发）。 */
    private void retryPlayback() {
        int resume = lastPosSec;
        AppLog.i("Player", "点击重试 第" + episodeIndex + "集 续播=" + resume + "s source=" + source
                + " 已试=" + triedSources.size());
        playbackFailed = false;
        triedSources.clear();
        handler.removeCallbacks(prepareTimeoutRunnable);
        loadRoutesForEpisode(episodeIndex, resume, true);
    }

    // ==================== 播放控制 ====================

    private boolean supportsSpeedControl() {
        return Build.VERSION.SDK_INT >= 23;
    }

    private void updatePlayButtonIcon() {
        boolean playing = false;
        try {
            playing = player != null && prepared && player.isPlaying();
        } catch (Exception ignored) {
        }
        if (btnPlay != null) {
            btnPlay.setIcon(playing ? TvGlyphView.ICON_PAUSE : TvGlyphView.ICON_PLAY);
        }
    }

    private void updateVolumeButton() {
        if (btnVolume == null || audioManager == null) {
            return;
        }
        try {
            boolean muted = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) == 0;
            btnVolume.setIcon(muted ? TvGlyphView.ICON_MUTE : TvGlyphView.ICON_VOLUME);
        } catch (Exception ignored) {
        }
    }

    private void togglePause() {
        boolean playing = false;
        try {
            playing = player != null && prepared && player.isPlaying();
        } catch (Exception ignored) {
        }
        if (playing) {
            pausePlayback();
        } else {
            resumePlayback();
        }
    }

    private void pausePlayback() {
        if (player == null || !prepared) {
            return;
        }
        try {
            if (player.isPlaying()) {
                player.pause();
                lastTickElapsed = 0L;
                updatePlayButtonIcon();
                showHud(TvGlyphView.ICON_PAUSE, "已暂停", "按确认键继续播放");
                handler.removeCallbacks(autoHideRunnable);
                if (!controlsVisible) {
                    showControls(true, true);
                }
            }
        } catch (Exception ignored) {
        }
    }

    private void resumePlayback() {
        if (player == null || !prepared) {
            return;
        }
        try {
            if (!player.isPlaying()) {
                player.start();
                updatePlayButtonIcon();
                showHud(TvGlyphView.ICON_PLAY, "继续播放", null);
                scheduleAutoHide();
            }
        } catch (Exception ignored) {
        }
    }

    private void seekBy(int deltaSec) {
        if (player == null || !prepared) {
            return;
        }
        long now = SystemClock.elapsedRealtime();
        int cur = lastPosSec;
        int dur = lastDurSec;
        try {
            // 连续按键时播放器位置尚未更新，沿用上一次跳转目标，避免连按只生效一次
            if (now >= seekGraceUntil) {
                cur = player.getCurrentPosition() / 1000;
            }
            dur = player.getDuration() / 1000;
        } catch (Exception ignored) {
        }
        if (dur <= 0) {
            return;
        }
        int target = Math.max(0, Math.min(dur, cur + deltaSec));
        seekTo(target);
        showSeekHud(deltaSec, target, dur, 1100L);
    }

    private void seekTo(int sec) {
        if (player == null || !prepared) {
            return;
        }
        int dur = lastDurSec;
        try {
            dur = player.getDuration() / 1000;
        } catch (Exception ignored) {
        }
        int target = Math.max(0, Math.min(Math.max(0, dur), sec));
        try {
            player.seekTo(target * 1000);
        } catch (Exception ignored) {
        }
        seekGraceUntil = SystemClock.elapsedRealtime() + 900L;
        lastPosSec = target;
        userSeeked = true;
        if (seekBar != null) {
            seekBar.setProgressValue(target * 1000);
        }
        if (tvTime != null) {
            tvTime.setText(formatTime(target) + " / " + formatTime(dur));
        }
        if (controlsVisible && panelMode == PANEL_NONE) {
            scheduleAutoHide();
        }
    }

    private void toggleMute() {
        if (audioManager == null) {
            return;
        }
        try {
            int cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
            int max = Math.max(1, audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
            if (cur > 0) {
                muteSavedVolume = cur;
                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0);
                updateVolumeButton();
                showHud(TvGlyphView.ICON_MUTE, "已静音", "再次点击恢复音量");
            } else {
                int target = muteSavedVolume > 0 ? muteSavedVolume : Math.max(1, max / 3);
                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0);
                updateVolumeButton();
                showHud(TvGlyphView.ICON_VOLUME, "音量 " + Math.round(target * 100f / max) + "%", null);
            }
        } catch (Exception ignored) {
        }
        scheduleAutoHide();
    }

    private void onNextEpisode() {
        if (episodeIndex >= totalEpisodes || totalEpisodes <= 1) {
            showHud(TvGlyphView.ICON_NEXT, "已是最后一集", null);
            return;
        }
        if (watchedMs >= MIN_WATCH_MS) {
            saveProgress(true);
        }
        loadRoutesForEpisode(episodeIndex + 1, 0, true);
    }

    private void onPrevEpisode() {
        if (episodeIndex <= 1) {
            showHud(TvGlyphView.ICON_PREV, "已是第一集", null);
            return;
        }
        if (watchedMs >= MIN_WATCH_MS) {
            saveProgress(true);
        }
        loadRoutesForEpisode(episodeIndex - 1, 0, true);
    }

    private void selectEpisode(int ep) {
        if (ep < 1 || ep > totalEpisodes) {
            return;
        }
        hidePanel();
        if (ep == episodeIndex && currentRoute != null) {
            return;
        }
        if (watchedMs >= MIN_WATCH_MS) {
            saveProgress(true);
        }
        loadRoutesForEpisode(ep, 0, true);
    }

    // ==================== 倍速 ====================

    private static String formatSpeedLabel(float s) {
        String t = String.format(Locale.ROOT, "%.2f", s);
        while (t.endsWith("0") && !t.endsWith(".0")) {
            t = t.substring(0, t.length() - 1);
        }
        if (t.endsWith(".")) {
            t = t + "0";
        }
        return t + "x";
    }

    private void applySpeed(float speed) {
        currentSpeed = speed;
        if (btnSpeed != null) {
            btnSpeed.setText(formatSpeedLabel(speed));
        }
        if (player != null && prepared && supportsSpeedControl()) {
            try {
                applyPlayerSpeed(player, speed);
            } catch (Exception ignored) {
            }
        }
    }

    private void buildSpeedChips() {
        if (llSpeeds == null) {
            return;
        }
        llSpeeds.removeAllViews();
        for (int i = 0; i < SPEED_VALUES.length; i++) {
            final float speed = SPEED_VALUES[i];
            TextView tv = new TextView(this);
            tv.setText(formatSpeedLabel(speed));
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            tv.setTextColor(0xFFFFFFFF);
            tv.setGravity(Gravity.CENTER);
            tv.setPadding(dp(14), dp(9), dp(14), dp(9));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = dp(8);
            tv.setLayoutParams(lp);
            tv.setClickable(true);
            tv.setFocusable(true);
            tv.setBackgroundResource(R.drawable.tv_player_pill_bg);
            tv.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (!supportsSpeedControl()) {
                        showHud(TvGlyphView.ICON_PLAY, "当前系统不支持倍速播放", "需要 Android 6.0 及以上系统");
                        return;
                    }
                    applySpeed(speed);
                    refreshSpeedChips();
                    showHud(TvGlyphView.ICON_FF, formatSpeedLabel(speed) + " 倍速", null);
                }
            });
            TvAnim.focusScale(tv);
            llSpeeds.addView(tv);
        }
    }

    private void refreshSpeedChips() {
        if (btnSpeed != null) {
            btnSpeed.setText(formatSpeedLabel(currentSpeed));
        }
        if (llSpeeds == null) {
            return;
        }
        for (int i = 0; i < llSpeeds.getChildCount() && i < SPEED_VALUES.length; i++) {
            View child = llSpeeds.getChildAt(i);
            boolean active = Math.abs(SPEED_VALUES[i] - currentSpeed) < 0.01f;
            child.setBackgroundResource(active ? R.drawable.tv_player_pill_active_bg : R.drawable.tv_player_pill_bg);
            if (active) {
                speedFocusTarget = child;
            }
        }
        if (speedFocusTarget == null && llSpeeds.getChildCount() > 0) {
            speedFocusTarget = llSpeeds.getChildAt(0);
        }
    }

    // ==================== 面板（选集 / 换源 / 设置） ====================

    private void showPanel(int mode) {
        if (panelSheet == null) {
            return;
        }
        if (panelMode == mode && panelSheet.getVisibility() == View.VISIBLE) {
            hidePanel();
            return;
        }
        boolean wasOpen = panelMode != PANEL_NONE && panelSheet.getVisibility() == View.VISIBLE;
        panelMode = mode;
        panelEpisodesBox.setVisibility(mode == PANEL_EPISODES ? View.VISIBLE : View.GONE);
        panelRoutesBox.setVisibility(mode == PANEL_ROUTES ? View.VISIBLE : View.GONE);
        panelSettingsBox.setVisibility(mode == PANEL_SETTINGS ? View.VISIBLE : View.GONE);
        View cf = getCurrentFocus();
        if (cf != null) {
            cf.clearFocus();
        }
        handler.removeCallbacks(autoHideRunnable);
        if (controlsVisible) {
            controlsVisible = false;
            topBar.setVisibility(View.GONE);
            bottomDock.setVisibility(View.GONE);
            topBar.setAlpha(1f);
            topBar.setTranslationY(0f);
            bottomDock.setAlpha(1f);
            bottomDock.setTranslationY(0f);
        }
        if (mode == PANEL_EPISODES) {
            tvPanelTitle.setText("选集（第 " + episodeIndex + " / " + totalEpisodes + " 集）");
            rebuildEpisodePanels();
        } else if (mode == PANEL_ROUTES) {
            tvPanelTitle.setText("换源（新源看满 15 秒后才覆盖旧记录）");
            rebuildRoutesPanel();
        } else {
            tvPanelTitle.setText("播放设置");
            refreshSpeedChips();
        }
        panelScrim.setVisibility(View.VISIBLE);
        if (!wasOpen) {
            panelScrim.setAlpha(0f);
            panelScrim.animate().setListener(null).alpha(1f).setDuration(180).start();
            panelSheet.setVisibility(View.VISIBLE);
            panelSheet.setAlpha(0f);
            panelSheet.setTranslationY(dp(260));
            panelSheet.animate().setListener(null).alpha(1f).translationY(0f).setDuration(220)
                    .setInterpolator(new DecelerateInterpolator()).start();
        }
        panelSheet.post(new Runnable() {
            @Override
            public void run() {
                focusPanelInitial();
            }
        });
    }

    private void hidePanel() {
        if (panelMode == PANEL_NONE && (panelSheet == null || panelSheet.getVisibility() != View.VISIBLE)) {
            return;
        }
        panelMode = PANEL_NONE;
        View cf = getCurrentFocus();
        if (cf != null) {
            cf.clearFocus();
        }
        if (panelSheet != null && panelSheet.getVisibility() == View.VISIBLE) {
            panelSheet.animate().setListener(null)
                    .alpha(0f)
                    .translationY(dp(260))
                    .setDuration(180)
                    .setListener(new AnimatorListenerAdapter() {
                        @Override
                        public void onAnimationEnd(Animator animation) {
                            if (panelMode == PANEL_NONE) {
                                panelSheet.setVisibility(View.GONE);
                            }
                            panelSheet.setAlpha(1f);
                            panelSheet.setTranslationY(0f);
                        }
                    }).start();
        }
        if (panelScrim != null && panelScrim.getVisibility() == View.VISIBLE) {
            panelScrim.animate().setListener(null).alpha(0f).setDuration(150).setListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    if (panelMode == PANEL_NONE) {
                        panelScrim.setVisibility(View.GONE);
                    }
                    panelScrim.setAlpha(1f);
                }
            }).start();
        }
        if (prepared) {
            showControls(true, true);
        }
    }

    /** 立即收起面板（加载新剧集时使用，不做收起动画，避免与加载遮罩叠加）。 */
    private void closePanelImmediate() {
        if (panelSheet == null) {
            return;
        }
        if (panelMode == PANEL_NONE && panelSheet.getVisibility() != View.VISIBLE) {
            return;
        }
        panelMode = PANEL_NONE;
        View cf = getCurrentFocus();
        if (cf != null) {
            cf.clearFocus();
        }
        panelSheet.animate().setListener(null).cancel();
        panelScrim.animate().setListener(null).cancel();
        panelSheet.setVisibility(View.GONE);
        panelSheet.setAlpha(1f);
        panelSheet.setTranslationY(0f);
        panelScrim.setVisibility(View.GONE);
        panelScrim.setAlpha(1f);
    }

    private void focusPanelInitial() {
        if (panelMode == PANEL_EPISODES) {
            focusView(gvEpisodes);
            gvEpisodes.requestFocus();
        } else if (panelMode == PANEL_ROUTES) {
            if (gvRoutes != null && routeAdapter != null && routeAdapter.getCount() > 0) {
                gvRoutes.setFocusableInTouchMode(true);
                gvRoutes.requestFocus();
                int current = currentRouteIndex();
                gvRoutes.setSelection(current >= 0 ? current : 0);
                gvRoutes.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        if (panelMode != PANEL_ROUTES) {
                            return;
                        }
                        View sel = gvRoutes.getSelectedView();
                        if (sel == null && gvRoutes.getChildCount() > 0) {
                            sel = gvRoutes.getChildAt(0);
                        }
                        applyRouteCardFocus(sel);
                    }
                }, 120L);
            } else if (btnSearchAllRoutes != null) {
                focusView(btnSearchAllRoutes);
            }
        } else if (panelMode == PANEL_SETTINGS) {
            if (speedFocusTarget != null) {
                focusView(speedFocusTarget);
            } else if (btnPanelEpisodes != null) {
                focusView(btnPanelEpisodes);
            }
        }
    }

    private void rebuildEpisodePanels() {
        if (llEpisodeGroups == null || gvEpisodes == null) {
            return;
        }
        llEpisodeGroups.removeAllViews();
        final int groups = Math.max(1, (totalEpisodes + 49) / 50);
        final int activeGroup = Math.max(0, (episodeIndex - 1) / 50);
        for (int i = 0; i < groups; i++) {
            final int start = i * 50 + 1;
            final int end = Math.min(totalEpisodes, (i + 1) * 50);
            TextView tv = new TextView(this);
            tv.setText(start + "-" + end);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            tv.setTextColor(0xFFFFFFFF);
            tv.setGravity(Gravity.CENTER);
            tv.setPadding(dp(12), dp(6), dp(12), dp(6));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = dp(8);
            tv.setLayoutParams(lp);
            tv.setBackgroundResource(i == activeGroup ? R.drawable.tv_player_pill_active_bg : R.drawable.tv_player_pill_bg);
            tv.setClickable(true);
            tv.setFocusable(true);
            final int groupIndex = i;
            final int groupStart = start;
            tv.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    highlightEpisodeGroup(groupIndex);
                    gvEpisodes.setSelection(groupStart - 1);
                }
            });
            TvAnim.focusScale(tv);
            llEpisodeGroups.addView(tv);
        }
        gvEpisodes.setAdapter(new EpisodeAdapter());
        gvEpisodes.post(new Runnable() {
            @Override
            public void run() {
                gvEpisodes.setSelection(Math.max(0, episodeIndex - 1));
            }
        });
    }

    private void highlightEpisodeGroup(int activeGroup) {
        if (llEpisodeGroups == null) {
            return;
        }
        for (int i = 0; i < llEpisodeGroups.getChildCount(); i++) {
            View child = llEpisodeGroups.getChildAt(i);
            child.setBackgroundResource(i == activeGroup ? R.drawable.tv_player_pill_active_bg : R.drawable.tv_player_pill_bg);
        }
    }

    private class EpisodeAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return totalEpisodes;
        }

        @Override
        public Object getItem(int position) {
            return position + 1;
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            TextView tv;
            if (convertView instanceof TextView) {
                tv = (TextView) convertView;
            } else {
                tv = new TextView(PlayerActivity.this);
                tv.setLayoutParams(new GridView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40)));
                tv.setGravity(Gravity.CENTER);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
                tv.setTextColor(0xFFFFFFFF);
                tv.setClickable(true);
                tv.setFocusable(true);
            }
            final int ep = position + 1;
            tv.setText(String.valueOf(ep));
            LiquidGlass.apply(tv, 12f, LiquidGlassDrawable.STYLE_GOLD_SOFT, 2f, false);
            tv.setSelected(ep == episodeIndex);
            tv.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectEpisode(ep);
                }
            });
            return tv;
        }
    }

    /** 线路面板（T2.3.0 对齐手机端 V1.5.4）：顶部手动测速按钮 + 一行 4 个的线路气泡网格 */
    private void rebuildRoutesPanel() {
        if (gvRoutes == null) {
            return;
        }
        if (routeAdapter == null) {
            routeAdapter = new RouteBubbleAdapter();
        }
        if (gvRoutes.getAdapter() != routeAdapter) {
            gvRoutes.setAdapter(routeAdapter);
        } else {
            routeAdapter.notifyDataSetChanged();
        }
        updateRoutesHint();
        updateSearchAllButton();
    }

    private int currentRouteIndex() {
        for (int i = 0; i < routes.size(); i++) {
            if (routes.get(i) == currentRoute) {
                return i;
            }
        }
        return -1;
    }

    private void updateRoutesHint() {
        if (tvRoutesHint == null) {
            return;
        }
        if (routesSearching) {
            tvRoutesHint.setText(routeSearchMessage.length() > 0 ? routeSearchMessage : "正在搜索所有源并测速…");
            return;
        }
        if (!routeLoaded && routes.isEmpty()) {
            tvRoutesHint.setText("正在获取线路…");
            return;
        }
        if (routes.isEmpty()) {
            tvRoutesHint.setText("暂无线路，点击「搜索所有源并测速」");
            return;
        }
        if (routesMeasured) {
            tvRoutesHint.setText("共 " + routes.size() + " 条 · 已按测速排序 · 点击气泡切换");
        } else {
            tvRoutesHint.setText("当前 " + routes.size() + " 条 · 点按钮搜索所有源并测速");
        }
    }

    private void updateSearchAllButton() {
        if (btnSearchAllRoutes == null) {
            return;
        }
        btnSearchAllRoutes.setEnabled(!routesSearching);
        btnSearchAllRoutes.setAlpha(routesSearching ? 0.55f : 1f);
        btnSearchAllRoutes.setText(routesSearching ? "测速中…" : "搜索所有源并测速");
    }

    /** 手动全源搜索并测速（T2.3.0 对齐手机端 V1.5.4）：只有点击按钮才触发，不影响正常起播速度 */
    private void startSearchAllRoutes() {
        if (routesSearching) {
            return;
        }
        routesSearching = true;
        routesMeasured = false;
        routeSearchMessage = "正在搜索所有片源…";
        updateRoutesHint();
        updateSearchAllButton();
        final int seq = ++routeSearchSeq;
        final int timeout = AppSettings.probeTimeoutMs(this);
        final List<RouteFinder.Route> known = new ArrayList<RouteFinder.Route>(routes);
        RouteFinder.searchAllAndProbe(client, source, id, fallbackTitle, fallbackYear,
                episodeIndex, searchTitle, known, timeout, new RouteFinder.Callback() {
                    @Override
                    public void onProgress(final String message) {
                        if (seq != routeSearchSeq) {
                            return;
                        }
                        routeSearchMessage = message;
                        updateRoutesHint();
                        if (tvMeta != null) {
                            tvMeta.setText(message);
                        }
                    }

                    @Override
                    public void onDone(RouteFinder.Result result) {
                        if (seq != routeSearchSeq || isFinishing()) {
                            return;
                        }
                        routesSearching = false;
                        routeSearchMessage = "";
                        if (result.error != null && result.error.length() > 0) {
                            updateRoutesHint();
                            updateSearchAllButton();
                            showHud(TvGlyphView.ICON_SOURCE, "全源测速失败", result.error);
                            return;
                        }
                        if (result.routes.isEmpty()) {
                            updateRoutesHint();
                            updateSearchAllButton();
                            showHud(TvGlyphView.ICON_SOURCE, "没有找到可用线路", null);
                            return;
                        }
                        String curSource = currentRoute == null ? null : currentRoute.source;
                        routesMeasured = true;
                        routes.clear();
                        routes.addAll(result.routes);
                        currentRoute = null;
                        if (curSource != null) {
                            for (RouteFinder.Route r : routes) {
                                if (curSource.equals(r.source)) {
                                    currentRoute = r;
                                    break;
                                }
                            }
                        }
                        rebuildRoutesPanel();
                        RouteFinder.Route fastest = routes.get(0);
                        showHud(TvGlyphView.ICON_SOURCE, "测速完成 · 共 " + routes.size() + " 条",
                                "推荐：" + displaySourceName(fastest) + " " + routeSpeedText(fastest));
                        if (panelMode == PANEL_ROUTES) {
                            gvRoutes.post(new Runnable() {
                                @Override
                                public void run() {
                                    int idx = currentRouteIndex();
                                    gvRoutes.setSelection(idx >= 0 ? idx : 0);
                                    applyRouteCardFocus(gvRoutes.getSelectedView());
                                }
                            });
                        }
                    }
                });
    }

    private static String displaySourceName(RouteFinder.Route r) {
        if (r == null) {
            return "";
        }
        if (r.sourceName != null && r.sourceName.length() > 0) {
            return r.sourceName;
        }
        return r.source == null ? "" : r.source;
    }

    /** 气泡第二行：源速度 / 可用状态 */
    private static String routeSpeedText(RouteFinder.Route r) {
        if (r == null) {
            return "";
        }
        if (r.hasError || "failed".equals(r.status)) {
            return "不可用";
        }
        if (r.speedKBps > 0) {
            if (r.speedKBps >= 1024) {
                return String.format(Locale.ROOT, "%.2fMB/s", r.speedKBps / 1024.0);
            }
            return String.format(Locale.ROOT, "%.0fKB/s", r.speedKBps);
        }
        if ("ok".equals(r.status) && r.playable) {
            return "可播放";
        }
        if (r.pingTime > 0) {
            return "延迟 " + r.pingTime + "ms";
        }
        if (r.status != null && r.status.length() > 0 && !"unknown".equals(r.status)) {
            return r.status;
        }
        return "未测速";
    }

    private static int routeSpeedColor(RouteFinder.Route r) {
        if (r == null) {
            return 0xFF94A3B8;
        }
        if (r.hasError || "failed".equals(r.status)) {
            return 0xFFF87171;
        }
        if (r.speedKBps > 0 || ("ok".equals(r.status) && r.playable)) {
            return 0xFF22C55E;
        }
        return 0xFFFBBF24;
    }

    /** 气泡第三行：清晰度 · 首片耗时 · 来源标记 */
    private static String routeInfoText(RouteFinder.Route r, boolean measured) {
        if (r == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        if (r.quality != null && r.quality.length() > 0 && !"未知".equals(r.quality)) {
            sb.append(r.quality);
        }
        if (r.startupTimeMs > 0) {
            if (sb.length() > 0) {
                sb.append(" · ");
            }
            sb.append("首片").append(r.startupTimeMs).append("ms");
        }
        if (r.savedSource) {
            if (sb.length() > 0) {
                sb.append(" · ");
            }
            sb.append("上次源");
        }
        if (sb.length() == 0) {
            sb.append("点击切换");
        }
        return sb.toString();
    }

    private void applyRouteCardFocus(View view) {
        if (view == null || view == routeFocusedCard) {
            return;
        }
        clearRouteCardFocus();
        routeFocusedCard = view;
        TvAnim.applyFocusVisual(view, true);
    }

    private void clearRouteCardFocus() {
        if (routeFocusedCard != null) {
            final View old = routeFocusedCard;
            routeFocusedCard = null;
            TvAnim.applyFocusVisual(old, false);
        }
    }

    private void switchToRoute(RouteFinder.Route route) {
        if (route == null) {
            return;
        }
        if (route == currentRoute) {
            showHud(TvGlyphView.ICON_SOURCE, "当前已是该线路", route.label());
            return;
        }
        int resume = lastPosSec;
        hidePanel();
        startPlayback(route, resume, false);
        showHud(TvGlyphView.ICON_SOURCE, "已切换线路", route.label());
    }

    private class RouteBubbleAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return routes.size();
        }

        @Override
        public Object getItem(int position) {
            return routes.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View v = convertView;
            if (v == null) {
                v = getLayoutInflater().inflate(R.layout.item_route_bubble, parent, false);
                LiquidGlass.apply(v, 16f, LiquidGlassDrawable.STYLE_GLASS, 2f, false);
                TvAnim.pressScale(v);
            }
            ViewGroup.LayoutParams lp = v.getLayoutParams();
            if (lp == null) {
                v.setLayoutParams(new GridView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(60)));
            } else if (lp.height != dp(60) || lp.width != ViewGroup.LayoutParams.MATCH_PARENT) {
                lp.width = ViewGroup.LayoutParams.MATCH_PARENT;
                lp.height = dp(60);
                v.setLayoutParams(lp);
            }
            if (position >= routes.size()) {
                return v;
            }
            final RouteFinder.Route route = routes.get(position);
            boolean current = route == currentRoute;
            TextView tvName = (TextView) v.findViewById(R.id.bubble_name);
            TextView tvSpeed = (TextView) v.findViewById(R.id.bubble_speed);
            TextView tvInfo = (TextView) v.findViewById(R.id.bubble_info);
            String name = displaySourceName(route);
            tvName.setText(current ? name + " · 当前" : name);
            tvName.setTextColor(current ? 0xFF06B6D4 : 0xFFFFFFFF);
            tvSpeed.setText(routeSpeedText(route));
            tvSpeed.setTextColor(routeSpeedColor(route));
            tvInfo.setText(routeInfoText(route, routesMeasured));
            v.setSelected(false);
            return v;
        }
    }

    // ==================== 实时网速（右上角常显纯文字，对齐手机端） ====================

    private void updateNetSpeed() {
        if (tvNetSpeed == null) {
            return;
        }
        long now = SystemClock.elapsedRealtime();
        long rx = currentPlaybackRxBytes();
        if (rx == NET_SPEED_UNKNOWN) {
            // 系统完全不提供流量统计时明确提示，避免一直误显示 0KB/s
            tvNetSpeed.setText("--KB/s");
            lastRxBytes = NET_SPEED_UNKNOWN;
            lastSpeedElapsed = 0L;
            return;
        }
        if (lastRxBytes == NET_SPEED_UNKNOWN || lastSpeedElapsed == 0L || now < lastSpeedElapsed) {
            lastRxBytes = rx;
            lastSpeedElapsed = now;
            return;
        }
        long dt = now - lastSpeedElapsed;
        if (dt < NET_SPEED_MIN_INTERVAL_MS) {
            return;
        }
        long delta = rx - lastRxBytes;
        if (delta < 0) {
            delta = 0;
        }
        double bps = delta * 1000.0 / (double) dt;
        tvNetSpeed.setText(formatNetSpeed(bps));
        lastRxBytes = rx;
        lastSpeedElapsed = now;
    }

    /**
     * T2.4.14：TV 端 MediaPlayer 的 HTTP 拉流由系统媒体服务进程完成，接收字节不会计入
     * 本应用 UID 的 TrafficStats.getUidRxBytes()（恒为 0，导致右上角一直显示 0KB/s）。
     * 电视盒子场景下播放流量几乎全部来自本应用，改为优先取整机接收字节；
     * 整机统计不可用时依次回退 /proc/net/dev 直读、本应用 UID 统计。
     */
    private static long currentPlaybackRxBytes() {
        long total = TrafficStats.UNSUPPORTED;
        try {
            total = TrafficStats.getTotalRxBytes();
        } catch (Throwable ignored) {
        }
        if (total != TrafficStats.UNSUPPORTED && total >= 0) {
            return total;
        }
        long proc = readProcNetDevRxBytes();
        if (proc >= 0) {
            return proc;
        }
        long uid = TrafficStats.UNSUPPORTED;
        try {
            uid = TrafficStats.getUidRxBytes(android.os.Process.myUid());
        } catch (Throwable ignored) {
        }
        if (uid != TrafficStats.UNSUPPORTED && uid >= 0) {
            return uid;
        }
        return NET_SPEED_UNKNOWN;
    }

    private static long readProcNetDevRxBytes() {
        BufferedReader reader = null;
        try {
            reader = new BufferedReader(new FileReader("/proc/net/dev"));
            String line;
            long sum = 0L;
            boolean any = false;
            while ((line = reader.readLine()) != null) {
                int colon = line.indexOf(':');
                if (colon <= 0) {
                    continue;
                }
                String iface = line.substring(0, colon).trim();
                if ("lo".equals(iface)) {
                    continue;
                }
                StringTokenizer st = new StringTokenizer(line.substring(colon + 1));
                if (!st.hasMoreTokens()) {
                    continue;
                }
                try {
                    long rx = Long.parseLong(st.nextToken());
                    if (rx >= 0) {
                        sum += rx;
                        any = true;
                    }
                } catch (NumberFormatException ignored) {
                }
            }
            return any ? sum : -1L;
        } catch (Throwable ignored) {
            return -1L;
        } finally {
            if (reader != null) {
                try {
                    reader.close();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private static String formatNetSpeed(double bytesPerSec) {
        if (bytesPerSec >= 1024.0 * 1024.0) {
            return String.format(Locale.ROOT, "%.2fMB/s", bytesPerSec / (1024.0 * 1024.0));
        }
        if (bytesPerSec >= 1024.0) {
            return String.format(Locale.ROOT, "%.0fKB/s", bytesPerSec / 1024.0);
        }
        if (bytesPerSec >= 100.0) {
            return String.format(Locale.ROOT, "%.1fKB/s", bytesPerSec / 1024.0);
        }
        return "0KB/s";
    }

    // ==================== 控制栏显示/隐藏 ====================

    private void showControls(boolean animated, boolean focusDock) {
        if (topBar == null || bottomDock == null) {
            return;
        }
        if (controlsVisible && topBar.getVisibility() == View.VISIBLE) {
            if (focusDock) {
                focusView(btnPlay);
            }
            scheduleAutoHide();
            return;
        }
        controlsVisible = true;
        handler.removeCallbacks(autoHideRunnable);
        topBar.setVisibility(View.VISIBLE);
        bottomDock.setVisibility(View.VISIBLE);
        if (animated) {
            topBar.animate().setListener(null).cancel();
            bottomDock.animate().setListener(null).cancel();
            topBar.setAlpha(0f);
            topBar.setTranslationY(-dp(16));
            topBar.animate().alpha(1f).translationY(0f).setDuration(180).start();
            bottomDock.setAlpha(0f);
            bottomDock.setTranslationY(dp(32));
            bottomDock.animate().alpha(1f).translationY(0f).setDuration(220)
                    .setInterpolator(new DecelerateInterpolator()).start();
        } else {
            topBar.animate().setListener(null).cancel();
            bottomDock.animate().setListener(null).cancel();
            topBar.setAlpha(1f);
            topBar.setTranslationY(0f);
            bottomDock.setAlpha(1f);
            bottomDock.setTranslationY(0f);
        }
        if (focusDock) {
            focusView(btnPlay);
        }
        scheduleAutoHide();
    }

    private void hideControls(boolean animated) {
        controlsVisible = false;
        handler.removeCallbacks(autoHideRunnable);
        View cf = getCurrentFocus();
        if (cf != null) {
            cf.clearFocus();
        }
        if (topBar == null || bottomDock == null) {
            return;
        }
        if (!animated) {
            topBar.animate().setListener(null).cancel();
            bottomDock.animate().setListener(null).cancel();
            topBar.setVisibility(View.GONE);
            bottomDock.setVisibility(View.GONE);
            topBar.setAlpha(1f);
            topBar.setTranslationY(0f);
            bottomDock.setAlpha(1f);
            bottomDock.setTranslationY(0f);
            return;
        }
        topBar.animate().setListener(null).alpha(0f).translationY(-dp(16)).setDuration(160)
                .setListener(new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(Animator animation) {
                        if (!controlsVisible && panelMode == PANEL_NONE) {
                            topBar.setVisibility(View.GONE);
                        }
                        topBar.setAlpha(1f);
                        topBar.setTranslationY(0f);
                    }
                }).start();
        bottomDock.animate().setListener(null).alpha(0f).translationY(dp(32)).setDuration(160)
                .setListener(new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(Animator animation) {
                        if (!controlsVisible && panelMode == PANEL_NONE) {
                            bottomDock.setVisibility(View.GONE);
                        }
                        bottomDock.setAlpha(1f);
                        bottomDock.setTranslationY(0f);
                    }
                }).start();
    }

    private void scheduleAutoHide() {
        handler.removeCallbacks(autoHideRunnable);
        if (!controlsVisible || panelMode != PANEL_NONE || player == null || !prepared) {
            return;
        }
        boolean playing = false;
        try {
            playing = player.isPlaying();
        } catch (Exception ignored) {
        }
        if (!playing) {
            return;
        }
        handler.postDelayed(autoHideRunnable, AUTO_HIDE_MS);
    }

    // ==================== HUD / 加载 / 缓冲 ====================

    private void showHud(int icon, String text, String sub) {
        showHud(icon, text, sub, 1100L);
    }

    private void showHud(int icon, String text, String sub, long durationMs) {
        showHudInternal(icon, text, sub, durationMs, -1f);
    }

    /** T2.4.0：快进/快退专用 HUD，附带屏幕中央实时进度条（对齐手机端 V1.5.12） */
    private void showSeekHud(int deltaSec, int targetSec, int durSec, long durationMs) {
        float progress = durSec > 0 ? Math.max(0f, Math.min(1f, targetSec / (float) durSec)) : 0f;
        showHudInternal(deltaSec >= 0 ? TvGlyphView.ICON_FF : TvGlyphView.ICON_REW,
                (deltaSec >= 0 ? "快进 +" : "快退 -") + Math.abs(deltaSec) + " 秒",
                formatTime(targetSec) + " / " + formatTime(durSec), durationMs, progress);
    }

    private void showHudInternal(int icon, String text, String sub, long durationMs, float progress) {
        if (hudBox == null) {
            return;
        }
        handler.removeCallbacks(hudHideRunnable);
        hudIcon.setIcon(icon);
        hudText.setText(text == null ? "" : text);
        if (sub != null && sub.length() > 0) {
            hudSub.setText(sub);
            hudSub.setVisibility(View.VISIBLE);
        } else {
            hudSub.setVisibility(View.GONE);
        }
        if (hudProgressTrack != null && hudProgressFill != null) {
            if (progress >= 0f) {
                hudProgressTrack.setVisibility(View.VISIBLE);
                int trackW = hudProgressTrack.getWidth();
                if (trackW <= 0) {
                    trackW = dp(260);
                }
                int fillW = Math.max(dp(4), Math.round(trackW * Math.max(0f, Math.min(1f, progress))));
                ViewGroup.LayoutParams lp = hudProgressFill.getLayoutParams();
                if (lp != null) {
                    lp.width = fillW;
                    hudProgressFill.setLayoutParams(lp);
                }
            } else {
                hudProgressTrack.setVisibility(View.GONE);
            }
        }
        hudBox.setVisibility(View.VISIBLE);
        if (hudShowing) {
            hudBox.animate().setListener(null).cancel();
            hudBox.setAlpha(1f);
            hudBox.setScaleX(1f);
            hudBox.setScaleY(1f);
        } else {
            hudShowing = true;
            hudBox.animate().setListener(null).cancel();
            hudBox.setAlpha(0f);
            hudBox.setScaleX(0.92f);
            hudBox.setScaleY(0.92f);
            hudBox.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(120).start();
        }
        handler.postDelayed(hudHideRunnable, durationMs);
    }

    /** 进度条平滑过渡：避免 35 → 47 → 59 的跳动生硬感（对齐手机端 V1.5.9） */
    private void setLoadingProgress(final int target) {
        if (loadingBar == null) {
            return;
        }
        final int value = Math.max(0, Math.min(100, target));
        if (loadingBarAnimator != null) {
            loadingBarAnimator.cancel();
            loadingBarAnimator = null;
        }
        int current = loadingBar.getProgress();
        if (Math.abs(value - current) <= 1) {
            loadingBar.setProgress(value);
            return;
        }
        loadingBarAnimator = ValueAnimator.ofInt(current, value);
        loadingBarAnimator.setDuration(240L);
        loadingBarAnimator.setInterpolator(new DecelerateInterpolator());
        loadingBarAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                if (loadingBar != null) {
                    loadingBar.setProgress((Integer) animation.getAnimatedValue());
                }
            }
        });
        loadingBarAnimator.start();
    }

    private void showLoading(String title, String sub) {
        loadingVisible = true;
        handler.removeCallbacks(autoHideRunnable);
        closePanelImmediate();
        if (controlsVisible) {
            hideControls(false);
        }
        if (loadingText != null) {
            loadingText.setText(title);
        }
        if (loadingSub != null) {
            loadingSub.setText(sub);
        }
        if (loadingBar != null) {
            setLoadingProgress(35);
        }
        if (loadingOverlay != null) {
            boolean appearing = loadingOverlay.getVisibility() != View.VISIBLE;
            loadingOverlay.animate().setListener(null).cancel();
            loadingOverlay.setClickable(false);
            loadingOverlay.setVisibility(View.VISIBLE);
            if (appearing) {
                loadingOverlay.setAlpha(0f);
                loadingOverlay.animate().alpha(1f).setDuration(220L).start();
                if (loadingContent != null) {
                    loadingContent.animate().cancel();
                    loadingContent.setAlpha(0f);
                    loadingContent.setScaleX(0.92f);
                    loadingContent.setScaleY(0.92f);
                    loadingContent.setTranslationY(dp(14));
                    loadingContent.animate()
                            .alpha(1f)
                            .scaleX(1f)
                            .scaleY(1f)
                            .translationY(0f)
                            .setDuration(340L)
                            .setInterpolator(new DecelerateInterpolator())
                            .start();
                }
            } else {
                loadingOverlay.setAlpha(1f);
            }
            if (loadingSpinner != null) {
                loadingSpinner.start();
            }
        }
    }

    private void hideLoading() {
        if (!loadingVisible) {
            return;
        }
        loadingVisible = false;
        if (loadingOverlay == null) {
            return;
        }
        loadingOverlay.animate().setListener(null).cancel();
        loadingOverlay.animate().alpha(0f).setDuration(240L)
                .setListener(new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(Animator animation) {
                        if (!loadingVisible) {
                            loadingOverlay.setVisibility(View.GONE);
                        }
                        loadingOverlay.setAlpha(1f);
                        if (loadingContent != null) {
                            loadingContent.setAlpha(1f);
                            loadingContent.setScaleX(1f);
                            loadingContent.setScaleY(1f);
                            loadingContent.setTranslationY(0f);
                        }
                    }
                }).start();
        if (loadingContent != null) {
            loadingContent.animate().cancel();
            loadingContent.animate()
                    .alpha(0f)
                    .scaleX(1.08f)
                    .scaleY(1.08f)
                    .translationY(-dp(10))
                    .setDuration(240L)
                    .start();
        }
    }

    private void showBuffering(boolean show) {
        if (bufferingBox == null) {
            return;
        }
        bufferingWanted = show;
        if (show) {
            if (bufferingBox.getVisibility() != View.VISIBLE) {
                bufferingBox.setVisibility(View.VISIBLE);
                bufferingBox.setAlpha(0f);
                bufferingBox.animate().setListener(null).alpha(1f).setDuration(160).start();
            }
        } else {
            if (bufferingBox.getVisibility() == View.VISIBLE) {
                bufferingBox.animate().setListener(null).alpha(0f).setDuration(140)
                        .setListener(new AnimatorListenerAdapter() {
                            @Override
                            public void onAnimationEnd(Animator animation) {
                                if (!bufferingWanted) {
                                    bufferingBox.setVisibility(View.GONE);
                                    bufferingBox.setAlpha(1f);
                                }
                            }
                        }).start();
            }
        }
    }

    // ==================== 进度 / 记录 ====================

    private void updateProgressUi() {
        if (player == null || !prepared) {
            return;
        }
        if (SystemClock.elapsedRealtime() < seekGraceUntil) {
            // 刚执行 seek 的短暂窗口内保持已设置的跳转进度，避免播放器尚未刷新位置时进度条与时间回到旧值
            return;
        }
        try {
            int posMs = player.getCurrentPosition();
            int durMs = player.getDuration();
            int posSec = Math.max(0, posMs / 1000);
            if (!renderingStarted && lastPosSec > 0 && posSec < lastPosSec) {
                // V1.5.4 防呆：首帧渲染前播放器位置可能仍是 0（续播 seek 尚未生效），
                // 不能把续播位置回写成 0，否则切换线路 / 点击重试会从 0 重新播放。
                if (durMs > 0) {
                    lastDurSec = Math.max(0, durMs / 1000);
                    if (seekBar != null) {
                        seekBar.setMaxValue(Math.max(1, durMs));
                        seekBar.setProgressValue(lastPosSec * 1000);
                    }
                    if (tvTime != null) {
                        tvTime.setText(formatTime(lastPosSec) + " / " + formatTime(lastDurSec));
                    }
                }
                return;
            }
            lastPosSec = posSec;
            lastDurSec = Math.max(0, durMs / 1000);
            if (seekBar != null) {
                seekBar.setMaxValue(Math.max(1, durMs));
                seekBar.setProgressValue(posMs);
            }
        } catch (Exception ignored) {
        }
        if (tvTime != null) {
            tvTime.setText(formatTime(lastPosSec) + " / " + formatTime(lastDurSec));
        }
    }

    private void saveProgress(boolean blocking) {
        // V1.5.4 防呆：必须已拿到首帧（renderingStarted）且真实观看满 15 秒才允许写入
        if (!renderingStarted || watchedMs < MIN_WATCH_MS) {
            return;
        }
        final String sSource = currentRoute != null ? safe(currentRoute.source) : source;
        final String sId = currentRoute != null ? safe(currentRoute.id) : id;
        if (sSource.length() == 0 || sId.length() == 0) {
            return;
        }
        int posSec = 0;
        int durSec = 0;
        try {
            if (player != null) {
                posSec = Math.max(0, player.getCurrentPosition() / 1000);
                durSec = Math.max(0, player.getDuration() / 1000);
            }
        } catch (Exception ignored) {
        }
        if (posSec < 1 || durSec <= 0) {
            return;
        }
        // V1.5.4 防呆：用户本次未主动拖动过进度、读到的位置却明显早于本集续播基准时，
        // 判定为续播 seek 未生效（从 0 播放），拒绝覆盖已有的旧记录。
        if (!userSeeked && resumeBasePosSec > 5 && posSec + 5 < resumeBasePosSec) {
            return;
        }
        final String sName = currentRoute != null ? safe(currentRoute.sourceName) : "";
        final String title = detailTitle.length() > 0 ? detailTitle : fallbackTitle;
        final String year = detailYear.length() > 0 ? detailYear : fallbackYear;
        try {
            JSONObject record = HistoryRecord.buildRecord(title, sName, detailCover, year, episodeIndex,
                    totalEpisodes, posSec, durSec, searchTitle);
            final JSONObject body = new JSONObject();
            body.put("key", sSource + "+" + sId);
            body.put("record", record);
            Runnable task = new Runnable() {
                @Override
                public void run() {
                    try {
                        client.postJson("/api/playrecords", body);
                    } catch (Exception ignored) {
                    }
                }
            };
            if (blocking) {
                Thread t = new Thread(task);
                t.start();
                try {
                    t.join(2500L);
                } catch (InterruptedException ignored) {
                }
            } else {
                new Thread(task).start();
            }
        } catch (Exception ignored) {
        }
    }


    /** 设置倍速（MediaPlayer.setPlaybackRate 为隐藏 API，公开 API 为 PlaybackParams，仅 Android 6.0+ 可用）。 */
    private static void applyPlayerSpeed(MediaPlayer mp, float speed) {
        if (mp == null || Build.VERSION.SDK_INT < 23) {
            return;
        }
        try {
            SpeedApi23.apply(mp, speed);
        } catch (Exception ignored) {
        }
    }

    /** 独立静态类，仅在 API 23+ 才加载，避免低版本 Dalvik 提前解析 PlaybackParams。 */
    private static final class SpeedApi23 {
        static void apply(MediaPlayer mp, float speed) {
            android.media.PlaybackParams params = new android.media.PlaybackParams();
            params.setSpeed(speed);
            mp.setPlaybackParams(params);
        }
    }

    private static String formatTime(int seconds) {
        if (seconds < 0) {
            seconds = 0;
        }
        int h = seconds / 3600;
        int m = (seconds % 3600) / 60;
        int s = seconds % 60;
        if (h > 0) {
            return String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s);
        }
        return String.format(Locale.ROOT, "%02d:%02d", m, s);
    }

    // ==================== 原视频比例显示（T2.3.1） ====================

    /**
     * 记录视频原始宽高并按比例适配播放区域；同时显式设置缩放模式为「完整适配（不裁切）」。
     * 这里不依赖播放器的默认缩放行为（默认会把画面拉伸铺满整个 Surface，宽高比不同的片源看起来被放大），
     * 而是把 SurfaceView 本身缩到播放区域内与视频等比例的最大矩形并居中，剩余部分由黑色背景填充，
     * 这样无论机型默认是拉伸还是裁切，画面都严格保持原始比例完整显示。
     */
    private void applyVideoAspect(MediaPlayer mp, int width, int height) {
        if (mp != null && Build.VERSION.SDK_INT >= 16) {
            try {
                mp.setVideoScalingMode(MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT);
            } catch (Exception ignored) {
            }
        }
        if (width <= 0 || height <= 0) {
            return;
        }
        videoWidth = width;
        videoHeight = height;
        applyVideoFitLayout();
    }

    private void applyVideoFitLayout() {
        if (videoWidth <= 0 || videoHeight <= 0 || rootView == null || surfaceView == null) {
            return;
        }
        int cw = rootView.getWidth();
        int ch = rootView.getHeight();
        if (cw <= 0 || ch <= 0) {
            return;
        }
        float scale = Math.min((float) cw / (float) videoWidth, (float) ch / (float) videoHeight);
        int targetW = Math.max(1, Math.round(videoWidth * scale));
        int targetH = Math.max(1, Math.round(videoHeight * scale));
        ViewGroup.LayoutParams lp = surfaceView.getLayoutParams();
        if (!(lp instanceof FrameLayout.LayoutParams)) {
            return;
        }
        FrameLayout.LayoutParams flp = (FrameLayout.LayoutParams) lp;
        if (flp.width == targetW && flp.height == targetH && flp.gravity == Gravity.CENTER) {
            return;
        }
        flp.width = targetW;
        flp.height = targetH;
        flp.gravity = Gravity.CENTER;
        surfaceView.setLayoutParams(flp);
    }

    // ==================== 生命周期 ====================

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        surfaceReady = true;
        if (restartAfterSurface && currentRoute != null) {
            int resume = restartPosSec;
            restartAfterSurface = false;
            pendingRoute = null;
            initialStarted = true;
            startPlayback(currentRoute, resume, false);
        } else {
            maybeStartInitial();
        }
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        surfaceReady = false;
        if (player != null) {
            try {
                lastPosSec = Math.max(0, player.getCurrentPosition() / 1000);
            } catch (Exception ignored) {
            }
            if (currentRoute != null) {
                pendingRoute = currentRoute;
                initialStarted = false;
            }
            releasePlayer();
            restartAfterSurface = true;
            restartPosSec = lastPosSec;
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (watchedMs >= MIN_WATCH_MS) {
            saveProgress(true);
        }
        handler.removeCallbacks(autoHideRunnable);
        handler.removeCallbacks(digitCommitRunnable);
        pausedByLifecycle = false;
        try {
            if (player != null && player.isPlaying()) {
                player.pause();
                pausedByLifecycle = true;
                updatePlayButtonIcon();
            }
        } catch (Exception ignored) {
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        try {
            if (pausedByLifecycle && player != null && prepared && renderingStarted && !player.isPlaying()) {
                player.start();
                updatePlayButtonIcon();
            }
        } catch (Exception ignored) {
        }
        pausedByLifecycle = false;
        updateVolumeButton();
    }

    @Override
    public void onBackPressed() {
        if (panelMode != PANEL_NONE) {
            hidePanel();
            return;
        }
        if (controlsVisible) {
            hideControls(true);
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(ticker);
        handler.removeCallbacks(autoHideRunnable);
        handler.removeCallbacks(hudHideRunnable);
        handler.removeCallbacks(digitCommitRunnable);
        if (watchedMs >= MIN_WATCH_MS) {
            saveProgress(true);
        }
        releasePlayer();
        super.onDestroy();
    }
}
