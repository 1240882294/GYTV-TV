package com.gytv.tv;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.text.InputType;
import android.util.Base64;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * TV 端 T2.1.0 本地账号管理（与手机端 V1.5.0 对齐，只管理本机登录账号，不读取/操作服务端后台用户）：
 *  - 账号列表保存在本机 SharedPreferences（用户名 + 本机记住的登录凭据，Base64 保存）；
 *  - 点击账号直接登录切换（记住的凭据自动登录，否则要求输入密码后保存）；
 *  - 「添加账号」输入新的用户名和密码，登录成功后保存到本机账号列表并切换过去；
 *  - 长按删除本机保存的账号（当前登录账号不可删），不会删除服务端账号。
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

    private static void showAccountsDialog(final Activity activity, final ServerClient client, final Listener listener) {
        final List<Account> accounts = list(activity);
        final String current = client.getSavedUsername();
        ListView lv = new ListView(activity);
        lv.setAdapter(new AccountAdapter(activity, accounts, current));
        lv.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (position < 0 || position >= accounts.size()) {
                    return;
                }
                Account account = accounts.get(position);
                if (account.username.equals(current)) {
                    Toast.makeText(activity, "当前已是账号 " + account.username, Toast.LENGTH_SHORT).show();
                    return;
                }
                if (account.password != null && account.password.length() > 0) {
                    loginAndSave(activity, client, account.username, account.password, listener, true);
                } else {
                    showPasswordDialog(activity, client, account.username, listener);
                }
            }
        });
        lv.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < accounts.size()) {
                    confirmDelete(activity, client, accounts.get(position).username, listener);
                }
                return true;
            }
        });
        new AlertDialog.Builder(activity)
                .setTitle("账号管理（点击切换账号 · 长按删除本机账号）")
                .setView(lv)
                .setPositiveButton("添加账号", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        showAddAccountDialog(activity, client, listener);
                    }
                })
                .setNegativeButton("关闭", null)
                .show();
    }

    private static final class AccountAdapter extends BaseAdapter {
        private final Activity activity;
        private final List<Account> accounts;
        private final String current;

        AccountAdapter(Activity activity, List<Account> accounts, String current) {
            this.activity = activity;
            this.accounts = accounts;
            this.current = current == null ? "" : current;
        }

        @Override
        public int getCount() {
            return accounts.size();
        }

        @Override
        public Object getItem(int position) {
            return accounts.get(position);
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
                float density = activity.getResources().getDisplayMetrics().density;
                tv = new TextView(activity);
                tv.setBackgroundResource(R.drawable.card_bg);
                tv.setFocusable(true);
                tv.setFocusableInTouchMode(true);
                tv.setPadding((int) (18 * density), (int) (14 * density), (int) (18 * density), (int) (14 * density));
                tv.setTextSize(18);
                tv.setTextColor(0xFFFFFFFF);
            }
            Account account = accounts.get(position);
            StringBuilder sb = new StringBuilder();
            sb.append(account.username);
            if (account.username.equals(current)) {
                sb.append("（当前）");
            }
            tv.setText(sb.toString());
            return tv;
        }
    }

    private static void showPasswordDialog(final Activity activity, final ServerClient client,
                                           final String username, final Listener listener) {
        final EditText et = new EditText(activity);
        et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        et.setHint("输入 " + username + " 的密码");
        et.setSingleLine(true);
        new AlertDialog.Builder(activity)
                .setTitle("切换到账号 " + username)
                .setView(et)
                .setPositiveButton("登录切换", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String password = et.getText().toString();
                        if (password.length() == 0) {
                            Toast.makeText(activity, "请输入密码", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        loginAndSave(activity, client, username, password, listener, false);
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private static void showAddAccountDialog(final Activity activity, final ServerClient client,
                                             final Listener listener) {
        float density = activity.getResources().getDisplayMetrics().density;
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding((int) (24 * density), (int) (12 * density), (int) (24 * density), (int) (4 * density));
        final EditText etName = new EditText(activity);
        etName.setHint("账号（用户名）");
        etName.setSingleLine(true);
        final EditText etPwd = new EditText(activity);
        etPwd.setHint("密码");
        etPwd.setSingleLine(true);
        etPwd.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        box.addView(etName);
        box.addView(etPwd);
        new AlertDialog.Builder(activity)
                .setTitle("添加账号登录")
                .setMessage("输入新账号和密码，登录成功后保存到本机账号列表并可随时切换。")
                .setView(box)
                .setPositiveButton("登录并添加", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        final String name = etName.getText().toString().trim();
                        final String pwd = etPwd.getText().toString();
                        if (name.length() == 0 || pwd.length() == 0) {
                            Toast.makeText(activity, "请填写账号和密码", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        loginAndSave(activity, client, name, pwd, listener, false);
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private static void confirmDelete(final Activity activity, final ServerClient client,
                                      final String username, final Listener listener) {
        if (username.equals(client.getSavedUsername())) {
            Toast.makeText(activity, "不能删除当前登录账号，请先切换到其它账号", Toast.LENGTH_LONG).show();
            return;
        }
        new AlertDialog.Builder(activity)
                .setTitle("删除本机账号")
                .setMessage("确定从本机账号列表移除「" + username + "」吗？不会删除服务端账号。")
                .setPositiveButton("删除", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        remove(activity, username);
                        Toast.makeText(activity, "已从本机移除账号 " + username, Toast.LENGTH_SHORT).show();
                        showAccountsDialog(activity, client, listener);
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private static void loginAndSave(final Activity activity, final ServerClient client,
                                     final String username, final String password,
                                     final Listener listener, final boolean promptOnFailure) {
        final String oldUsername = client.getSavedUsername();
        client.configure(client.getBaseUrl(), username);
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    client.login(username, password);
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
                    activity.runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            String msg = e.getMessage() == null ? "网络错误" : e.getMessage();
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
