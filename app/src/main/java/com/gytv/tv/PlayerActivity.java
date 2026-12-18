package com.gytv.tv;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.os.Handler;
import android.os.SystemClock;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.TextView;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * TV 端原生播放页（Java + 系统 MediaPlayer，零第三方依赖）：
 *  - 从云端记录/详情进入：自动聚合其它源并测速择优，起播最佳线路，按云端进度续播；
 *  - 支持换源，换源后重置 15 秒防呆计时，旧记录保持不变直到新源满 15 秒才覆盖。
 *  - 观看记录防呆：画面渲染后累计观看满 15 秒才首次写入；秒开秒退不写入、不丢旧记录。
 */
public class PlayerActivity extends Activity implements SurfaceHolder.Callback {

    private static final long MIN_WATCH_MS = 15000L;
    private static final long COMMIT_INTERVAL_MS = 15000L;

    private ServerClient client;
    private SurfaceView surfaceView;
    private SurfaceHolder surfaceHolder;
    private boolean surfaceReady = false;

    private MediaPlayer player;
    private boolean prepared = false;
    private boolean renderingStarted = false;

    private String source = "";
    private String id = "";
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
    private boolean routeLoaded = false;
    private boolean initialStarted = false;
    private boolean restartAfterSurface = false;
    private int restartPosSec = 0;
    private final Set<String> triedSources = new HashSet<String>();

    private long watchedMs = 0L;
    private long lastTickElapsed = 0L;
    private long lastCommitElapsed = 0L;
    private long playStartedElapsed = 0L;
    private int lastPosSec = 0;
    private int lastDurSec = 0;

    private TextView tvTitle;
    private TextView tvStatus;
    private TextView tvProgress;
    private Button btnPause;
    private Button btnSwitch;
    private Button btnBack;
    private final Handler handler = new Handler();

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            handler.postDelayed(this, 1000L);
            try {
                if (player != null && prepared) {
                    boolean playing = false;
                    try {
                        playing = player.isPlaying();
                    } catch (Exception ignored) {
                    }
                    long now = SystemClock.elapsedRealtime();
                    if (playing) {
                        if (!renderingStarted && playStartedElapsed > 0 && now - playStartedElapsed >= 1500L) {
                            markRenderingStarted();
                        }
                        if (renderingStarted) {
                            if (lastTickElapsed > 0) {
                                watchedMs += Math.min(now - lastTickElapsed, 2500L);
                            }
                            lastTickElapsed = now;
                            if (watchedMs >= MIN_WATCH_MS
                                    && (lastCommitElapsed == 0 || now - lastCommitElapsed >= COMMIT_INTERVAL_MS)) {
                                lastCommitElapsed = now;
                                saveProgress(false);
                            }
                        }
                        updateProgress();
                    } else {
                        lastTickElapsed = 0;
                    }
                }
            } catch (Exception ignored) {
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        client = new ServerClient(this);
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

        setContentView(R.layout.activity_player);
        surfaceView = (SurfaceView) findViewById(R.id.surface);
        tvTitle = (TextView) findViewById(R.id.tv_title);
        tvStatus = (TextView) findViewById(R.id.tv_status);
        tvProgress = (TextView) findViewById(R.id.tv_progress);
        btnPause = (Button) findViewById(R.id.btn_pause);
        btnSwitch = (Button) findViewById(R.id.btn_switch);
        btnBack = (Button) findViewById(R.id.btn_back);

        surfaceHolder = surfaceView.getHolder();
        surfaceHolder.addCallback(this);
        tvTitle.setText(fallbackTitle + (episodeIndex > 1 ? "  第" + episodeIndex + "集" : ""));

        btnPause.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                togglePause();
            }
        });
        btnSwitch.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showSwitchDialog();
            }
        });
        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        handler.post(ticker);
        loadRoutes();
    }

    private static String safe(String v) {
        return v == null ? "" : v;
    }

    private void loadRoutes() {
        tvStatus.setText("正在优选播放线路…");
        final int probeTimeoutMs = AppSettings.probeTimeoutMs(this);
        RouteFinder.find(client, source, id, fallbackTitle, fallbackYear, episodeIndex, searchTitle,
                probeTimeoutMs, new RouteFinder.Callback() {
                    @Override
                    public void onProgress(String message) {
                        tvStatus.setText(message);
                    }

                    @Override
                    public void onDone(RouteFinder.Result result) {
                        if (isFinishing()) {
                            return;
                        }
                        if (result.error != null && result.error.length() > 0) {
                            tvStatus.setText("加载失败：" + result.error);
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
                        tvTitle.setText(detailTitle + (episodeIndex > 1 ? "  第" + episodeIndex + "集" : ""));
                        if (result.best == null) {
                            tvStatus.setText("没有找到可用播放线路");
                            return;
                        }
                        tvStatus.setText("已优选线路：" + result.best.label());
                        maybeStartInitial(result.best);
                    }
                });
    }

    private void maybeStartInitial(RouteFinder.Route best) {
        if (initialStarted || !surfaceReady || best == null) {
            return;
        }
        initialStarted = true;
        startPlayback(best, initialPlayTime, true);
    }

    private void resetGate() {
        watchedMs = 0L;
        lastTickElapsed = 0L;
        lastCommitElapsed = 0L;
        playStartedElapsed = 0L;
        renderingStarted = false;
        prepared = false;
        lastPosSec = 0;
        lastDurSec = 0;
    }

    private void releasePlayer() {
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

    private void startPlayback(final RouteFinder.Route route, final int startPosSec, boolean initial) {
        if (route == null) {
            return;
        }
        String url = route.playbackUrl;
        if (url == null || url.length() == 0) {
            url = route.episodeUrl;
        }
        if (url == null || url.length() == 0) {
            tvStatus.setText("该线路没有可用播放地址");
            return;
        }
        // 切换源：重置防呆计时（旧记录保留在服务端，直到新源看满 15 秒才覆盖）
        releasePlayer();
        resetGate();
        currentRoute = route;
        restartAfterSurface = false;
        triedSources.add(route.source == null ? "" : route.source);
        tvStatus.setText("加载中：" + route.label());
        if (!surfaceReady || surfaceHolder == null) {
            restartAfterSurface = true;
            restartPosSec = startPosSec;
            return;
        }
        try {
            final MediaPlayer mp = new MediaPlayer();
            player = mp;
            mp.setAudioStreamType(AudioManager.STREAM_MUSIC);
            mp.setDisplay(surfaceHolder);
            mp.setDataSource(url);
            mp.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override
                public void onPrepared(MediaPlayer m) {
                    if (m != player) {
                        return;
                    }
                    prepared = true;
                    try {
                        int dur = m.getDuration();
                        if (startPosSec > 0 && dur > 0 && startPosSec * 1000 < dur - 3000) {
                            m.seekTo(startPosSec * 1000);
                        }
                    } catch (Exception ignored) {
                    }
                    try {
                        m.start();
                    } catch (Exception e) {
                        tvStatus.setText("起播失败：" + e.getMessage());
                        return;
                    }
                    playStartedElapsed = SystemClock.elapsedRealtime();
                    renderingStarted = false;
                    watchedMs = 0L;
                    lastTickElapsed = 0L;
                    lastCommitElapsed = 0L;
                    tvStatus.setText("缓冲画面中：" + route.label() + "（画面出现并观看满15秒才写入记录）");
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
                    tvStatus.setText("播放结束");
                }
            });
            mp.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override
                public boolean onError(MediaPlayer m, int what, int extra) {
                    if (m != player) {
                        return true;
                    }
                    releasePlayer();
                    tvStatus.setText("当前线路播放失败（" + what + "），尝试备用线路…");
                    handler.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            tryNextRoute();
                        }
                    }, AppSettings.failoverDelayMs(PlayerActivity.this));
                    return true;
                }
            });
            mp.prepareAsync();
        } catch (Exception e) {
            tvStatus.setText("播放初始化失败：" + (e.getMessage() == null ? "未知错误" : e.getMessage()));
            handler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    tryNextRoute();
                }
            }, AppSettings.failoverDelayMs(this));
        }
    }

    private void markRenderingStarted() {
        if (renderingStarted) {
            return;
        }
        renderingStarted = true;
        watchedMs = 0L;
        lastTickElapsed = SystemClock.elapsedRealtime();
        lastCommitElapsed = 0L;
        tvStatus.setText("播放中：" + (currentRoute == null ? "" : currentRoute.label()));
    }

    private void tryNextRoute() {
        if (routes.isEmpty()) {
            return;
        }
        for (RouteFinder.Route r : routes) {
            if (r == currentRoute || triedSources.contains(r.source == null ? "" : r.source)) {
                continue;
            }
            String url = (r.playbackUrl != null && r.playbackUrl.length() > 0) ? r.playbackUrl : r.episodeUrl;
            if (url != null && url.length() > 0) {
                startPlayback(r, lastPosSec, false);
                return;
            }
        }
        tvStatus.setText("所有线路均不可用，请返回重试");
    }

    private void togglePause() {
        if (player == null || !prepared) {
            return;
        }
        try {
            if (player.isPlaying()) {
                player.pause();
                btnPause.setText("继续");
                lastTickElapsed = 0L;
            } else {
                player.start();
                btnPause.setText("暂停");
            }
        } catch (Exception ignored) {
        }
    }

    private void showSwitchDialog() {
        if (routes.isEmpty()) {
            tvStatus.setText("线路列表尚未加载完成");
            return;
        }
        final String[] labels = new String[routes.size()];
        for (int i = 0; i < routes.size(); i++) {
            RouteFinder.Route r = routes.get(i);
            labels[i] = (r == currentRoute ? "● " : "○ ") + r.label();
        }
        new AlertDialog.Builder(this)
                .setTitle("换源（新源观看满15秒后覆盖旧观看记录）")
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        RouteFinder.Route chosen = routes.get(which);
                        startPlayback(chosen, lastPosSec, false);
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void updateProgress() {
        if (player == null) {
            return;
        }
        try {
            lastPosSec = Math.max(0, player.getCurrentPosition() / 1000);
            lastDurSec = Math.max(0, player.getDuration() / 1000);
        } catch (Exception ignored) {
        }
        StringBuilder sb = new StringBuilder();
        sb.append(formatTime(lastPosSec)).append(" / ").append(formatTime(lastDurSec));
        sb.append("  ·  已观看 ").append(watchedMs / 1000).append("s");
        if (watchedMs < MIN_WATCH_MS) {
            sb.append("（满15秒后写入观看记录，秒退不丢旧记录）");
        }
        tvProgress.setText(sb.toString());
    }

    private void saveProgress(boolean blocking) {
        if (watchedMs < MIN_WATCH_MS) {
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

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        surfaceReady = true;
        if (restartAfterSurface && currentRoute != null) {
            int resume = restartPosSec;
            restartAfterSurface = false;
            startPlayback(currentRoute, resume, false);
        } else if (routeLoaded && !initialStarted && !routes.isEmpty()) {
            maybeStartInitial(routes.get(0));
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
        try {
            if (player != null && player.isPlaying()) {
                player.pause();
                btnPause.setText("继续");
            }
        } catch (Exception ignored) {
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        try {
            if (player != null && prepared && renderingStarted && !player.isPlaying()) {
                player.start();
                btnPause.setText("暂停");
            }
        } catch (Exception ignored) {
        }
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(ticker);
        if (watchedMs >= MIN_WATCH_MS) {
            saveProgress(true);
        }
        releasePlayer();
        super.onDestroy();
    }
}
