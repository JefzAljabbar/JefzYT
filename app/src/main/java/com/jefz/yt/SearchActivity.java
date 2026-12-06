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
import org.json.JSONObject;

import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

import okhttp3.Request;
import okhttp3.Response;

/** Pencarian: riwayat + saran saat mengetik (seperti YouTube), lalu hasil dengan scroll tanpa batas. */
public class SearchActivity extends Activity {
    private final List<String> sugg = new ArrayList<>();
    private final Set<String> hist = new HashSet<>();   // saran yang berasal dari riwayat (akun Google / lokal)
    private BaseAdapter sa;
    private ListView sl;
    private FeedList fl;
    private EditText q;
    private TextView note;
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
        q.setHint("Search JefzYT"); q.setHintTextColor(JTheme.sub()); q.setTextColor(JTheme.text());
        q.setBackground(null); q.setSingleLine(true); q.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        bar.addView(q, new LinearLayout.LayoutParams(0, -2, 1f));
        ImageView clear = new ImageView(this);
        clear.setImageResource(R.drawable.ic_close);
        clear.setPadding(p, p, p, p);
        clear.setOnClickListener(v -> { q.setText(""); showSuggest(); });
        bar.addView(clear, new LinearLayout.LayoutParams(Math.round(48 * d), Math.round(48 * d)));
        root.addView(bar, new LinearLayout.LayoutParams(-1, -2));
        note = new TextView(this);   // info status riwayat akun Google
        note.setTextColor(JTheme.sub()); note.setTextSize(12);
        note.setPadding(p, p / 2, p, 0);
        note.setVisibility(View.GONE);
        root.addView(note, new LinearLayout.LayoutParams(-1, -2));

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
                t.setCompoundDrawablePadding(Math.round(16 * d));
                t.setGravity(Gravity.CENTER_VERTICAL);
                t.setCompoundDrawablesWithIntrinsicBounds(hist.contains(sugg.get(i)) ? R.drawable.ic_history : R.drawable.ic_search, 0, 0, 0);
                t.setCompoundDrawableTintList(android.content.res.ColorStateList.valueOf(JTheme.sub()));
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
        final String low = s.toLowerCase();
        final List<String> local = new ArrayList<>();
        for (String x : Store.searches(this)) if (s.isEmpty() || x.toLowerCase().contains(low)) local.add(x);
        applySuggest(new ArrayList<String>(), local, new ArrayList<String>(), s.isEmpty());
        if (pending != null) h.removeCallbacks(pending);
        final boolean in = Auth.loggedIn(this);
        note.setVisibility(s.isEmpty() && !in ? View.VISIBLE : View.GONE);
        if (s.isEmpty() && !in) { note.setText("Login untuk menampilkan riwayat pencarian akun Google"); return; }
        pending = () -> new Thread(() -> {
            final List<String> acct = new ArrayList<>(), pub = new ArrayList<>();
            final StringBuilder err = new StringBuilder();
            if (in) {   // riwayat & saran dari akun Google: endpoint kotak cari youtube.com, lalu InnerTube sebagai cadangan
                try { acct.addAll(Auth.accountSuggest(this, s)); }
                catch (Throwable e) { err.append(e.getMessage()); }
                if (acct.isEmpty()) {
                    try { collect(new JSONObject(Auth.raw(this, "search/get_search_suggestions", new JSONObject().put("input", s), false)), acct); }
                    catch (Throwable e) { if (err.length() == 0) err.append(e.getMessage()); }
                }
            }
            if (!s.isEmpty()) {   // saran umum Google
                try {
                    Request r = new Request.Builder().url("https://suggestqueries.google.com/complete/search?client=firefox&ds=yt&hl=id&q="
                            + URLEncoder.encode(s, "UTF-8")).header("User-Agent", Net.UA).build();
                    try (Response res = Net.CLIENT.newCall(r).execute()) {
                        JSONArray arr = new JSONArray(res.body().string()).getJSONArray(1);
                        for (int i = 0; i < arr.length(); i++) pub.add(arr.getString(i));
                    }
                } catch (Throwable ignored) { }
            }
            runOnUiThread(() -> {
                if (!q.getText().toString().trim().equals(s)) return;
                applySuggest(acct, local, pub, s.isEmpty());
                if (s.isEmpty() && in && acct.isEmpty()) { note.setText("Riwayat pencarian akun Google tidak tersedia" + (err.length() > 0 ? " (" + err + ")" : "")); note.setVisibility(View.VISIBLE); }
                else note.setVisibility(View.GONE);
            });
        }).start();
        h.postDelayed(pending, s.isEmpty() ? 0 : 120);
    }

    /** Susun daftar: akun Google dulu, lalu riwayat lokal, lalu saran umum (tanpa duplikat). */
    private void applySuggest(List<String> acct, List<String> local, List<String> pub, boolean emptyQuery) {
        sugg.clear(); hist.clear();
        Set<String> seen = new HashSet<>();
        for (String x : acct) if (seen.add(x.toLowerCase())) { sugg.add(x); if (emptyQuery) hist.add(x); }
        for (String x : local) if (seen.add(x.toLowerCase())) { sugg.add(x); hist.add(x); }
        for (String x : pub) if (seen.add(x.toLowerCase())) sugg.add(x);
        sa.notifyDataSetChanged();
    }

    /** Ambil teks semua searchSuggestionRenderer dari balasan InnerTube. */
    private static void collect(Object o, List<String> out) {
        if (o instanceof JSONObject) {
            JSONObject j = (JSONObject) o;
            JSONObject r = j.optJSONObject("searchSuggestionRenderer");
            if (r != null) {
                JSONObject sg = r.optJSONObject("suggestion");
                if (sg != null) {
                    String t = sg.optString("simpleText");
                    if (t.isEmpty()) {
                        JSONArray runs = sg.optJSONArray("runs");
                        StringBuilder sb = new StringBuilder();
                        if (runs != null) for (int i = 0; i < runs.length(); i++) sb.append(runs.optJSONObject(i).optString("text"));
                        t = sb.toString();
                    }
                    t = t.trim();
                    if (!t.isEmpty()) out.add(t);
                }
                return;
            }
            Iterator<String> k = j.keys();
            while (k.hasNext()) collect(j.opt(k.next()), out);
        } else if (o instanceof JSONArray) {
            JSONArray a = (JSONArray) o;
            for (int i = 0; i < a.length(); i++) collect(a.opt(i), out);
        }
    }
}
