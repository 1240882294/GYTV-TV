package com.gytv.tv;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.util.Locale;

/**
 * TV 端远程更新（OTA）：客户端只访问本机服务器的 /api/ota/*，
 * 由服务器代理拉取 GitHub Release 安装包再分发给电视端。
 */
final class OtaUpdater {

    static final String PLATFORM = "tv";

    static final class UpdateInfo {
        String version;
        String tag;
        String notes;
        String assetName;
        String downloadPath;
        long assetSize;
    }

    interface CheckCallback {
        void onResult(UpdateInfo info, String latestVersion);

        void onError(String message);
    }

    private static File pendingApk;

    static void check(final ServerClient client, final String currentVersion, final CheckCallback callback) {
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    long startAt = System.currentTimeMillis();
                    JSONObject j = client.getJson(
                            "/api/ota/check?platform=" + PLATFORM + "&current=" + ServerClient.enc(currentVersion));
                    AppLog.i("Update", "检查更新完成 current=" + currentVersion + " latest="
                            + j.optString("latestVersion", "") + " "
                            + (System.currentTimeMillis() - startAt) + "ms");
                    if (!j.optBoolean("ok", false)) {
                        throw new IllegalStateException(extractMessage(j, "检查更新失败"));
                    }
                    final String latest = j.isNull("latestVersion") ? "" : j.optString("latestVersion", "");
                    // 平台硬隔离：TV 端只接受 T 开头的版本号，其他前缀（V 手机端 / 历史 v）一律拒绝
                    if (latest.length() > 0 && !latest.startsWith("T")) {
                        throw new IllegalStateException("平台校验失败：服务端返回的版本 " + latest + " 不是 TV 端版本（须以 T 开头），已拒绝更新");
                    }
                    UpdateInfo info = null;
                    JSONObject release = j.optJSONObject("release");
                    if (j.optBoolean("updateAvailable", false) && release != null) {
                        String tag = release.optString("tag", "");
                        String version = release.optString("version", latest);
                        if (!tag.startsWith("T") || !version.startsWith("T")) {
                            throw new IllegalStateException("平台校验失败：发布版本 " + tag + " 不是 TV 端版本（须以 T 开头），已拒绝更新");
                        }
                        JSONArray assets = release.optJSONArray("assets");
                        JSONObject chosen = null;
                        // 只接受与 tag 精确对应的 gytv-tv-<T版本>.apk，不再回退到第一个资产，杜绝错装手机端包
                        String expectedAsset = "gytv-tv-" + tag + ".apk";
                        if (assets != null) {
                            for (int i = 0; i < assets.length(); i++) {
                                JSONObject a = assets.optJSONObject(i);
                                if (a == null) {
                                    continue;
                                }
                                if (expectedAsset.equals(a.optString("name", ""))) {
                                    chosen = a;
                                    break;
                                }
                            }
                        }
                        if (chosen == null) {
                            throw new IllegalStateException("平台校验失败：版本 " + tag + " 缺少 TV 端安装包（应为 " + expectedAsset + "），已拒绝更新");
                        }
                        info = new UpdateInfo();
                        info.version = version;
                        info.tag = tag;
                        info.notes = release.optString("notes", "");
                        info.assetName = chosen.optString("name", "");
                        info.downloadPath = chosen.optString("downloadPath", "");
                        info.assetSize = chosen.optLong("size", 0L);
                        if (info.downloadPath.length() == 0) {
                            info.downloadPath = chosen.optString("downloadUrl", "");
                        }
                    }
                    final UpdateInfo finalInfo = info;
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            callback.onResult(finalInfo, latest);
                        }
                    });
                } catch (final Exception e) {
                    AppLog.w("Update", "检查更新失败: " + ServerClient.describeError(e, "网络错误"));
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            callback.onError(e.getMessage() == null ? "检查更新失败" : e.getMessage());
                        }
                    });
                }
            }
        }).start();
    }

    private static String extractMessage(JSONObject j, String fallback) {
        JSONObject err = j.optJSONObject("error");
        if (err != null) {
            return err.optString("message", fallback);
        }
        return j.optString("error", fallback);
    }

    static void showUpdateDialog(final Activity activity, final ServerClient client, final UpdateInfo info) {
        StringBuilder msg = new StringBuilder();
        msg.append("当前版本：").append(ServerClient.versionName(activity)).append("\n");
        msg.append("最新版本：").append(info.version).append("\n");
        if (info.assetSize > 0) {
            msg.append("安装包大小：").append(formatSize(info.assetSize)).append("\n");
        }
        if (info.notes != null && info.notes.trim().length() > 0) {
            String notes = info.notes.trim();
            if (notes.length() > 600) {
                notes = notes.substring(0, 600) + "…";
            }
            msg.append("\n").append(notes);
        }
        new AlertDialog.Builder(activity)
                .setTitle("发现新版本 " + info.version)
                .setMessage(msg.toString())
                .setPositiveButton("立即更新", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        downloadAndInstall(activity, client, info);
                    }
                })
                .setNegativeButton("稍后", null)
                .show();
    }

    private static String formatSize(long bytes) {
        if (bytes <= 0) {
            return "未知";
        }
        return String.format(Locale.ROOT, "%.2f MB", bytes / 1024.0 / 1024.0);
    }

    static void downloadAndInstall(final Activity activity, final ServerClient client, final UpdateInfo info) {
        if (info.downloadPath == null || info.downloadPath.length() == 0 || info.assetName == null
                || info.assetName.length() == 0) {
            Toast.makeText(activity, "该版本没有可用的 TV 安装包", Toast.LENGTH_LONG).show();
            return;
        }
        final ProgressDialog dialog = new ProgressDialog(activity);
        dialog.setTitle("正在下载 " + info.version);
        dialog.setMessage("通过本机服务器拉取安装包…");
        dialog.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);
        dialog.setMax(100);
        dialog.setCancelable(false);
        dialog.show();
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    File dir = new File(activity.getFilesDir(), "ota");
                    if (!dir.exists()) {
                        dir.mkdirs();
                    }
                    final File out = new File(dir, info.assetName);
                    if (out.exists() && (info.assetSize <= 0 || out.length() == info.assetSize)) {
                        main.post(new Runnable() {
                            @Override
                            public void run() {
                                dialog.dismiss();
                                installApk(activity, out);
                            }
                        });
                        return;
                    }
                    final File tmp = new File(dir, info.assetName + ".part");
                    if (tmp.exists()) {
                        tmp.delete();
                    }
                    client.download(info.downloadPath, tmp, new ServerClient.ProgressListener() {
                        @Override
                        public void onProgress(long done, long total) {
                            if (total > 0) {
                                final int percent = (int) Math.min(100, done * 100 / total);
                                main.post(new Runnable() {
                                    @Override
                                    public void run() {
                                        if (dialog.isShowing()) {
                                            dialog.setProgress(percent);
                                        }
                                    }
                                });
                            }
                        }
                    }, new ServerClient.CancelFlag() {
                        @Override
                        public boolean isCancelled() {
                            return false;
                        }
                    });
                    if (info.assetSize > 0 && tmp.length() != info.assetSize) {
                        throw new IllegalStateException("安装包大小校验失败");
                    }
                    if (out.exists()) {
                        out.delete();
                    }
                    if (!tmp.renameTo(out)) {
                        throw new IllegalStateException("保存安装包失败");
                    }
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            dialog.dismiss();
                            installApk(activity, out);
                        }
                    });
                } catch (final Exception e) {
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            dialog.dismiss();
                            Toast.makeText(activity, "更新失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
                        }
                    });
                }
            }
        }).start();
    }

    /**
     * 安装前二次校验：APK 包名必须为 com.gytv.tv 且 versionName 以 T 开头，
     * 防止服务端/缓存异常时把手机端或旧调试包交给系统安装器。
     */
    private static boolean isTvApk(Activity activity, File apk) {
        try {
            android.content.pm.PackageInfo info = activity.getPackageManager()
                    .getPackageArchiveInfo(apk.getAbsolutePath(), 0);
            if (info == null || !"com.gytv.tv".equals(info.packageName)) {
                return false;
            }
            return info.versionName != null && info.versionName.startsWith("T");
        } catch (Exception e) {
            return false;
        }
    }

    static void installApk(Activity activity, File apk) {
        if (!isTvApk(activity, apk)) {
            //noinspection ResultOfMethodCallIgnored
            apk.delete();
            Toast.makeText(activity, "安装包校验失败：不是 TV 端（GYTV-T）安装包，已删除", Toast.LENGTH_LONG).show();
            return;
        }
        if (Build.VERSION.SDK_INT >= 26 && !activity.getPackageManager().canRequestPackageInstalls()) {
            pendingApk = apk;
            Toast.makeText(activity, "请允许 GYTV 安装未知应用，返回后自动继续安装", Toast.LENGTH_LONG).show();
            try {
                Intent intent = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + activity.getPackageName()));
                activity.startActivity(intent);
            } catch (Exception e) {
                Toast.makeText(activity, "无法打开安装权限设置，请手动授权", Toast.LENGTH_LONG).show();
            }
            return;
        }
        launchInstaller(activity, apk);
    }

    private static void launchInstaller(Activity activity, File apk) {
        Intent intent = new Intent(Intent.ACTION_VIEW);
        if (Build.VERSION.SDK_INT >= 24) {
            Uri uri = Uri.parse("content://com.gytv.tv.apkprovider/" + Uri.encode(apk.getName()));
            intent.setDataAndType(uri, "application/vnd.android.package-archive");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } else {
            intent.setDataAndType(Uri.fromFile(apk), "application/vnd.android.package-archive");
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            activity.startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(activity, "无法调起系统安装器：" + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    static void retryPendingInstall(Activity activity) {
        if (pendingApk == null || !pendingApk.exists()) {
            return;
        }
        if (Build.VERSION.SDK_INT >= 26 && !activity.getPackageManager().canRequestPackageInstalls()) {
            return;
        }
        File apk = pendingApk;
        pendingApk = null;
        launchInstaller(activity, apk);
    }
}
