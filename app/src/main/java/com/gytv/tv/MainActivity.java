package com.gytv.tv;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import org.json.JSONObject;

/**
 * GYTV Android TV 客户端入口骨架（兼容 Android 4.0 ~ 最新 Android TV）。
 *
 * 当前里程碑：验证与服务器的连通性，并调用 /api/ota/check 检查 TV 端远程更新。
 * 后续播放页、搜索页等均在 GYTV-TV 仓库内独立迭代，与手机端零共享。
 */
public class MainActivity extends Activity {

    private static final String PREFS = "gytv_tv_prefs";
    private static final String KEY_SERVER = "server_url";

    private EditText serverInput;
    private TextView statusView;
    private String currentVersion;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        currentVersion = readVersionName();

        serverInput = (EditText) findViewById(R.id.et_server);
        statusView = (TextView) findViewById(R.id.tv_status);
        TextView versionView = (TextView) findViewById(R.id.tv_version);
        Button connectButton = (Button) findViewById(R.id.btn_connect);
        Button updateButton = (Button) findViewById(R.id.btn_update);

        versionView.setText("Android TV 客户端  v" + currentVersion);

        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        serverInput.setText(prefs.getString(KEY_SERVER, "http://192.168.1.100:3030"));

        connectButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                connectToServer();
            }
        });

        updateButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                checkUpdate();
            }
        });
    }

    private String readVersionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "1.0.0";
        }
    }

    private String serverUrl() {
        return ServerClient.normalizeBaseUrl(serverInput.getText().toString());
    }

    private void rememberServer(String url) {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(KEY_SERVER, url).commit();
    }

    private void connectToServer() {
        final String baseUrl = serverUrl();
        if (baseUrl.length() == 0) {
            statusView.setText("请先填写服务器地址");
            return;
        }
        rememberServer(baseUrl);
        statusView.setText("正在连接 " + baseUrl + " ...");
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final JSONObject info = ServerClient.getJson(baseUrl, "/api");
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            statusView.setText(
                                    "服务器: " + info.optString("siteName", "-") + "\n" +
                                    "服务端版本: " + info.optString("version", "-") + "\n" +
                                    "状态: " + info.optString("status", "-") + "\n" +
                                    "当前账号: " + info.optString("user", "guest"));
                        }
                    });
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            statusView.setText("连接失败: " + e.getMessage());
                        }
                    });
                }
            }
        }).start();
    }

    private void checkUpdate() {
        final String baseUrl = serverUrl();
        if (baseUrl.length() == 0) {
            statusView.setText("请先填写服务器地址");
            return;
        }
        rememberServer(baseUrl);
        statusView.setText("正在检查 TV 端更新 ...");
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    JSONObject result = ServerClient.getJson(baseUrl,
                            "/api/ota/check?platform=tv&current=" + currentVersion);
                    if (!result.optBoolean("ok", false)) {
                        throw new IllegalStateException(result.optJSONObject("error") != null
                                ? result.optJSONObject("error").optString("message", "请求失败")
                                : "请求失败");
                    }
                    final String latest = result.optString("latestVersion", "");
                    final boolean hasUpdate = result.optBoolean("updateAvailable", false);
                    final StringBuilder message = new StringBuilder();
                    if (latest.length() == 0) {
                        message.append("服务器上还没有可用的 TV 端安装包");
                    } else if (hasUpdate) {
                        message.append("发现新版本 v").append(latest).append("，可在电视端下载安装");
                    } else {
                        message.append("当前已是最新版本 v").append(latest);
                    }
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            statusView.setText(message.toString());
                        }
                    });
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            statusView.setText("检查更新失败: " + e.getMessage());
                        }
                    });
                }
            }
        }).start();
    }
}
