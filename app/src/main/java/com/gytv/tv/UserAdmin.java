package com.gytv.tv;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * TV 端用户管理（服务端 /api/users 列表 + /api/admin/user 添加/删除）。
 * 点击用户 = 用该用户名重新登录切换；长按用户 = 删除；添加用户 = 管理员创建新账号。
 */
final class UserAdmin {

    static final class User {
        String username = "";
        String role = "user";
        boolean banned;
        boolean isCurrent;

        String roleLabel() {
            if ("owner".equals(role)) {
                return "站长";
            }
            if ("admin".equals(role)) {
                return "管理员";
            }
            return "普通用户";
        }

        String label() {
            StringBuilder sb = new StringBuilder();
            sb.append(username);
            if (isCurrent) {
                sb.append("（当前）");
            }
            sb.append("  ·  ").append(roleLabel());
            if (banned) {
                sb.append("  ·  已封禁");
            }
            return sb.toString();
        }
    }

    static final class Snapshot {
        String current = "";
        boolean canManage;
        final List<User> users = new ArrayList<User>();
    }

    private UserAdmin() {
    }

    static Snapshot fetch(ServerClient client) throws Exception {
        JSONObject root = client.getJson("/api/users");
        Snapshot s = new Snapshot();
        s.current = root.optString("current", "");
        s.canManage = root.optBoolean("canManage", false);
        JSONArray arr = root.optJSONArray("users");
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) {
                    continue;
                }
                User u = new User();
                u.username = o.optString("username", "");
                u.role = o.optString("role", "user");
                u.banned = o.optBoolean("banned", false);
                u.isCurrent = o.optBoolean("isCurrent", false);
                if (u.username.length() > 0) {
                    s.users.add(u);
                }
            }
        }
        return s;
    }

    static void deleteUser(ServerClient client, String username) throws Exception {
        JSONObject body = new JSONObject();
        body.put("action", "deleteUser");
        body.put("targetUsername", username);
        client.postJson("/api/admin/user", body);
    }

    static void addUser(ServerClient client, String username, String password) throws Exception {
        JSONObject body = new JSONObject();
        body.put("action", "add");
        body.put("targetUsername", username);
        body.put("targetPassword", password);
        client.postJson("/api/admin/user", body);
    }

    static String friendlyError(Exception e, String fallback) {
        if (e instanceof ServerClient.ApiException) {
            int code = ((ServerClient.ApiException) e).code;
            if (code == 401 || code == 403) {
                return "仅站长/管理员可以管理用户";
            }
            if (code == 400) {
                return "操作被拒绝：" + (e.getMessage() == null ? "参数错误" : e.getMessage());
            }
            if (code == 404) {
                return "用户不存在";
            }
        }
        return e.getMessage() == null ? fallback : e.getMessage();
    }
}
