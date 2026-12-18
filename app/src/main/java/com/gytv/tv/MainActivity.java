package com.gytv.tv;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * GYTV Android TV 客户端 v1.2.0
 *  - 首页：最近观看 + 热门电影 / 热门剧集 / 热门综艺 / 新番放送（/api/home）
 *  - 右上角：设置（缓冲模式、海报缓存上限/清理、重新登录、检查更新）与用户管理（点击切换 / 长按删除 / 添加）
 *  - 海报本地缓存（PosterCache，容量上限自动淘汰最旧海报），最近观看海报自动预取
 *  - 启动自动检查远程更新（/api/ota/check），以后全部通过服务器 OTA 推送
 */
public class MainActivity extends Activity {

    private ServerClient client;
    private View setupPanel;
    private View mainPanel;
    private EditText etServer;
    private EditText etUsername;
    private EditText etPassword;
    private TextView tvSetupMessage;
    private TextView tvVersion;
    private TextView tvAccount;
    private TextView tvCacheInfo;
    private TextView tvStatus;
    private LinearLayout llRecords;
    private LinearLayout llMovies;
    private LinearLayout llTv;
    private LinearLayout llVariety;
    private LinearLayout llBangumi;

    private final List<HistoryRecord> records = new ArrayList<HistoryRecord>();
    private HomeFeed.Page homePage;
    private boolean otaChecked = false;
    private boolean loadingRecords = false;
    private boolean loadingHome = false;
    private final Handler main = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        client = new ServerClient(this);
        setContentView(R.layout.activity_main);

        setupPanel = findViewById(R.id.setup_panel);
        mainPanel = findViewById(R.id.main_panel);
        etServer = (EditText) findViewById(R.id.et_server);
        etUsername = (EditText) findViewById(R.id.et_username);
        etPassword = (EditText) findViewById(R.id.et_password);
        tvSetupMessage = (TextView) findViewById(R.id.tv_setup_message);
        tvVersion = (TextView) findViewById(R.id.tv_version);
        tvAccount = (TextView) findViewById(R.id.tv_account);
        tvCacheInfo = (TextView) findViewById(R.id.tv_cache_info);
        tvStatus = (TextView) findViewById(R.id.tv_status);
        llRecords = (LinearLayout) findViewById(R.id.ll_records);
        llMovies = (LinearLayout) findViewById(R.id.ll_movies);
        llTv = (LinearLayout) findViewById(R.id.ll_tv);
        llVariety = (LinearLayout) findViewById(R.id.ll_variety);
        llBangumi = (LinearLayout) findViewById(R.id.ll_bangumi);

        tvVersion.setText("Android TV 客户端 v" + ServerClient.versionName(this));

        String savedServer = client.getBaseUrl();
        etServer.setText(savedServer.length() > 0 ? savedServer : "http://192.168.1.100:3030");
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
        findViewById(R.id.btn_update).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                checkUpdate(true);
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
                showUsersDialog();
            }
        });

        PosterCache.trim(this, AppSettings.posterCacheMaxBytes(this));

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
        OtaUpdater.retryPendingInstall(this);
        if (client.hasSession() && mainPanel.getVisibility() == View.VISIBLE) {
            refreshAll(true);
        }
        if (!otaChecked) {
            checkUpdate(false);
            otaChecked = true;
        }
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void showSetup(String message) {
        setupPanel.setVisibility(View.VISIBLE);
        mainPanel.setVisibility(View.GONE);
        tvSetupMessage.setText(message);
        etServer.setText(client.getBaseUrl());
        etUsername.setText(client.getSavedUsername().length() > 0 ? client.getSavedUsername() : etUsername.getText().toString());
        etPassword.setText("");
        etServer.requestFocus();
        if (tvVersion != null) {
            tvVersion.setText("Android TV 客户端 v" + ServerClient.versionName(this));
        }
    }

    private void showMain() {
        setupPanel.setVisibility(View.GONE);
        mainPanel.setVisibility(View.VISIBLE);
        tvAccount.setText("服务器：" + client.getBaseUrl() + "  ·  账号：" + client.getSavedUsername());
        updateCacheInfo();
    }

    private void updateCacheInfo() {
        long bytes = PosterCache.totalBytes(this);
        int count = PosterCache.count(this);
        tvCacheInfo.setText("海报缓存 " + PosterCache.formatSize(bytes) + " / " + count + " 张（上限 "
                + AppSettings.posterCacheMb(this) + " MB）");
    }

    private void doLogin() {
        final String server = ServerClient.normalizeBaseUrl(etServer.getText().toString());
        final String username = etUsername.getText().toString().trim();
        final String password = etPassword.getText().toString();
        if (server.length() == 0) {
            tvSetupMessage.setText("请填写服务器地址");
            return;
        }
        if (password.length() == 0) {
            tvSetupMessage.setText("请填写密码");
            return;
        }
        client.configure(server, username);
        tvSetupMessage.setText("正在登录 " + server + " …");
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    client.login(username, password);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            showMain();
                            refreshAll(false);
                            checkUpdate(false);
                            otaChecked = true;
                        }
                    });
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            tvSetupMessage.setText("登录失败：" + (e.getMessage() == null ? "网络错误" : e.getMessage()));
                        }
                    });
                }
            }
        }).start();
    }

    private void refreshAll(final boolean silent) {
        loadRecords(silent);
        loadHome(silent);
        updateCacheInfo();
    }

    private void handleAuthExpired(Exception e) {
        if (e instanceof ServerClient.ApiException && ((ServerClient.ApiException) e).code == 401) {
            client.clearSession();
            showSetup("登录已过期，请重新登录");
            return;
        }
    }

    // ==================== 最近观看 ====================

    private void loadRecords(final boolean silent) {
        if (!client.hasSession() || loadingRecords) {
            return;
        }
        loadingRecords = true;
        if (!silent) {
            tvStatus.setText("正在加载云端观看记录…");
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final JSONObject root = client.getJson("/api/playrecords");
                    final List<HistoryRecord> parsed = HistoryRecord.parseAll(root);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            loadingRecords = false;
                            records.clear();
                            records.addAll(parsed);
                            renderRecords();
                            prefetchRecordPosters();
                            updateCacheInfo();
                            updateStatus();
                        }
                    });
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            loadingRecords = false;
                            handleAuthExpired(e);
                            if (!silent) {
                                tvStatus.setText("加载观看记录失败：" + (e.getMessage() == null ? "网络错误" : e.getMessage()));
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
            if (r.cover != null && r.cover.length() > 0) {
                urls.add(r.cover);
            }
        }
        if (!urls.isEmpty()) {
            PosterCache.prefetchRecent(getApplicationContext(), client, urls, 16);
        }
    }

    private void renderRecords() {
        llRecords.removeAllViews();
        if (records.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("云端暂无观看记录，可按「搜索」找片");
            empty.setTextColor(0xFF8A94A6);
            empty.setTextSize(16);
            empty.setPadding(dp(6), dp(16), dp(6), dp(16));
            llRecords.addView(empty);
            return;
        }
        int max = Math.min(records.size(), 24);
        for (int i = 0; i < max; i++) {
            final HistoryRecord r = records.get(i);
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
            View card = createPosterCard(llRecords, r.title, meta.toString(), r.cover, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    openRecord(r);
                }
            });
            llRecords.addView(card);
        }
    }

    // ==================== 首页热门 ====================

    private void loadHome(final boolean silent) {
        if (!client.hasSession() || loadingHome) {
            return;
        }
        loadingHome = true;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final HomeFeed.Page page = HomeFeed.fetch(client, 20);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            loadingHome = false;
                            homePage = page;
                            renderHome();
                            updateStatus();
                        }
                    });
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            loadingHome = false;
                            handleAuthExpired(e);
                            if (!silent) {
                                tvStatus.setText("加载首页热门失败：" + (e.getMessage() == null ? "网络错误" : e.getMessage()));
                            }
                        }
                    });
                }
            }
        }).start();
    }

    private void renderHome() {
        if (homePage == null) {
            return;
        }
        fillSection(llMovies, homePage.hotMovies);
        fillSection(llTv, homePage.hotTvShows);
        fillSection(llVariety, homePage.hotVarietyShows);
        fillSection(llBangumi, homePage.bangumiToday);
    }

    private void fillSection(final LinearLayout container, final List<HomeFeed.Item> items) {
        container.removeAllViews();
        if (items == null || items.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("暂无数据");
            empty.setTextColor(0xFF8A94A6);
            empty.setTextSize(15);
            empty.setPadding(dp(6), dp(12), dp(6), dp(12));
            container.addView(empty);
            return;
        }
        for (int i = 0; i < items.size(); i++) {
            final HomeFeed.Item item = items.get(i);
            StringBuilder meta = new StringBuilder();
            if (item.rate != null && item.rate.length() > 0) {
                meta.append("★ ").append(item.rate);
            }
            if (item.year != null && item.year.length() > 0) {
                if (meta.length() > 0) {
                    meta.append(" · ");
                }
                meta.append(item.year);
            }
            View card = createPosterCard(container, item.title, meta.toString(), item.bestPoster(),
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            openProgram(item);
                        }
                    });
            container.addView(card);
        }
    }

    private View createPosterCard(final LinearLayout parent, String title, String meta, String posterUrl,
                                  View.OnClickListener listener) {
        View card = LayoutInflater.from(this).inflate(R.layout.item_poster, parent, false);
        TextView tvTitle = (TextView) card.findViewById(R.id.tv_poster_title);
        TextView tvMeta = (TextView) card.findViewById(R.id.tv_poster_meta);
        ImageView ivPoster = (ImageView) card.findViewById(R.id.iv_poster);
        tvTitle.setText(title == null ? "" : title);
        tvMeta.setText(meta == null ? "" : meta);
        ImageLoader.load(this, client, posterUrl, ivPoster, dp(112), dp(158));
        card.setOnClickListener(listener);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = dp(8);
        lp.bottomMargin = dp(6);
        card.setLayoutParams(lp);
        return card;
    }

    private void updateStatus() {
        StringBuilder sb = new StringBuilder();
        sb.append("云端观看记录 ").append(records.size()).append(" 条（同一内容仅保留一条，切换源满 15 秒自动覆盖）");
        if (homePage != null) {
            sb.append("  ·  首页热门已更新");
            if (homePage.cached) {
                sb.append("（服务端缓存）");
            }
        }
        tvStatus.setText(sb.toString());
    }

    private void openProgram(HomeFeed.Item item) {
        Intent intent = new Intent(this, DetailActivity.class);
        intent.putExtra("title", item.title);
        intent.putExtra("year", item.year);
        intent.putExtra("douban_id", item.fromDouban ? item.id : "");
        intent.putExtra("poster", item.bestPoster());
        startActivity(intent);
    }

    // ==================== 设置 ====================

    private void showSettingsDialog() {
        final String bufferLabel = AppSettings.bufferModeLabel(AppSettings.bufferMode(this));
        final String[] items = new String[] {
                "缓冲模式：" + bufferLabel,
                "海报缓存上限：" + AppSettings.posterCacheMb(this) + " MB（当前占用 "
                        + PosterCache.formatSize(PosterCache.totalBytes(this)) + " / " + PosterCache.count(this) + " 张）",
                "清理海报缓存",
                "修改服务器地址 / 重新登录",
                "检查更新"
        };
        new AlertDialog.Builder(this)
                .setTitle("设置")
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which == 0) {
                            showBufferModeDialog();
                        } else if (which == 1) {
                            showCacheLimitDialog();
                        } else if (which == 2) {
                            confirmClearCache();
                        } else if (which == 3) {
                            showSetup("修改服务器地址或重新登录");
                        } else if (which == 4) {
                            checkUpdate(true);
                        }
                    }
                })
                .setNegativeButton("关闭", null)
                .show();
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
                        updateCacheInfo();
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
                        updateCacheInfo();
                        Toast.makeText(MainActivity.this, "海报缓存已清空", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    // ==================== 用户管理 ====================

    private void showUsersDialog() {
        tvStatus.setText("正在读取用户列表…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final UserAdmin.Snapshot snapshot = UserAdmin.fetch(client);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            displayUsersDialog(snapshot);
                        }
                    });
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            handleAuthExpired(e);
                            Toast.makeText(MainActivity.this, "读取用户列表失败：" + (e.getMessage() == null ? "网络错误" : e.getMessage()), Toast.LENGTH_LONG).show();
                        }
                    });
                }
            }
        }).start();
    }

    private void displayUsersDialog(final UserAdmin.Snapshot snapshot) {
        final List<UserAdmin.User> users = snapshot.users;
        ListView lv = new ListView(this);
        lv.setAdapter(new UserAdapter(users));
        lv.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (position < 0 || position >= users.size()) {
                    return;
                }
                switchToUser(users.get(position));
            }
        });
        lv.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                if (position < 0 || position >= users.size()) {
                    return true;
                }
                confirmDeleteUser(users.get(position));
                return true;
            }
        });
        new AlertDialog.Builder(this)
                .setTitle("用户管理（点击切换账号 · 长按用户删除）")
                .setView(lv)
                .setPositiveButton("添加用户", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        showAddUserDialog();
                    }
                })
                .setNegativeButton("关闭", null)
                .show();
    }

    private class UserAdapter extends BaseAdapter {
        private final List<UserAdmin.User> list;

        UserAdapter(List<UserAdmin.User> list) {
            this.list = list;
        }

        @Override
        public int getCount() {
            return list.size();
        }

        @Override
        public Object getItem(int position) {
            return list.get(position);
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
                tv = new TextView(MainActivity.this);
                tv.setBackgroundResource(R.drawable.card_bg);
                tv.setFocusable(true);
                tv.setFocusableInTouchMode(true);
                tv.setPadding(dp(18), dp(14), dp(18), dp(14));
                tv.setTextSize(18);
                tv.setTextColor(0xFFFFFFFF);
            }
            tv.setText(list.get(position).label());
            return tv;
        }
    }

    private void switchToUser(final UserAdmin.User user) {
        if (user.isCurrent) {
            Toast.makeText(this, "当前已是用户 " + user.username, Toast.LENGTH_SHORT).show();
            return;
        }
        final EditText et = new EditText(this);
        et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        et.setHint("输入 " + user.username + " 的密码");
        et.setSingleLine(true);
        new AlertDialog.Builder(this)
                .setTitle("切换到用户 " + user.username)
                .setView(et)
                .setPositiveButton("登录切换", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        final String password = et.getText().toString();
                        if (password.length() == 0) {
                            Toast.makeText(MainActivity.this, "请输入密码", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        doSwitchUser(user.username, password);
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void doSwitchUser(final String targetUsername, final String password) {
        final String oldUsername = client.getSavedUsername();
        client.configure(client.getBaseUrl(), targetUsername);
        tvStatus.setText("正在切换到用户 " + targetUsername + " …");
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    client.login(targetUsername, password);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            showMain();
                            refreshAll(true);
                            Toast.makeText(MainActivity.this, "已切换到用户 " + targetUsername, Toast.LENGTH_SHORT).show();
                        }
                    });
                } catch (final Exception e) {
                    client.configure(client.getBaseUrl(), oldUsername);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            Toast.makeText(MainActivity.this, "切换失败：" + (e.getMessage() == null ? "网络错误" : e.getMessage()), Toast.LENGTH_LONG).show();
                        }
                    });
                }
            }
        }).start();
    }

    private void confirmDeleteUser(final UserAdmin.User user) {
        if (user.isCurrent) {
            Toast.makeText(this, "不能删除当前登录用户，请先切换到其它账号", Toast.LENGTH_LONG).show();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("删除用户")
                .setMessage("确定删除用户「" + user.username + "」吗？该操作不可恢复。")
                .setPositiveButton("删除", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        doDeleteUser(user.username);
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void doDeleteUser(final String username) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    UserAdmin.deleteUser(client, username);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            Toast.makeText(MainActivity.this, "已删除用户 " + username, Toast.LENGTH_SHORT).show();
                            showUsersDialog();
                        }
                    });
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            Toast.makeText(MainActivity.this, "删除失败：" + UserAdmin.friendlyError(e, "操作失败"), Toast.LENGTH_LONG).show();
                        }
                    });
                }
            }
        }).start();
    }

    private void showAddUserDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(24), dp(12), dp(24), dp(4));
        final EditText etName = new EditText(this);
        etName.setHint("新用户名");
        etName.setSingleLine(true);
        final EditText etPwd = new EditText(this);
        etPwd.setHint("新用户密码");
        etPwd.setSingleLine(true);
        etPwd.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        box.addView(etName);
        box.addView(etPwd);
        new AlertDialog.Builder(this)
                .setTitle("添加用户（仅站长/管理员可用）")
                .setView(box)
                .setPositiveButton("创建", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        final String name = etName.getText().toString().trim();
                        final String pwd = etPwd.getText().toString();
                        if (name.length() == 0 || pwd.length() == 0) {
                            Toast.makeText(MainActivity.this, "请填写用户名和密码", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        new Thread(new Runnable() {
                            @Override
                            public void run() {
                                try {
                                    UserAdmin.addUser(client, name, pwd);
                                    runOnUiThread(new Runnable() {
                                        @Override
                                        public void run() {
                                            Toast.makeText(MainActivity.this, "已添加用户 " + name, Toast.LENGTH_SHORT).show();
                                            showUsersDialog();
                                        }
                                    });
                                } catch (final Exception e) {
                                    runOnUiThread(new Runnable() {
                                        @Override
                                        public void run() {
                                            Toast.makeText(MainActivity.this, "添加失败：" + UserAdmin.friendlyError(e, "操作失败"), Toast.LENGTH_LONG).show();
                                        }
                                    });
                                }
                            }
                        }).start();
                    }
                })
                .setNegativeButton("取消", null)
                .show();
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
                                            : "当前已是最新版本 v" + latestVersion,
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
        startActivity(intent);
    }
}
