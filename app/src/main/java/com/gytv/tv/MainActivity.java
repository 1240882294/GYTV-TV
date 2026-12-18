package com.gytv.tv;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * GYTV Android TV 客户端 v1.1.0
 * - 原生登录 + 云端最近观看记录（/api/playrecords）
 * - 启动自动检查远程更新（/api/ota/check），以后全部通过服务器 OTA 推送
 * - 点击记录进入原生播放页，从云端进度起步并自动择优线路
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
    private TextView tvStatus;
    private ListView lvRecords;

    private final List<HistoryRecord> records = new ArrayList<HistoryRecord>();
    private RecordAdapter adapter;
    private boolean otaChecked = false;
    private boolean loading = false;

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
        tvStatus = (TextView) findViewById(R.id.tv_status);
        lvRecords = (ListView) findViewById(R.id.lv_records);

        tvVersion.setText("Android TV 客户端 v" + ServerClient.versionName(this));
        adapter = new RecordAdapter();
        lvRecords.setAdapter(adapter);
        lvRecords.setOnItemClickListener(new android.widget.AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(android.widget.AdapterView<?> parent, View view, int position, long id) {
                if (position < 0 || position >= records.size()) {
                    return;
                }
                openRecord(records.get(position));
            }
        });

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
                loadRecords(false);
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
                showSetup("修改服务器地址或重新登录");
            }
        });

        if (client.hasSession()) {
            showMain();
            loadRecords(true);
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
            loadRecords(true);
        }
        if (!otaChecked) {
            checkUpdate(false);
            otaChecked = true;
        }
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
        lvRecords.requestFocus();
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
                            loadRecords(false);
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

    private void loadRecords(final boolean silent) {
        if (!client.hasSession() || loading) {
            return;
        }
        loading = true;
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
                            loading = false;
                            records.clear();
                            records.addAll(parsed);
                            adapter.notifyDataSetChanged();
                            tvStatus.setText(records.isEmpty()
                                    ? "云端暂无观看记录，可按「搜索」找片"
                                    : "共 " + records.size() + " 条云端观看记录（同一内容只保留一条，切换源自动覆盖）");
                        }
                    });
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            loading = false;
                            if (e instanceof ServerClient.ApiException && ((ServerClient.ApiException) e).code == 401) {
                                client.clearSession();
                                showSetup("登录已过期，请重新登录");
                            } else if (!silent) {
                                tvStatus.setText("加载失败：" + (e.getMessage() == null ? "网络错误" : e.getMessage()));
                            }
                        }
                    });
                }
            }
        }).start();
    }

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

    private class RecordAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return records.size();
        }

        @Override
        public Object getItem(int position) {
            return records.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View v = convertView;
            if (v == null) {
                v = LayoutInflater.from(MainActivity.this).inflate(R.layout.item_record, parent, false);
            }
            HistoryRecord r = records.get(position);
            TextView title = (TextView) v.findViewById(R.id.tv_item_title);
            TextView meta = (TextView) v.findViewById(R.id.tv_item_meta);
            title.setText(r.title);
            StringBuilder sb = new StringBuilder();
            sb.append("第 ").append(r.index).append(" 集");
            if (r.totalEpisodes > 1) {
                sb.append(" / 共 ").append(r.totalEpisodes).append(" 集");
            }
            if (r.totalTime > 0) {
                sb.append("  ·  进度 ").append(formatTime(r.playTime)).append(" / ").append(formatTime(r.totalTime));
                int percent = (int) Math.min(100, r.playTime * 100 / Math.max(1, r.totalTime));
                sb.append(" (").append(percent).append("%)");
            }
            sb.append("  ·  ").append(r.sourceName);
            if (r.year != null && r.year.length() > 0 && !"unknown".equals(r.year)) {
                sb.append("  ·  ").append(r.year);
            }
            meta.setText(sb.toString());
            return v;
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
}
