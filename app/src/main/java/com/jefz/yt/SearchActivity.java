package com.jefz.yt;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;

import org.json.JSONArray;

import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;

import okhttp3.Request;
import okhttp3.Response;

/** Pencarian: riwayat + saran saat mengetik (seperti YouTube), lalu hasil dengan scroll tanpa batas. */
public class SearchActivity extends Activity {
    private final List<String> sugg = new ArrayList<>();
    private BaseAdapter sa;
    private ListView sl;
    private FeedList fl;
    private EditText q;
    private final Handler h = new Handler(Looper.getMainLooper());
    private Runnable pending;
    private float d;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Net.init();
        d = getResources().getDisplayMetrics().density;
        final int p = Math.round(12 * d);

        FrameLayout stack = new FrameLayout(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFitsSystemWindows(true);
        root.setPadding(p, p / 2, p, 0);

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackground(Net.pane(24, d));
        ImageView back = new ImageView(this);
        back.setImageResource(R.drawable.ic_back);
        back.setPadding(p, p, p, p);
        back.setOnClickListener(v -> finish());
        bar.addView(back, new LinearLayout.LayoutParams(Math.round(48 * d), Math.round(48 * d)));
        q = new EditText(this);
        q.setHint("Search JefzYT"); q.setHintTextColor(0xAAFFFFFF); q.setTextColor(JTheme.text());
        q.setBackground(null); q.setSingleLine(true); q.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        bar.addView(q, new LinearLayout.LayoutParams(0, -2, 1f));
        ImageView clear = new ImageView(this);
        clear.setImageResource(R.drawable.ic_close);
        clear.setPadding(p, p, p, p);
        clear.setOnClickListener(v -> { q.setText(""); showSuggest(); });
        bar.addView(clear, new LinearLayout.LayoutParams(Math.round(48 * d), Math.round(48 * d)));
        root.addView(bar, new LinearLayout.LayoutParams(-1, -2));

        FrameLayout body = new FrameLayout(this);
        sl = new ListView(this);
        sl.setDivider(null);
        sa = new BaseAdapter() {
            public int getCount() { return sugg.size(); }
            public Object getItem(int i) { return sugg.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i, View cv, ViewGroup g) {
                TextView t = new TextView(SearchActivity.this);
                t.setText(sugg.get(i)); t.setTextColor(JTheme.text()); t.setTextSize(16);
                t.setPadding(p, Math.round(14 * d), p, Math.round(14 * d));
                return t;
            }
        };
        sl.setAdapter(sa);
        sl.setOnItemClickListener((pp, v, i, id) -> { q.setText(sugg.get(i)); q.setSelection(q.length()); go(sugg.get(i)); });
        body.addView(sl, new FrameLayout.LayoutParams(-1, -1));
        fl = new FeedList(this, d);
        fl.lv.setPadding(0, p, 0, p);
        fl.sr.setVisibility(View.GONE);
        body.addView(fl.sr, new FrameLayout.LayoutParams(-1, -1));
        body.addView(fl.pb, fl.pbParams(d));
        root.addView(body, new LinearLayout.LayoutParams(-1, 0, 1f));
        stack.addView(root, new FrameLayout.LayoutParams(-1, -1));
        setContentView(Net.wrap(this, stack));

        q.setOnEditorActionListener((v, id, e) -> { go(q.getText().toString()); return true; });
        q.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { }
            public void afterTextChanged(Editable e) { showSuggest(); }
        });
        showSuggest();
        q.requestFocus();
        getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
    }

    private void go(String text) {
        text = text.trim();
        if (text.isEmpty()) return;
        Store.addSearch(this, text);
        InputMethodManager im = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        im.hideSoftInputFromWindow(q.getWindowToken(), 0);
        sl.setVisibility(View.GONE); fl.sr.setVisibility(View.VISIBLE);
        fl.load(FeedList.search(this, text, null));
    }

    private void showSuggest() {
        sl.setVisibility(View.VISIBLE); fl.sr.setVisibility(View.GONE);
        final String s = q.getText().toString().trim();
        sugg.clear();
        for (String x : Store.searches(this)) if (s.isEmpty() || x.toLowerCase().contains(s.toLowerCase())) sugg.add(x);
        sa.notifyDataSetChanged();
        if (pending != null) h.removeCallbacks(pending);
        if (s.isEmpty()) return;
        pending = () -> new Thread(() -> {
            try {
                Request r = new Request.Builder().url("https://suggestqueries.google.com/complete/search?client=firefox&ds=yt&hl=id&q="
                        + URLEncoder.encode(s, "UTF-8")).header("User-Agent", Net.UA).build();
                try (Response res = Net.CLIENT.newCall(r).execute()) {
                    JSONArray arr = new JSONArray(res.body().string()).getJSONArray(1);
                    final List<String> n = new ArrayList<>();
                    for (int i = 0; i < arr.length(); i++) n.add(arr.getString(i));
                    runOnUiThread(() -> {
                        if (!q.getText().toString().trim().equals(s)) return;
                        for (String x : n) if (!sugg.contains(x)) sugg.add(x);
                        sa.notifyDataSetChanged();
                    });
                }
            } catch (Throwable ignored) { }
        }).start();
        h.postDelayed(pending, 120);
    }
}
