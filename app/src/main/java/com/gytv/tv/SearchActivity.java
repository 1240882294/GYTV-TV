package com.gytv.tv;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * TV 端聚合搜索（v1.2.0 新增联想搜索）：
 *  - 输入时 300ms 防抖调用服务端 /api/search/suggestions?q= 拉取联想词，结果列表实时展示；
 *  - 点击联想词或直接点击搜索：调用 /api/search 聚合全部片源，按相关性排序；
 *  - 选择结果进入详情页（节目信息 + 评论 + 选集）；
 *  - v1.3.0 新增最近搜索历史（本地保存最多 12 条，输入为空时展示，长按清空）。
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
    private static final String PREF_NAME = "gytv_tv_prefs";
    private static final String KEY_SEARCH_HISTORY = "search_history";
    private static final int MAX_HISTORY = 12;

    private ServerClient client;
    private EditText etQuery;
    private TextView tvStatus;
    private TextView tvSuggestTitle;
    private ListView lvResults;
    private ListView lvSuggestions;

    private final List<SearchItem> items = new ArrayList<SearchItem>();
    private ItemAdapter adapter;

    private final List<String> suggestions = new ArrayList<String>();
    private final List<String> history = new ArrayList<String>();
    private SuggestAdapter suggestAdapter;
    private boolean showingHistory = false;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable pendingSuggest;
    private int suggestSeq = 0;
    private boolean showingSuggestions = false;
    private boolean selectingSuggestion = false;

    // 微信扫码投屏输入（点击搜索框后在软键盘上方弹出二维码，手机扫码输入文字投送到电视）
    private View qrOverlay;
    private QrCodeView qrView;
    private TextView tvQrUrl;
    private boolean qrShown = false;
    private RemoteInputServer remoteInput;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        client = new ServerClient(this);
        setContentView(R.layout.activity_search);
        TvAnim.fadeIn(findViewById(R.id.root_search), 0L, 240L);

        etQuery = (EditText) findViewById(R.id.et_query);
        qrOverlay = findViewById(R.id.qr_overlay);
        qrView = (QrCodeView) findViewById(R.id.qr_view);
        tvQrUrl = (TextView) findViewById(R.id.tv_qr_url);
        View qrCard = findViewById(R.id.qr_card);
        if (qrCard != null) {
            qrCard.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    hideQrPanel();
                }
            });
        }
        remoteInput = new RemoteInputServer(this, new RemoteInputServer.Listener() {
            @Override
            public void onText(final String text) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        applyRemoteText(text);
                    }
                });
            }
        });
        remoteInput.start();
        tvStatus = (TextView) findViewById(R.id.tv_status);
        tvSuggestTitle = (TextView) findViewById(R.id.tv_suggest_title);
        lvResults = (ListView) findViewById(R.id.lv_results);
        lvSuggestions = (ListView) findViewById(R.id.lv_suggestions);
        Button btnSearch = (Button) findViewById(R.id.btn_do_search);
        adapter = new ItemAdapter();
        lvResults.setAdapter(adapter);
        suggestAdapter = new SuggestAdapter();
        lvSuggestions.setAdapter(suggestAdapter);

        TvAnim.focusScale(btnSearch);
        TvAnim.focusScale(findViewById(R.id.btn_back));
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
        lvSuggestions.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                if (showingHistory) {
                    history.clear();
                    saveHistory();
                    hideSuggestions();
                    Toast.makeText(SearchActivity.this, "已清空搜索历史", Toast.LENGTH_SHORT).show();
                    return true;
                }
                return false;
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
                    showHistory();
                    return;
                }
                if (showingHistory) {
                    hideSuggestions();
                }
                scheduleSuggestions(q);
            }
        });
        // 搜索页打开即展示二维码；点击/触摸/聚焦搜索框也会重新弹出。
        // 注意：EditText 首次点击常被软键盘聚焦消费，仅靠 OnClickListener 不一定会回调，
        // 因此同时监听 ACTION_UP 与焦点变化，保证电视遥控/触屏都能弹出。
        etQuery.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showQrPanel();
            }
        });
        etQuery.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (event != null && event.getAction() == MotionEvent.ACTION_UP) {
                    showQrPanel();
                }
                return false;
            }
        });
        etQuery.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                if (hasFocus) {
                    showQrPanel();
                }
            }
        });
        etQuery.requestFocus();
        showHistory();
        showQrPanel();
    }

    // ==================== 微信扫码投屏输入 ====================

    /** 点击搜索框：在软键盘上方弹出一枚二维码，手机微信扫码后可远程输入片名。 */
    private void showQrPanel() {
        if (qrOverlay == null || qrView == null || remoteInput == null) {
            return;
        }
        if (!remoteInput.isRunning() && !remoteInput.start()) {
            Toast.makeText(this, "远程输入服务启动失败，请检查网络后重试", Toast.LENGTH_SHORT).show();
            return;
        }
        String url = remoteInput.buildUrl();
        if (url.length() == 0) {
            Toast.makeText(this, "未检测到局域网地址，请先连接网络", Toast.LENGTH_SHORT).show();
            return;
        }
        qrView.setContent(url);
        if (tvQrUrl != null) {
            tvQrUrl.setText(url);
        }
        qrShown = true;
        qrOverlay.setVisibility(View.VISIBLE);
        qrOverlay.setAlpha(0f);
        qrOverlay.animate().setListener(null).alpha(1f).setDuration(160).start();
    }

    private void hideQrPanel() {
        if (!qrShown && (qrOverlay == null || qrOverlay.getVisibility() != View.VISIBLE)) {
            return;
        }
        qrShown = false;
        if (qrOverlay != null) {
            qrOverlay.animate().setListener(null).cancel();
            qrOverlay.setAlpha(1f);
            qrOverlay.setVisibility(View.GONE);
        }
    }

    /** 收到手机投送的文字：填入搜索框并立即聚合搜索。 */
    private void applyRemoteText(String text) {
        if (text == null || text.trim().length() == 0 || isFinishing()) {
            return;
        }
        String q = text.trim();
        hideQrPanel();
        selectingSuggestion = true;
        etQuery.setText(q);
        etQuery.setSelection(etQuery.getText().length());
        selectingSuggestion = false;
        hideSuggestions();
        Toast.makeText(this, "已接收手机输入：" + q, Toast.LENGTH_SHORT).show();
        runSearch();
    }

    @Override
    public void onBackPressed() {
        if (qrShown) {
            hideQrPanel();
            return;
        }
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
                            showingHistory = false;
                            tvSuggestTitle.setText(R.string.title_search_suggestions);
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
        showingHistory = false;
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

    private void loadHistory() {
        history.clear();
        try {
            SharedPreferences prefs = getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
            String raw = prefs.getString(KEY_SEARCH_HISTORY, "[]");
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length() && history.size() < MAX_HISTORY; i++) {
                String term = arr.optString(i, "").trim();
                if (term.length() > 0 && !history.contains(term)) {
                    history.add(term);
                }
            }
        } catch (Exception ignored) {
        }
    }

    private void saveHistory() {
        try {
            JSONArray arr = new JSONArray();
            for (int i = 0; i < history.size() && i < MAX_HISTORY; i++) {
                arr.put(history.get(i));
            }
            getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
                    .putString(KEY_SEARCH_HISTORY, arr.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    private void rememberQuery(String query) {
        String term = query == null ? "" : query.trim();
        if (term.length() == 0) {
            return;
        }
        loadHistory();
        history.remove(term);
        history.add(0, term);
        while (history.size() > MAX_HISTORY) {
            history.remove(history.size() - 1);
        }
        saveHistory();
    }

    @Override
    protected void onDestroy() {
        if (remoteInput != null) {
            remoteInput.stop();
        }
        super.onDestroy();
    }

    private void showHistory() {
        loadHistory();
        if (history.isEmpty()) {
            hideSuggestions();
            return;
        }
        suggestions.clear();
        suggestions.addAll(history);
        suggestAdapter.notifyDataSetChanged();
        showingHistory = true;
        showingSuggestions = true;
        tvSuggestTitle.setText("最近搜索（点击直接搜索 · 长按清空）");
        tvSuggestTitle.setVisibility(View.VISIBLE);
        lvSuggestions.setVisibility(View.VISIBLE);
        lvResults.setVisibility(View.GONE);
    }

    private void runSearch() {
        hideQrPanel();
        hideSuggestions();
        final String q = etQuery.getText().toString().trim();
        if (q.length() == 0) {
            tvStatus.setText("请输入片名");
            return;
        }
        rememberQuery(q);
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
            TvAnim.focusScale(tv);
            TvAnim.pressScale(tv);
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
            TvAnim.focusScale(v);
            TvAnim.pressScale(v);
            return v;
        }
    }
}
