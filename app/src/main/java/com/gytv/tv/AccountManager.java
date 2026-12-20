package com.gytv.tv;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.text.InputType;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * TV 端 T2.4.0 本地账号管理（界面对齐手机端 V1.5.11-beta；只管理本机登录账号，不读取/操作服务端后台用户）：
 *  - 账号列表保存在本机 SharedPreferences（用户名 + 本机记住的登录凭据，Base64 保存）；
 *  - 点击账号直接登录切换（记住的凭据自动登录，否则要求输入密码后保存）；
 *  - 「添加账号」输入新的用户名和密码，登录成功后保存到本机账号列表并切换过去；
 *  - 长按删除本机保存的账号（当前登录账号不可删），不会删除服务端账号；
 *  - 弹窗统一为深色渐变圆角卡片 + 绿色主按钮，账号行带圆形头像、当前徽标；支持遥控器方向键焦点操作。
 */
final class AccountManager {

    interface Listener {
        void onAccountSwitched(String username);
    }

    static final class Account {
        String username = "";
        String password = "";
    }

    private static final String KEY_ACCOUNTS = "tv_local_accounts_v1";

    private AccountManager() {
    }

    static List<Account> list(Context context) {
        List<Account> out = new ArrayList<Account>();
        try {
            SharedPreferences prefs = context.getApplicationContext()
                    .getSharedPreferences(ServerClient.PREFS, Context.MODE_PRIVATE);
            String raw = prefs.getString(KEY_ACCOUNTS, "[]");
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) {
                    continue;
                }
                Account a = new Account();
                a.username = o.optString("username", "").trim();
                a.password = decode(o.optString("password", ""));
                if (a.username.length() > 0) {
                    out.add(a);
                }
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    private static void save(Context context, List<Account> accounts) {
        try {
            JSONArray arr = new JSONArray();
            for (int i = 0; i < accounts.size(); i++) {
                Account a = accounts.get(i);
                JSONObject o = new JSONObject();
                o.put("username", a.username);
                o.put("password", encode(a.password));
                arr.put(o);
            }
            context.getApplicationContext()
                    .getSharedPreferences(ServerClient.PREFS, Context.MODE_PRIVATE)
                    .edit().putString(KEY_ACCOUNTS, arr.toString()).commit();
        } catch (Exception ignored) {
        }
    }

    private static String encode(String value) {
        try {
            return Base64.encodeToString((value == null ? "" : value).getBytes("UTF-8"), Base64.NO_WRAP);
        } catch (Exception e) {
            return "";
        }
    }

    private static String decode(String value) {
        try {
            return new String(Base64.decode(value, Base64.NO_WRAP), "UTF-8");
        } catch (Exception e) {
            return "";
        }
    }

    /** 登录成功后把账号保存到本机列表（同名账号更新密码）。 */
    static void addOrUpdate(Context context, String username, String password) {
        String name = username == null ? "" : username.trim();
        if (name.length() == 0) {
            return;
        }
        List<Account> accounts = list(context);
        boolean found = false;
        for (int i = 0; i < accounts.size(); i++) {
            if (accounts.get(i).username.equals(name)) {
                if (password != null && password.length() > 0) {
                    accounts.get(i).password = password;
                }
                found = true;
                break;
            }
        }
        if (!found) {
            Account a = new Account();
            a.username = name;
            a.password = password == null ? "" : password;
            accounts.add(0, a);
        }
        save(context, accounts);
    }

    static void remove(Context context, String username) {
        List<Account> accounts = list(context);
        for (int i = accounts.size() - 1; i >= 0; i--) {
            if (accounts.get(i).username.equals(username)) {
                accounts.remove(i);
            }
        }
        save(context, accounts);
    }

    private static void ensureCurrent(Context context, String username) {
        String name = username == null ? "" : username.trim();
        if (name.length() == 0) {
            return;
        }
        List<Account> accounts = list(context);
        for (int i = 0; i < accounts.size(); i++) {
            if (accounts.get(i).username.equals(name)) {
                return;
            }
        }
        Account a = new Account();
        a.username = name;
        a.password = "";
        accounts.add(0, a);
        save(context, accounts);
    }

    static void showDialog(final Activity activity, final ServerClient client, final Listener listener) {
        ensureCurrent(activity, client.getSavedUsername());
        showAccountsDialog(activity, client, listener);
    }

    // ==================== 深色弹窗基础设施 ====================

    private static int dp(Context context, int value) {
        return (int) (value * context.getResources().getDisplayMetrics().density + 0.5f);
    }

    private static Dialog createDarkDialog(Activity activity, View content) {
        Dialog dialog = new Dialog(activity, R.style.AppDialog);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(content);
        dialog.setCanceledOnTouchOutside(true);
        return dialog;
    }

    /** 显示弹窗并统一窗口宽度、居中、暗化背景与卡片弹入动画；自动把遥控器焦点放到第一个可聚焦控件。 */
    private static void showDarkDialog(Dialog dialog, View content) {
        dialog.show();
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int screenW = dialog.getContext().getResources().getDisplayMetrics().widthPixels;
            int width = Math.min(dp(dialog.getContext(), 560), (int) (screenW * 0.86f));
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
        focusFirst(content);
    }

    private static boolean focusFirst(View root) {
        if (root == null) {
            return false;
        }
        if (root.isFocusable() && root.getVisibility() == View.VISIBLE && root.isEnabled()) {
            return root.requestFocus();
        }
        if (root instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) root;
            for (int i = 0; i < g.getChildCount(); i++) {
                if (focusFirst(g.getChildAt(i))) {
                    return true;
                }
            }
        }
        return false;
    }

    // ==================== 账号管理弹窗 ====================

    private static void showAccountsDialog(final Activity activity, final ServerClient client, final Listener listener) {
        final List<Account> accounts = list(activity);
        final String current = client.getSavedUsername() == null ? "" : client.getSavedUsername();
        View content = activity.getLayoutInflater().inflate(R.layout.dialog_account_manager, null, false);
        final Dialog dialog = createDarkDialog(activity, content);

        TvGlyphView headerIcon = (TvGlyphView) content.findViewById(R.id.iv_accounts_header);
        headerIcon.setIcon(TvGlyphView.ICON_USER);
        headerIcon.setIconColor(0xFF052E1A);

        LinearLayout listBox = (LinearLayout) content.findViewById(R.id.ll_accounts);
        final ScrollView scroll = (ScrollView) content.findViewById(R.id.scroll_accounts);

        if (accounts.isEmpty()) {
            TextView empty = new TextView(activity);
            empty.setText("本机还没有保存的账号\n点击下方「+ 添加账号」登录并保存");
            empty.setTextColor(0xFF7E91A6);
            empty.setTextSize(14);
            empty.setGravity(Gravity.CENTER);
            empty.setLineSpacing(dp(activity, 4), 1f);
            empty.setPadding(dp(activity, 14), dp(activity, 26), dp(activity, 14), dp(activity, 26));
            listBox.addView(empty);
        } else {
            for (int i = 0; i < accounts.size(); i++) {
                final Account account = accounts.get(i);
                final boolean isCurrent = account.username.equals(current);
                View row = activity.getLayoutInflater().inflate(R.layout.item_account_row, listBox, false);
                row.setFocusable(true);
                row.setFocusableInTouchMode(true);
                TvGlyphView avatar = (TvGlyphView) row.findViewById(R.id.iv_account_avatar);
                avatar.setIcon(TvGlyphView.ICON_USER);
                avatar.setIconColor(isCurrent ? 0xFF052E1A : 0xFF8FA3B8);
                avatar.setBackgroundResource(isCurrent
                        ? R.drawable.tv_account_avatar_current_bg
                        : R.drawable.tv_account_avatar_bg);
                ((TextView) row.findViewById(R.id.tv_account_name)).setText(account.username);
                TextView sub = (TextView) row.findViewById(R.id.tv_account_sub);
                sub.setText(isCurrent ? "当前登录账号" : "点击切换账号 · 长按移除");
                sub.setTextColor(isCurrent ? 0xFF86EFAC : 0xFF7E91A6);
                row.findViewById(R.id.tv_account_badge).setVisibility(isCurrent ? View.VISIBLE : View.GONE);
                row.findViewById(R.id.tv_account_arrow).setVisibility(isCurrent ? View.GONE : View.VISIBLE);
                row.setBackgroundResource(isCurrent
                        ? R.drawable.tv_account_row_current_bg
                        : R.drawable.tv_account_row_bg);
                TvAnim.focusScale(row);
                row.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (account.username.equals(current)) {
                            Toast.makeText(activity, "当前已是账号 " + account.username, Toast.LENGTH_SHORT).show();
                            return;
                        }
                        dialog.dismiss();
                        if (account.password != null && account.password.length() > 0) {
                            loginAndSave(activity, client, account.username, account.password, listener, true);
                        } else {
                            showPasswordDialog(activity, client, account.username, listener);
                        }
                    }
                });
                row.setOnLongClickListener(new View.OnLongClickListener() {
                    @Override
                    public boolean onLongClick(View v) {
                        confirmDelete(activity, client, account.username, listener, dialog);
                        return true;
                    }
                });
                listBox.addView(row);
            }
            if (accounts.size() > 4) {
                LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) scroll.getLayoutParams();
                lp.height = dp(activity, 4 * 74 + 16);
                scroll.setLayoutParams(lp);
            }
        }

        View closeBtn = content.findViewById(R.id.btn_accounts_close);
        View addBtn = content.findViewById(R.id.btn_accounts_add);
        TvAnim.focusScale(closeBtn);
        TvAnim.focusScale(addBtn);
        closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        addBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                showAddAccountDialog(activity, client, listener);
            }
        });

        showDarkDialog(dialog, content);
    }

    // ==================== 输入密码切换 ====================

    private static void showPasswordDialog(final Activity activity, final ServerClient client,
                                           final String username, final Listener listener) {
        View content = activity.getLayoutInflater().inflate(R.layout.dialog_account_form, null, false);
        final Dialog dialog = createDarkDialog(activity, content);
        ((TextView) content.findViewById(R.id.tv_form_title)).setText("切换到账号 " + username);
        ((TextView) content.findViewById(R.id.tv_form_sub)).setText("该账号尚未在本机保存密码，请输入密码完成登录切换");
        content.findViewById(R.id.et_form_account).setVisibility(View.GONE);
        final EditText etPwd = (EditText) content.findViewById(R.id.et_form_password);
        etPwd.setHint("输入 " + username + " 的密码");
        etPwd.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        ((TextView) content.findViewById(R.id.btn_form_confirm)).setText("登录切换");
        View cancel = content.findViewById(R.id.btn_form_cancel);
        View confirm = content.findViewById(R.id.btn_form_confirm);
        TvAnim.focusScale(cancel);
        TvAnim.focusScale(confirm);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        confirm.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String password = etPwd.getText().toString();
                if (password.length() == 0) {
                    Toast.makeText(activity, "请输入密码", Toast.LENGTH_SHORT).show();
                    return;
                }
                dialog.dismiss();
                loginAndSave(activity, client, username, password, listener, false);
            }
        });
        showDarkDialog(dialog, content);
    }

    // ==================== 添加账号 ====================

    private static void showAddAccountDialog(final Activity activity, final ServerClient client,
                                             final Listener listener) {
        View content = activity.getLayoutInflater().inflate(R.layout.dialog_account_form, null, false);
        final Dialog dialog = createDarkDialog(activity, content);
        ((TextView) content.findViewById(R.id.tv_form_title)).setText("添加账号登录");
        ((TextView) content.findViewById(R.id.tv_form_sub)).setText("输入账号和密码，登录成功后保存到本机账号列表，可随时切换");
        final EditText etName = (EditText) content.findViewById(R.id.et_form_account);
        final EditText etPwd = (EditText) content.findViewById(R.id.et_form_password);
        etName.setHint("账号（用户名）");
        etName.setInputType(InputType.TYPE_CLASS_TEXT);
        etPwd.setHint("密码");
        etPwd.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        ((TextView) content.findViewById(R.id.btn_form_confirm)).setText("登录并添加");
        View cancel = content.findViewById(R.id.btn_form_cancel);
        View confirm = content.findViewById(R.id.btn_form_confirm);
        TvAnim.focusScale(cancel);
        TvAnim.focusScale(confirm);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        confirm.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                final String name = etName.getText().toString().trim();
                final String pwd = etPwd.getText().toString();
                if (name.length() == 0 || pwd.length() == 0) {
                    Toast.makeText(activity, "请填写账号和密码", Toast.LENGTH_SHORT).show();
                    return;
                }
                dialog.dismiss();
                loginAndSave(activity, client, name, pwd, listener, false);
            }
        });
        showDarkDialog(dialog, content);
    }

    // ==================== 删除确认 ====================

    private static void confirmDelete(final Activity activity, final ServerClient client,
                                      final String username, final Listener listener,
                                      final Dialog accountsDialog) {
        final String current = client.getSavedUsername() == null ? "" : client.getSavedUsername();
        if (username.equals(current)) {
            Toast.makeText(activity, "不能删除当前登录账号，请先切换到其它账号", Toast.LENGTH_LONG).show();
            return;
        }
        View content = activity.getLayoutInflater().inflate(R.layout.dialog_account_confirm, null, false);
        final Dialog dialog = createDarkDialog(activity, content);
        ((TextView) content.findViewById(R.id.tv_confirm_title)).setText("移除本机账号");
        ((TextView) content.findViewById(R.id.tv_confirm_message))
                .setText("确定从本机账号列表移除「" + username + "」吗？\n\n仅移除本机保存的登录信息，不会删除服务端账号。");
        ((TextView) content.findViewById(R.id.btn_confirm_ok)).setText("移除");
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
                if (accountsDialog != null) {
                    accountsDialog.dismiss();
                }
                remove(activity, username);
                Toast.makeText(activity, "已从本机移除账号 " + username, Toast.LENGTH_SHORT).show();
                showAccountsDialog(activity, client, listener);
            }
        });
        showDarkDialog(dialog, content);
    }

    // ==================== 登录切换 ====================

    private static void loginAndSave(final Activity activity, final ServerClient client,
                                     final String username, final String password,
                                     final Listener listener, final boolean promptOnFailure) {
        final String oldUsername = client.getSavedUsername();
        AppLog.i("Session", "切换账号开始 " + oldUsername + " -> " + username);
        client.configure(client.getBaseUrl(), username);
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    client.login(username, password);
                    AppLog.i("Session", "切换账号登录成功 " + username);
                    activity.runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            addOrUpdate(activity.getApplicationContext(), username, password);
                            Toast.makeText(activity, "已切换到账号 " + username, Toast.LENGTH_SHORT).show();
                            if (listener != null) {
                                listener.onAccountSwitched(username);
                            }
                        }
                    });
                } catch (final Exception e) {
                    client.configure(client.getBaseUrl(), oldUsername);
                    AppLog.w("Session", "切换账号登录失败 " + username + ": " + ServerClient.describeError(e, "网络错误"));
                    activity.runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            String msg = ServerClient.describeError(e, "网络错误");
                            Toast.makeText(activity, "登录失败：" + msg, Toast.LENGTH_LONG).show();
                            if (promptOnFailure) {
                                showPasswordDialog(activity, client, username, listener);
                            }
                        }
                    });
                }
            }
        }).start();
    }
}
