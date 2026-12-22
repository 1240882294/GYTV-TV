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
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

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
        String poster;
        String doubanId;
        int episodesCount;
    }

    /** 列表展示行：聚合模式为同名同年合并后的分组，全部模式为单个片源。 */
    static final class DisplayItem {
        String title;
        String year;
        String poster;
        String meta;
        String sourcesText;
        String source;
        String id;
        String doubanId;
        boolean aggregate;
    }

    private static final long SUGGEST_DEBOUNCE_MS = 300L;
    /** 聚合搜索要等待服务端查询全部片源，首次冷聚合可能超过 15 秒，普通接口超时会误报“搜索失败”。 */
    private static final int SEARCH_TIMEOUT_MS = 45000;
    private static final int SEARCH_RETRY_TIMEOUT_MS = 30000;
    private static final long SEARCH_RETRY_DELAY_MS = 600L;
    private static final String PREF_NAME = "gytv_tv_prefs";
    private static final String KEY_SEARCH_HISTORY = "search_history";
    private static final String KEY_AGGREGATE = "default_aggregate_search";
    private static final int MAX_HISTORY = 12;
    private int searchSeq = 0;

    private ServerClient client;
    private EditText etQuery;
    private TextView tvStatus;
    private TextView tvSuggestTitle;
    private ListView lvResults;
    private ListView lvSuggestions;
    private Button btnAggregate;

    private final List<SearchItem> rawItems = new ArrayList<SearchItem>();
    private final List<DisplayItem> items = new ArrayList<DisplayItem>();
    private boolean aggregateOn = true;
    private String lastQuery = "";
    private String lastNormalizedQuery = "";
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
        AppLog.init(this, ServerClient.versionName(this));
        AppLog.i("Search", "打开搜索页");
        client = new ServerClient(this);
                setContentView(R.layout.activity_search);
        LiquidBackdropDrawable.apply(findViewById(R.id.root_search));
        LiquidGlass.apply(findViewById(R.id.btn_back), 20f, LiquidGlassDrawable.STYLE_GLASS, 3f, true);
        LiquidGlass.apply(findViewById(R.id.et_query), 22f, LiquidGlassDrawable.STYLE_GLASS, 4f, true);
        LiquidGlass.apply(findViewById(R.id.btn_do_search), 20f, LiquidGlassDrawable.STYLE_BLUE, 3f, true);
        LiquidGlass.apply(findViewById(R.id.btn_aggregate), 20f, LiquidGlassDrawable.STYLE_TEAL, 3f, false);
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
        btnAggregate = (Button) findViewById(R.id.btn_aggregate);
        aggregateOn = getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_AGGREGATE, true);
        updateAggregateButton();
        if (btnAggregate != null) {
            TvAnim.focusScale(btnAggregate);
            TvAnim.pressScale(btnAggregate);
            btnAggregate.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    aggregateOn = !aggregateOn;
                    getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
                            .putBoolean(KEY_AGGREGATE, aggregateOn).apply();
                    updateAggregateButton();
                    rebuildDisplay();
                }
            });
        }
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
                DisplayItem item = items.get(position);
                Intent intent = new Intent(SearchActivity.this, DetailActivity.class);
                intent.putExtra("title", item.title);
                intent.putExtra("year", item.year);
                intent.putExtra("poster", item.poster);
                if (item.aggregate) {
                    // 聚合卡片与 Web 一致：进入详情后按片名+年份聚合匹配并优选播放源
                    if (item.doubanId != null && item.doubanId.length() > 0) {
                        intent.putExtra("douban_id", item.doubanId);
                    }
                } else {
                    intent.putExtra("source", item.source);
                    intent.putExtra("id", item.id);
                }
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

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void updateAggregateButton() {
        if (btnAggregate == null) {
            return;
        }
        btnAggregate.setText(aggregateOn ? "聚合：开" : "聚合：关");
        btnAggregate.setBackgroundResource(aggregateOn ? R.drawable.btn_primary_bg : R.drawable.btn_ghost_bg);
    }

    private static String lowerTrim(String s) {
        return s == null ? "" : s.trim().toLowerCase(Locale.ROOT);
    }

    private static String stripSpaces(String s) {
        return s == null ? "" : s.replaceAll("\\s+", "");
    }

    private static boolean containsCharsInOrder(String titleNoSpace, String keywordNoSpace) {
        if (keywordNoSpace.length() == 0) {
            return true;
        }
        int ki = 0;
        for (int i = 0; i < titleNoSpace.length() && ki < keywordNoSpace.length(); i++) {
            if (titleNoSpace.charAt(i) == keywordNoSpace.charAt(ki)) {
                ki++;
            }
        }
        return ki == keywordNoSpace.length();
    }

    /** 与 Web 端 aggregatedResults 相同的相关性过滤：标题包含关键词或按顺序包含关键词全部字符。 */
    private static boolean isRelevant(SearchItem item, String q, String qNoSpace, String nq, String nqNoSpace) {
        if (item == null || item.title == null || item.title.length() == 0) {
            return false;
        }
        String title = lowerTrim(item.title);
        String titleNoSpace = stripSpaces(title);
        if (q.length() > 0 && title.contains(q)) {
            return true;
        }
        if (qNoSpace.length() > 0 && titleNoSpace.contains(qNoSpace)) {
            return true;
        }
        if (nq.length() > 0 && title.contains(nq)) {
            return true;
        }
        if (nqNoSpace.length() > 0 && titleNoSpace.contains(nqNoSpace)) {
            return true;
        }
        if (qNoSpace.length() > 0 && containsCharsInOrder(titleNoSpace, qNoSpace)) {
            return true;
        }
        return !nq.equals(q) && nqNoSpace.length() > 0 && containsCharsInOrder(titleNoSpace, nqNoSpace);
    }

    private String buildAggregateMeta(String year, int episodes, int sourceCount) {
        StringBuilder sb = new StringBuilder();
        if (year != null && year.length() > 0 && !"unknown".equals(year)) {
            sb.append(year).append(" · ");
        }
        sb.append(sourceCount).append(" 个播放源");
        if (episodes > 0) {
            sb.append(" · 共 ").append(episodes).append(" 集");
        }
        return sb.toString();
    }

    /**
     * 与 Web 端一致的聚合：按「标题(去空格)-年份-类型(1集=电影/多集=剧集)」分组，
     * 集数取组内出现次数最多的非零集数，播放源去重列出，豆瓣 ID 取出现最多的有效值。
     */
    private List<DisplayItem> buildAggregated(List<SearchItem> source, String query, String normalizedQuery) {
        List<DisplayItem> out = new ArrayList<DisplayItem>();
        String q = lowerTrim(query);
        String qNoSpace = stripSpaces(q);
        String nq = lowerTrim(normalizedQuery);
        if (nq.length() == 0) {
            nq = q;
        }
        String nqNoSpace = stripSpaces(nq);
        LinkedHashMap<String, List<SearchItem>> map = new LinkedHashMap<String, List<SearchItem>>();
        for (SearchItem item : source) {
            if (!isRelevant(item, q, qNoSpace, nq, nqNoSpace)) {
                continue;
            }
            String titleKey = stripSpaces(item.title == null ? "" : item.title);
            String yearKey = (item.year == null || item.year.length() == 0) ? "unknown" : item.year;
            String typeKey = item.episodesCount == 1 ? "movie" : "tv";
            String key = titleKey + "-" + yearKey + "-" + typeKey;
            List<SearchItem> group = map.get(key);
            if (group == null) {
                group = new ArrayList<SearchItem>();
                map.put(key, group);
            }
            group.add(item);
        }
        for (Map.Entry<String, List<SearchItem>> e : map.entrySet()) {
            List<SearchItem> group = e.getValue();
            if (group.isEmpty()) {
                continue;
            }
            LinkedHashMap<Integer, Integer> countMap = new LinkedHashMap<Integer, Integer>();
            for (SearchItem it : group) {
                if (it.episodesCount > 0) {
                    Integer c = countMap.get(it.episodesCount);
                    countMap.put(it.episodesCount, c == null ? 1 : c + 1);
                }
            }
            int episodes = 0;
            int maxCount = 0;
            for (Map.Entry<Integer, Integer> ce : countMap.entrySet()) {
                if (ce.getValue() > maxCount) {
                    maxCount = ce.getValue();
                    episodes = ce.getKey();
                }
            }
            LinkedHashSet<String> names = new LinkedHashSet<String>();
            String poster = "";
            LinkedHashMap<String, Integer> doubanCounts = new LinkedHashMap<String, Integer>();
            for (SearchItem it : group) {
                if (it.sourceName != null && it.sourceName.trim().length() > 0) {
                    names.add(it.sourceName.trim());
                }
                if (poster.length() == 0 && it.poster != null && it.poster.trim().length() > 0) {
                    poster = it.poster.trim();
                }
                String d = it.doubanId == null ? "" : it.doubanId.trim();
                if (d.length() > 0 && !"0".equals(d)) {
                    Integer dc = doubanCounts.get(d);
                    doubanCounts.put(d, dc == null ? 1 : dc + 1);
                }
            }
            String doubanId = "";
            int dMax = 0;
            for (Map.Entry<String, Integer> de : doubanCounts.entrySet()) {
                if (de.getValue() > dMax) {
                    dMax = de.getValue();
                    doubanId = de.getKey();
                }
            }
            StringBuilder sources = new StringBuilder();
            for (String name : names) {
                if (sources.length() > 0) {
                    sources.append(" / ");
                }
                sources.append(name);
            }
            SearchItem first = group.get(0);
            DisplayItem d = new DisplayItem();
            d.aggregate = true;
            d.title = first.title;
            d.year = first.year;
            d.poster = poster;
            d.doubanId = doubanId;
            d.meta = buildAggregateMeta(d.year, episodes, names.size());
            d.sourcesText = sources.length() == 0 ? "" : "播放源：" + sources;
            out.add(d);
        }
        return out;
    }

    private DisplayItem fromRawItem(SearchItem item) {
        DisplayItem d = new DisplayItem();
        d.aggregate = false;
        d.title = item.title;
        d.year = item.year;
        d.poster = item.poster;
        d.source = item.source;
        d.id = item.id;
        d.doubanId = item.doubanId;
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
        d.meta = sb.toString();
        d.sourcesText = "";
        return d;
    }

    private void rebuildDisplay() {
        items.clear();
        int rawCount = rawItems.size();
        if (rawCount == 0) {
            adapter.notifyDataSetChanged();
            return;
        }
        if (aggregateOn) {
            List<DisplayItem> groups = buildAggregated(rawItems, lastQuery, lastNormalizedQuery);
            items.addAll(groups);
            if (groups.isEmpty()) {
                tvStatus.setText("聚合模式下没有相关结果（可关闭「聚合」查看全部 " + rawCount + " 条）");
            } else {
                tvStatus.setText("聚合模式：共 " + groups.size() + " 组 / 原始 " + rawCount
                        + " 条（同名同年合并，点击进入优选播放）");
            }
        } else {
            for (SearchItem it : rawItems) {
                items.add(fromRawItem(it));
            }
            tvStatus.setText("全部结果模式：共 " + rawCount + " 条（点击「聚合」合并同名同年的多源结果）");
        }
        adapter.notifyDataSetChanged();
    }

    /** 首次搜索失败后是否值得自动重试一次（超时/断网/5xx/429 重试，401/403/404 等直接提示）。 */
    private static boolean shouldRetrySearch(Exception e) {
        if (e instanceof java.net.UnknownHostException) {
            return false;
        }
        if (e instanceof ServerClient.ApiException) {
            int code = ((ServerClient.ApiException) e).code;
            return code >= 500 || code == 408 || code == 429;
        }
        return true;
    }

    private static String describeSearchError(Exception e) {
        if (e == null) {
            return "网络错误";
        }
        if (e instanceof java.net.SocketTimeoutException) {
            return "服务器聚合片源超时，请检查网络后重试";
        }
        if (e instanceof ServerClient.ApiException && ((ServerClient.ApiException) e).code == 401) {
            return "登录已过期，请重新登录";
        }
        return ServerClient.describeError(e, "网络错误");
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
        final int seq = ++searchSeq;
        final long searchStartAt = System.currentTimeMillis();
        AppLog.i("Search", "开始搜索 q=" + q);
        tvStatus.setText("正在聚合搜索所有片源（首次聚合可能稍慢，请稍候）…");
        rawItems.clear();
        items.clear();
        adapter.notifyDataSetChanged();
        new Thread(new Runnable() {
            @Override
            public void run() {
                Exception lastError = null;
                for (int attempt = 0; attempt < 2; attempt++) {
                    if (seq != searchSeq || isFinishing()) {
                        return;
                    }
                    try {
                        int timeout = attempt == 0 ? SEARCH_TIMEOUT_MS : SEARCH_RETRY_TIMEOUT_MS;
                        final JSONObject root = client.getJson(
                                "/api/search?q=" + ServerClient.enc(q) + "&adfilter=server", timeout);
                        final JSONArray results = root.optJSONArray("results");
                        final String normalized = root.optString("normalizedQuery", q);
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
                                item.poster = o.optString("poster", "");
                                item.doubanId = o.optString("douban_id", o.optString("doubanId", ""));
                                JSONArray eps = o.optJSONArray("episodes");
                                item.episodesCount = eps == null ? 0 : eps.length();
                                if (item.title.length() > 0) {
                                    parsed.add(item);
                                }
                            }
                        }
                        AppLog.i("Search", "搜索成功 \"" + q + "\" 结果 " + parsed.size() + " 条 "
                                + (System.currentTimeMillis() - searchStartAt) + "ms"
                                + (attempt > 0 ? " 重试=1" : ""));
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                if (seq != searchSeq || isFinishing()) {
                                    return;
                                }
                                rawItems.clear();
                                rawItems.addAll(parsed);
                                lastQuery = q;
                                lastNormalizedQuery = normalized;
                                if (rawItems.isEmpty()) {
                                    items.clear();
                                    adapter.notifyDataSetChanged();
                                    tvStatus.setText("没有找到相关结果，换个关键词试试");
                                    return;
                                }
                                rebuildDisplay();
                                if (!items.isEmpty()) {
                                    lvResults.requestFocus();
                                }
                            }
                        });
                        return;
                    } catch (final Exception e) {
                        lastError = e;
                        if (attempt == 0 && shouldRetrySearch(e)) {
                            runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    if (seq == searchSeq && !isFinishing()) {
                                        tvStatus.setText("首次搜索响应较慢，正在自动重试…");
                                    }
                                }
                            });
                            try {
                                Thread.sleep(SEARCH_RETRY_DELAY_MS);
                            } catch (InterruptedException ie) {
                                return;
                            }
                            continue;
                        }
                        break;
                    }
                }
                final Exception e = lastError;
                AppLog.w("Search", "搜索失败 \"" + q + "\" "
                        + (System.currentTimeMillis() - searchStartAt) + "ms: " + describeSearchError(e));
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (seq != searchSeq || isFinishing()) {
                            return;
                        }
                        tvStatus.setText("搜索失败：" + describeSearchError(e));
                    }
                });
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
                v = LayoutInflater.from(SearchActivity.this).inflate(R.layout.item_search_result, parent, false);
            }
            DisplayItem item = items.get(position);
            TextView title = (TextView) v.findViewById(R.id.tv_item_title);
            TextView meta = (TextView) v.findViewById(R.id.tv_item_meta);
            TextView sources = (TextView) v.findViewById(R.id.tv_item_sources);
            ImageView poster = (ImageView) v.findViewById(R.id.iv_search_poster);
            title.setText(item.title);
            ImageLoader.load(SearchActivity.this, client, item.poster, poster, dp(64), dp(96));
            meta.setText(item.meta);
            if (sources != null) {
                if (item.sourcesText != null && item.sourcesText.length() > 0) {
                    sources.setText(item.sourcesText);
                    sources.setVisibility(View.VISIBLE);
                } else {
                    sources.setVisibility(View.GONE);
                }
            }
            return v;
        }
    }
}
