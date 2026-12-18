package com.gytv.tv;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.ListView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * TV 端详情页：读取 /api/detail，展示剧集列表；点击任意一集进入原生播放页（自动择优线路）。
 */
public class DetailActivity extends Activity {

    private ServerClient client;
    private String source;
    private String id;
    private String fallbackTitle;
    private String fallbackYear;
    private TextView tvTitle;
    private TextView tvMeta;
    private TextView tvStatus;
    private ListView lvEpisodes;
    private final List<String> episodes = new ArrayList<String>();
    private final List<String> titles = new ArrayList<String>();
    private EpisodeAdapter adapter;
    private String detailTitle = "";
    private String detailYear = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        client = new ServerClient(this);
        source = getIntent().getStringExtra("source");
        id = getIntent().getStringExtra("id");
        fallbackTitle = getIntent().getStringExtra("title");
        fallbackYear = getIntent().getStringExtra("year");
        if (source == null) {
            source = "";
        }
        if (id == null) {
            id = "";
        }
        if (fallbackTitle == null) {
            fallbackTitle = "";
        }
        if (fallbackYear == null) {
            fallbackYear = "";
        }
        setContentView(R.layout.activity_detail);
        tvTitle = (TextView) findViewById(R.id.tv_title);
        tvMeta = (TextView) findViewById(R.id.tv_meta);
        tvStatus = (TextView) findViewById(R.id.tv_status);
        lvEpisodes = (ListView) findViewById(R.id.lv_episodes);
        Button btnBest = (Button) findViewById(R.id.btn_resume_best);
        adapter = new EpisodeAdapter();
        lvEpisodes.setAdapter(adapter);
        tvTitle.setText(fallbackTitle);

        findViewById(R.id.btn_back).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        btnBest.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (episodes.isEmpty()) {
                    tvStatus.setText("剧集列表尚未加载完成");
                    return;
                }
                openPlayer(1, 0);
            }
        });
        lvEpisodes.setOnItemClickListener(new android.widget.AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(android.widget.AdapterView<?> parent, View view, int position, long id1) {
                openPlayer(position + 1, 0);
            }
        });
        loadDetail();
    }

    private void loadDetail() {
        tvStatus.setText("正在读取剧集列表…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final JSONObject detail = client.getJson(
                            "/api/detail?source=" + ServerClient.enc(source)
                                    + "&id=" + ServerClient.enc(id) + "&adfilter=server");
                    final String title = detail.optString("title", fallbackTitle);
                    final String year = detail.optString("year", fallbackYear);
                    final String sourceName = detail.optString("source_name", source);
                    final JSONArray eps = detail.optJSONArray("episodes");
                    final JSONArray epTitles = detail.optJSONArray("episodes_titles");
                    final List<String> urls = new ArrayList<String>();
                    final List<String> names = new ArrayList<String>();
                    if (eps != null) {
                        for (int i = 0; i < eps.length(); i++) {
                            String url = eps.optString(i, "");
                            if (url.length() > 0) {
                                urls.add(url);
                                String name = epTitles == null ? "" : epTitles.optString(i, "");
                                if (name == null || name.length() == 0) {
                                    name = "第 " + (i + 1) + " 集";
                                }
                                names.add(name);
                            }
                        }
                    }
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            detailTitle = title;
                            detailYear = year;
                            tvTitle.setText(title);
                            StringBuilder meta = new StringBuilder();
                            meta.append(sourceName);
                            if (year.length() > 0 && !"unknown".equals(year)) {
                                meta.append(" · ").append(year);
                            }
                            meta.append(" · 共 ").append(urls.size()).append(" 集");
                            tvMeta.setText(meta.toString());
                            episodes.clear();
                            episodes.addAll(urls);
                            titles.clear();
                            titles.addAll(names);
                            adapter.notifyDataSetChanged();
                            tvStatus.setText(urls.isEmpty() ? "没有可播放的剧集" : "选择剧集开始播放（播放时自动测速择优线路）");
                            if (!urls.isEmpty()) {
                                lvEpisodes.requestFocus();
                            }
                        }
                    });
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            tvStatus.setText("读取详情失败：" + (e.getMessage() == null ? "网络错误" : e.getMessage()));
                        }
                    });
                }
            }
        }).start();
    }

    private void openPlayer(int episodeIndex, int playTime) {
        Intent intent = new Intent(this, PlayerActivity.class);
        intent.putExtra("source", source);
        intent.putExtra("id", id);
        intent.putExtra("title", detailTitle.length() > 0 ? detailTitle : fallbackTitle);
        intent.putExtra("year", detailYear.length() > 0 ? detailYear : fallbackYear);
        intent.putExtra("episode_index", episodeIndex);
        intent.putExtra("play_time", playTime);
        intent.putExtra("search_title", detailTitle.length() > 0 ? detailTitle : fallbackTitle);
        startActivity(intent);
    }

    private class EpisodeAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return titles.size();
        }

        @Override
        public Object getItem(int position) {
            return titles.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View v = convertView;
            if (v == null) {
                v = LayoutInflater.from(DetailActivity.this).inflate(R.layout.item_simple, parent, false);
            }
            TextView title = (TextView) v.findViewById(R.id.tv_item_title);
            TextView meta = (TextView) v.findViewById(R.id.tv_item_meta);
            title.setText(titles.get(position));
            meta.setText("第 " + (position + 1) + " 集");
            return v;
        }
    }
}
