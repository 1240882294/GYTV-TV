package com.gytv.tv;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * TV 端聚合搜索：直接调用服务端 /api/search，按相关性排序结果，选择后进入详情。
 */
public class SearchActivity extends Activity {

    static final class SearchItem {
        String source;
        String sourceName;
        String id;
        String title;
        String year;
        String resolution;
        String remarks;
        int episodesCount;
    }

    private ServerClient client;
    private EditText etQuery;
    private TextView tvStatus;
    private ListView lvResults;
    private final List<SearchItem> items = new ArrayList<SearchItem>();
    private ItemAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        client = new ServerClient(this);
        setContentView(R.layout.activity_search);

        etQuery = (EditText) findViewById(R.id.et_query);
        tvStatus = (TextView) findViewById(R.id.tv_status);
        lvResults = (ListView) findViewById(R.id.lv_results);
        Button btnSearch = (Button) findViewById(R.id.btn_do_search);
        adapter = new ItemAdapter();
        lvResults.setAdapter(adapter);

        btnSearch.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                runSearch();
            }
        });
        findViewById(R.id.btn_back).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        lvResults.setOnItemClickListener(new android.widget.AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(android.widget.AdapterView<?> parent, View view, int position, long id) {
                if (position < 0 || position >= items.size()) {
                    return;
                }
                SearchItem item = items.get(position);
                Intent intent = new Intent(SearchActivity.this, DetailActivity.class);
                intent.putExtra("source", item.source);
                intent.putExtra("id", item.id);
                intent.putExtra("title", item.title);
                intent.putExtra("year", item.year);
                startActivity(intent);
            }
        });
        etQuery.requestFocus();
    }

    private void runSearch() {
        final String q = etQuery.getText().toString().trim();
        if (q.length() == 0) {
            tvStatus.setText("请输入片名");
            return;
        }
        try {
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.hideSoftInputFromWindow(etQuery.getWindowToken(), 0);
            }
        } catch (Exception ignored) {
        }
        tvStatus.setText("正在聚合搜索所有片源…");
        items.clear();
        adapter.notifyDataSetChanged();
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final JSONObject root = client.getJson("/api/search?q=" + ServerClient.enc(q) + "&adfilter=server");
                    final JSONArray results = root.optJSONArray("results");
                    final List<SearchItem> parsed = new ArrayList<SearchItem>();
                    if (results != null) {
                        for (int i = 0; i < results.length(); i++) {
                            JSONObject o = results.optJSONObject(i);
                            if (o == null) {
                                continue;
                            }
                            SearchItem item = new SearchItem();
                            item.source = o.optString("source", "");
                            item.sourceName = o.optString("source_name", item.source);
                            item.id = o.optString("id", "");
                            item.title = o.optString("title", "");
                            item.year = o.optString("year", "");
                            item.resolution = o.optString("resolution", "");
                            item.remarks = o.optString("remarks", "");
                            JSONArray eps = o.optJSONArray("episodes");
                            item.episodesCount = eps == null ? 0 : eps.length();
                            if (item.title.length() > 0) {
                                parsed.add(item);
                            }
                        }
                    }
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            items.clear();
                            items.addAll(parsed);
                            adapter.notifyDataSetChanged();
                            tvStatus.setText(items.isEmpty() ? "没有找到相关结果，换个关键词试试"
                                    : "已按相关性排序，共 " + items.size() + " 个结果（点击选择片源）");
                            if (!items.isEmpty()) {
                                lvResults.requestFocus();
                            }
                        }
                    });
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            tvStatus.setText("搜索失败：" + (e.getMessage() == null ? "网络错误" : e.getMessage()));
                        }
                    });
                }
            }
        }).start();
    }

    private class ItemAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return items.size();
        }

        @Override
        public Object getItem(int position) {
            return items.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View v = convertView;
            if (v == null) {
                v = LayoutInflater.from(SearchActivity.this).inflate(R.layout.item_simple, parent, false);
            }
            SearchItem item = items.get(position);
            TextView title = (TextView) v.findViewById(R.id.tv_item_title);
            TextView meta = (TextView) v.findViewById(R.id.tv_item_meta);
            title.setText(item.title);
            StringBuilder sb = new StringBuilder();
            sb.append(item.sourceName);
            if (item.year != null && item.year.length() > 0 && !"unknown".equals(item.year)) {
                sb.append(" · ").append(item.year);
            }
            if (item.resolution != null && item.resolution.length() > 0) {
                sb.append(" · ").append(item.resolution);
            }
            if (item.remarks != null && item.remarks.length() > 0) {
                sb.append(" · ").append(item.remarks);
            }
            sb.append(" · ").append(item.episodesCount).append(" 集");
            meta.setText(sb.toString());
            return v;
        }
    }
}
