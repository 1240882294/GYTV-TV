package com.gytv.tv;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;

/**
 * 本机「上一次播放线路」记忆（T2.4.10）：
 *  - 按账号 + 内容维度（标题规范化 + 年份）记录最近一次实际起播的线路（source / id / sourceName）；
 *  - 自动播放下一集、切换选集沿用当前线路；从「最近播放」/「继续播放」再次观看时优先沿用上一次线路；
 *  - 线路失效时由线路择优逻辑自动回退到其它可用线路，并在起播后覆盖记录。
 */
final class RouteMemory {

    private static final String PREFS = "gytv_route_memory";
    private static final String KEY_ROUTES = "routes_v1";
    private static final int MAX_ENTRIES = 120;

    static final class Entry {
        final String source;
        final String id;
        final String sourceName;

        Entry(String source, String id, String sourceName) {
            this.source = source == null ? "" : source;
            this.id = id == null ? "" : id;
            this.sourceName = sourceName == null ? "" : sourceName;
        }
    }

    private RouteMemory() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static String key(String username, String title, String year) {
        String user = username == null ? "" : username.trim();
        if (user.length() == 0) {
            user = "guest";
        }
        return user + "|" + HistoryRecord.contentKey(title, year);
    }

    static synchronized Entry load(Context context, String username, String title, String year) {
        if (context == null || title == null || title.trim().length() == 0) {
            return null;
        }
        try {
            JSONObject map = new JSONObject(prefs(context).getString(KEY_ROUTES, "{}"));
            JSONObject o = map.optJSONObject(key(username, title, year));
            if (o == null) {
                return null;
            }
            String source = o.optString("source", "");
            String id = o.optString("id", "");
            if (source.length() == 0 || id.length() == 0) {
                return null;
            }
            return new Entry(source, id, o.optString("name", ""));
        } catch (Exception ignored) {
            return null;
        }
    }

    static synchronized void save(Context context, String username, String title, String year,
                                  String source, String id, String sourceName) {
        if (context == null || title == null || title.trim().length() == 0) {
            return;
        }
        if (source == null || source.length() == 0 || id == null || id.length() == 0) {
            return;
        }
        try {
            SharedPreferences p = prefs(context);
            JSONObject map;
            try {
                map = new JSONObject(p.getString(KEY_ROUTES, "{}"));
            } catch (Exception e) {
                map = new JSONObject();
            }
            JSONObject o = new JSONObject();
            o.put("source", source);
            o.put("id", id);
            o.put("name", sourceName == null ? "" : sourceName);
            o.put("ts", System.currentTimeMillis());
            map.put(key(username, title, year), o);
            prune(map);
            p.edit().putString(KEY_ROUTES, map.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    private static void prune(JSONObject map) {
        if (map == null || map.length() <= MAX_ENTRIES) {
            return;
        }
        List<String> keys = new ArrayList<String>();
        Iterator<String> it = map.keys();
        while (it.hasNext()) {
            keys.add(it.next());
        }
        final JSONObject snapshot = map;
        Collections.sort(keys, new Comparator<String>() {
            @Override
            public int compare(String a, String b) {
                long ta = snapshot.optJSONObject(a) == null ? 0L : snapshot.optJSONObject(a).optLong("ts", 0L);
                long tb = snapshot.optJSONObject(b) == null ? 0L : snapshot.optJSONObject(b).optLong("ts", 0L);
                if (ta == tb) {
                    return 0;
                }
                return ta < tb ? -1 : 1;
            }
        });
        int remove = map.length() - MAX_ENTRIES;
        for (int i = 0; i < remove && i < keys.size(); i++) {
            map.remove(keys.get(i));
        }
    }
}
