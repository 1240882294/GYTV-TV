package com.gytv.tv;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * TV 端节目信息（GET /api/media/info）：
 * 基本信息、标签、简介、演职员、精彩短评、相关推荐。
 */
final class ProgramInfo {

    static final class Person {
        String name = "";
        String avatar = "";
        String role = "";
    }

    static final class Comment {
        String author = "";
        String avatar = "";
        int stars;
        String date = "";
        String content = "";
        int usefulCount;
    }

    static final class Recommend {
        String id = "";
        String title = "";
        String poster = "";
        String year = "";
    }

    String source = "none";
    String title = "";
    String originalTitle = "";
    String year = "";
    String poster = "";
    String posterProxy = "";
    String rating = "";
    int ratingCount;
    final List<String> genres = new ArrayList<String>();
    final List<String> countries = new ArrayList<String>();
    final List<String> durations = new ArrayList<String>();
    final List<String> tags = new ArrayList<String>();
    String summary = "";
    final List<Person> directors = new ArrayList<Person>();
    final List<Person> casts = new ArrayList<Person>();
    final List<Comment> comments = new ArrayList<Comment>();
    int commentsTotal;
    final List<Recommend> recommends = new ArrayList<Recommend>();

    private ProgramInfo() {
    }

    static ProgramInfo fetch(ServerClient client, String title, String year, String doubanId, String tmdbId) throws Exception {
        StringBuilder path = new StringBuilder("/api/media/info");
        path.append("?title=").append(ServerClient.enc(title == null ? "" : title));
        path.append("&year=").append(ServerClient.enc(year == null ? "" : year));
        if (doubanId != null && doubanId.length() > 0 && !"0".equals(doubanId)) {
            path.append("&doubanId=").append(ServerClient.enc(doubanId));
        }
        if (tmdbId != null && tmdbId.length() > 0 && !"0".equals(tmdbId)) {
            path.append("&tmdbId=").append(ServerClient.enc(tmdbId));
        }
        return parse(client.getJson(path.toString()));
    }

    static ProgramInfo parse(JSONObject o) {
        ProgramInfo info = new ProgramInfo();
        info.source = o.optString("source", "none");
        info.title = o.optString("title", "");
        info.originalTitle = o.optString("originalTitle", "");
        info.year = o.optString("year", "");
        info.poster = o.optString("poster", "");
        info.posterProxy = o.optString("posterProxy", "");
        double rate = o.optDouble("rating", 0);
        if (!o.isNull("rating") && rate > 0) {
            info.rating = String.format(java.util.Locale.ROOT, "%.1f", rate);
        }
        info.ratingCount = o.optInt("ratingCount", 0);
        info.summary = o.optString("summary", "");
        info.commentsTotal = o.optInt("commentsTotal", 0);
        fillStrings(o.optJSONArray("genres"), info.genres);
        fillStrings(o.optJSONArray("countries"), info.countries);
        fillStrings(o.optJSONArray("durations"), info.durations);
        fillStrings(o.optJSONArray("tags"), info.tags);

        JSONArray dirs = o.optJSONArray("directors");
        if (dirs != null) {
            for (int i = 0; i < dirs.length(); i++) {
                JSONObject p = dirs.optJSONObject(i);
                if (p != null) {
                    info.directors.add(readPerson(p));
                }
            }
        }
        JSONArray cs = o.optJSONArray("casts");
        if (cs != null) {
            for (int i = 0; i < cs.length(); i++) {
                JSONObject p = cs.optJSONObject(i);
                if (p != null) {
                    info.casts.add(readPerson(p));
                }
            }
        }
        JSONArray cm = o.optJSONArray("comments");
        if (cm != null) {
            for (int i = 0; i < cm.length(); i++) {
                JSONObject c = cm.optJSONObject(i);
                if (c == null) {
                    continue;
                }
                Comment comment = new Comment();
                comment.author = c.optString("author", "豆瓣用户");
                comment.avatar = c.optString("avatar", "");
                comment.stars = Math.max(0, Math.min(5, c.optInt("stars", 0)));
                comment.date = c.optString("date", "");
                comment.content = c.optString("content", "");
                comment.usefulCount = c.optInt("usefulCount", 0);
                info.comments.add(comment);
            }
        }
        JSONArray rc = o.optJSONArray("recommends");
        if (rc != null) {
            for (int i = 0; i < rc.length(); i++) {
                JSONObject r = rc.optJSONObject(i);
                if (r == null) {
                    continue;
                }
                Recommend recommend = new Recommend();
                recommend.id = r.optString("id", "");
                recommend.title = r.optString("title", "");
                recommend.poster = r.optString("poster", "");
                recommend.year = r.optString("year", "");
                if (recommend.title.length() > 0) {
                    info.recommends.add(recommend);
                }
            }
        }
        return info;
    }

    private static Person readPerson(JSONObject p) {
        Person person = new Person();
        person.name = p.optString("name", "");
        person.avatar = p.optString("avatar", "");
        person.role = p.optString("role", "");
        return person;
    }

    private static void fillStrings(JSONArray arr, List<String> out) {
        if (arr == null) {
            return;
        }
        for (int i = 0; i < arr.length(); i++) {
            String v = arr.optString(i, "");
            if (v != null && v.length() > 0) {
                out.add(v);
            }
        }
    }

    String bestPoster() {
        if (posterProxy != null && posterProxy.length() > 0) {
            return posterProxy;
        }
        return poster;
    }

    static String stars(int value) {
        int v = Math.max(0, Math.min(5, value));
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 5; i++) {
            sb.append(i < v ? "★" : "☆");
        }
        return sb.toString();
    }
}
