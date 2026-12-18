package com.gytv.tv;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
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
 * TV 端聚合搜索（v1.2.0 新增联想搜索）：
 *  - 输入时 300ms 防抖调用服务端 /api/search/suggestions?q= 拉取联想词，结果列表实时展示；
 *  - 点击联想词或直接点击搜索：调用 /api/search 聚合全部片源，按相关性排序；
 *  - 选择结果进入详情页（节目信息 + 评论 + 选集）。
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

    private static final long SUGGEST_DEBOUNCE_MS = 300L;

    private ServerClient client;
    private EditText etQuery;
    private TextView tvStatus;
    private TextView tvSuggestTitle;
    private ListView lvResults;
    private ListView lvSuggestions;

    private final List<SearchItem> items = new ArrayList<SearchItem>();
    private ItemAdapter adapter;

    private final List<String> suggestions = new ArrayList<String>();
    private SuggestAdapter suggestAdapter;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable pendingSuggest;
    private int suggestSeq = 0;
    private boolean showingSuggestions = false;
    private boolean selectingSuggestion = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        client = new ServerClient(this);
        setContentView(R.layout.activity_search);

        etQuery = (EditText) findViewById(R.id.et_query);
        tvStatus = (TextView) findViewById(R.id.tv_status);
        tvSuggestTitle = (TextView) findViewById(R.id.tv_suggest_title);
        lvResults = (ListView) findViewById(R.id.lv_results);
        lvSuggestions = (ListView) findViewById(R.id.lv_suggestions);
        Button btnSearch = (Button) findViewById(R.id.btn_do_search);
        adapter = new ItemAdapter();
        lvResults.setAdapter(adapter);
        suggestAdapter = new SuggestAdapter();
        lvSuggestions.setAdapter(suggestAdapter);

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
        lvResults.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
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
        lvSuggestions.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (position < 0 || position >= suggestions.size()) {
                    return;
                }
                String picked = suggestions.get(position);
                selectingSuggestion = true;
                etQuery.setText(picked);
                etQuery.setSelection(etQuery.getText().length());
                selectingSuggestion = false;
                hideSuggestions();
                runSearch();
            }
        });

        etQuery.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (selectingSuggestion) {
                    return;
                }
                String q = s == null ? "" : s.toString().trim();
                if (q.length() == 0) {
                    hideSuggestions();
                    return;
                }
                scheduleSuggestions(q);
            }
        });
        etQuery.requestFocus();
    }

    @Override
    public void onBackPressed() {
        if (showingSuggestions) {
            hideSuggestions();
            return;
        }
        super.onBackPressed();
    }

    private void scheduleSuggestions(final String query) {
        if (pendingSuggest != null) {
            handler.removeCallbacks(pendingSuggest);
        }
        final int seq = ++suggestSeq;
        pendingSuggest = new Runnable() {
            @Override
            public void run() {
                fetchSuggestions(query, seq);
            }
        };
        handler.postDelayed(pendingSuggest, SUGGEST_DEBOUNCE_MS);
    }

    private void fetchSuggestions(final String query, final int seq) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    JSONObject root = client.getJson("/api/search/suggestions?q=" + ServerClient.enc(query));
                    JSONArray arr = root.optJSONArray("suggestions");
                    final List<String> parsed = new ArrayList<String>();
                    if (arr != null) {
                        for (int i = 0; i < arr.length(); i++) {
                            JSONObject o = arr.optJSONObject(i);
                            if (o == null) {
                                continue;
                            }
                            String text = o.optString("text", "");
                            if (text.length() > 0 && !parsed.contains(text)) {
                                parsed.add(text);
                            }
                        }
                    }
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (seq != suggestSeq || isFinishing()) {
                                return;
                            }
                            String current = etQuery.getText().toString().trim();
                            if (!current.equals(query)) {
                                return;
                            }
                            if (parsed.isEmpty()) {
                                hideSuggestions();
                                return;
                            }
                            suggestions.clear();
                            suggestions.addAll(parsed);
                            suggestAdapter.notifyDataSetChanged();
                            tvSuggestTitle.setVisibility(View.VISIBLE);
                            lvSuggestions.setVisibility(View.VISIBLE);
                            lvResults.setVisibility(View.GONE);
                            showingSuggestions = true;
                            tvStatus.setText("联想搜索：找到 " + suggestions.size() + " 个建议（点击直接搜索，按返回键关闭联想）");
                        }
                    });
                } catch (Exception ignored) {
                    // 联想失败静默降级，不影响正常搜索
                }
            }
        }).start();
    }

    private void hideSuggestions() {
        if (!showingSuggestions) {
            return;
        }
        showingSuggestions = false;
        suggestSeq++;
        if (pendingSuggest != null) {
            handler.removeCallbacks(pendingSuggest);
            pendingSuggest = null;
        }
        tvSuggestTitle.setVisibility(View.GONE);
        lvSuggestions.setVisibility(View.GONE);
        lvResults.setVisibility(View.VISIBLE);
        if (items.isEmpty()) {
            tvStatus.setText("");
        }
    }

    private void runSearch() {
        hideSuggestions();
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

    private class SuggestAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return suggestions.size();
        }

        @Override
        public Object getItem(int position) {
            return suggestions.get(position);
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
                tv = new TextView(SearchActivity.this);
                tv.setBackgroundResource(R.drawable.card_bg);
                tv.setFocusable(true);
                tv.setFocusableInTouchMode(true);
                tv.setPadding(24, 18, 24, 18);
                tv.setTextSize(20);
                tv.setTextColor(0xFFFFFFFF);
            }
            tv.setText("›  " + suggestions.get(position));
            return tv;
        }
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
