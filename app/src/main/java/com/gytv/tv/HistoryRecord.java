package com.gytv.tv;

import org.json.JSONObject;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 云端观看记录模型。key 为 `${source}+${id}`，同一内容通过 content_key（标题+年份）
 * 在服务端按内容维度覆盖，只保留一条记录。
 */
final class HistoryRecord {

    private static final Pattern YEAR_PATTERN = Pattern.compile("\\d{4}");
    private static final String PUNCTUATION_REGEX =
            "[\\s·:：\\-_—,.，。!！?？'\"“”‘’()（）\\[\\]【】]";

    String key;
    String source;
    String id;
    String title;
    String sourceName;
    String cover;
    /** 服务端已保存海报的访问地址（GET /api/playrecords 的 cover_server），为空时回退 cover */
    String coverServer;
    String year;
    String searchTitle;
    String contentKey;
    int index;
    int totalEpisodes;
    int playTime;
    int totalTime;
    long saveTime;

    /** 展示/加载海报优先使用服务端保存地址，服务端未返回时回退原始 cover（兼容旧服务端）。 */
    String preferredCover() {
        if (coverServer != null && coverServer.length() > 0) {
            return coverServer;
        }
        return cover == null ? "" : cover;
    }

    static List<HistoryRecord> parseAll(JSONObject root) {
        List<HistoryRecord> list = new ArrayList<HistoryRecord>();
        if (root == null) {
            return list;
        }
        Iterator<String> keys = root.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            if (key == null || key.startsWith("private:progress:") || key.startsWith("private-progress:")) {
                continue;
            }
            JSONObject obj = root.optJSONObject(key);
            int plus = key.indexOf('+');
            if (obj == null || plus <= 0 || plus >= key.length() - 1) {
                continue;
            }
            HistoryRecord r = new HistoryRecord();
            r.key = key;
            r.source = key.substring(0, plus);
            r.id = key.substring(plus + 1);
            r.title = obj.optString("title", "");
            r.sourceName = obj.optString("source_name", r.source);
            r.cover = obj.optString("cover", "");
            r.coverServer = obj.optString("cover_server", "");
            r.year = obj.optString("year", "");
            r.searchTitle = obj.optString("search_title", r.title);
            r.contentKey = obj.optString("content_key", contentKey(r.title, r.year));
            r.index = Math.max(1, obj.optInt("index", 1));
            r.totalEpisodes = Math.max(1, obj.optInt("total_episodes", 1));
            r.playTime = Math.max(0, obj.optInt("play_time", 0));
            r.totalTime = Math.max(0, obj.optInt("total_time", 0));
            r.saveTime = obj.optLong("save_time", 0L);
            if (r.title.length() == 0) {
                continue;
            }
            list.add(r);
        }
        Collections.sort(list, new Comparator<HistoryRecord>() {
            @Override
            public int compare(HistoryRecord a, HistoryRecord b) {
                if (a.saveTime == b.saveTime) {
                    return 0;
                }
                return a.saveTime > b.saveTime ? -1 : 1;
            }
        });
        return list;
    }

    static JSONObject buildRecord(String title, String sourceName, String cover, String year,
                                  int index, int totalEpisodes, int playTime, int totalTime,
                                  String searchTitle) throws Exception {
        JSONObject record = new JSONObject();
        record.put("title", title == null ? "" : title);
        record.put("source_name", sourceName == null ? "" : sourceName);
        record.put("cover", cover == null ? "" : cover);
        record.put("year", year == null ? "" : year);
        record.put("index", index);
        record.put("total_episodes", totalEpisodes);
        record.put("play_time", playTime);
        record.put("total_time", totalTime);
        record.put("save_time", System.currentTimeMillis());
        record.put("search_title", searchTitle == null || searchTitle.length() == 0 ? title : searchTitle);
        record.put("content_key", contentKey(title, year));
        return record;
    }

    static String contentKey(String title, String year) {
        String t = normalizeTitle(title);
        if (t.length() == 0) {
            t = "unknown";
        }
        return t + "|" + normalizeYear(year);
    }

    static String normalizeTitle(String value) {
        String raw = value == null ? "" : value;
        try {
            String n = Normalizer.normalize(raw, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
            return n.replaceAll(PUNCTUATION_REGEX, "");
        } catch (Exception e) {
            return raw.toLowerCase(Locale.ROOT).replaceAll(PUNCTUATION_REGEX, "");
        }
    }

    static String normalizeYear(String value) {
        if (value == null) {
            return "unknown";
        }
        Matcher m = YEAR_PATTERN.matcher(value);
        return m.find() ? m.group() : "unknown";
    }
}
