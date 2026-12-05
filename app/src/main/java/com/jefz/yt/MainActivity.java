package com.jefz.yt;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.PorterDuff;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.*;

import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import org.json.JSONObject;
import org.schabi.newpipe.extractor.InfoItem;
import org.schabi.newpipe.extractor.ServiceList;
import org.schabi.newpipe.extractor.search.SearchInfo;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {
    private final List<Video> items = new ArrayList<>();
    private BaseAdapter adapter;
    private ListView lv;
    private SwipeRefreshLayout sr;
    private ProgressBar pb;
    private ImageView amb1, amb2;
    private TextView accountBtn, proxyBtn;
    private float d;
    private boolean wasLoggedIn;
    private String mode = "home", lastQuery = "";
    private String ambTop = "", ambBot = "", token, contEndpoint = "browse";
    private boolean loadingMore;

    private int dp(int v) { return Math.round(v * d); }

    private TextView chip(String t) {
        TextView c = new TextView(this);
        c.setText(t); c.setTextColor(0xFFFFFFFF); c.setGravity(Gravity.CENTER); c.setTextSize(13);
        c.setPadding(dp(4), dp(10), dp(4), dp(10));
        c.setBackground(Net.pane(20, d));
        return c;
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Net.init();
        d = getResources().getDisplayMetrics().density;

        // latar ambient: blur gabungan thumbnail yang sedang tampil (atas + bawah), ikut berubah saat scroll
        FrameLayout stack = new FrameLayout(this);
        amb1 = new ImageView(this); amb2 = new ImageView(this);
        amb2.setAlpha(0.5f);
        stack.addView(amb1, new FrameLayout.LayoutParams(-1, -1));
        stack.addView(amb2, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFitsSystemWindows(true);
        root.setPadding(dp(12), dp(8), dp(12), 0);

        final EditText q = new EditText(this);
        q.setHint("Cari video…");
        q.setHintTextColor(0xAAFFFFFF); q.setTextColor(0xFFFFFFFF);
        q.setSingleLine(true); q.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        q.setPadding(dp(16), dp(12), dp(16), dp(12));
        q.setBackground(Net.pane(24, d));
        q.setOnEditorActionListener((v, id, e) -> { search(q.getText().toString()); return true; });
        root.addView(q, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout tabs = new LinearLayout(this);
        TextView home = chip("Beranda"), subs = chip("Langganan");
        accountBtn = chip("Login"); proxyBtn = chip("Proxy");
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, -2, 1f);
        tp.setMargins(dp(3), dp(10), dp(3), 0);
        tabs.addView(home, tp); tabs.addView(subs, tp); tabs.addView(accountBtn, tp); tabs.addView(proxyBtn, tp);
        root.addView(tabs, new LinearLayout.LayoutParams(-1, -2));
        home.setOnClickListener(v -> {
            if (mode.equals("home") && !items.isEmpty()) { lv.smoothScrollToPosition(0); return; }
            mode = "home"; reload();
        });
        subs.setOnClickListener(v -> {
            if (!Auth.loggedIn(this)) { startActivity(new Intent(this, LoginActivity.class)); return; }
            mode = "subs"; reload();
        });
        accountBtn.setOnClickListener(v -> {
            if (Auth.loggedIn(this)) {
                Auth.logout(this); Toast.makeText(this, "Sudah logout", Toast.LENGTH_SHORT).show(); onResume();
            } else startActivity(new Intent(this, LoginActivity.class));
        });
        proxyBtn.setOnClickListener(v -> proxyDialog());

        lv = new ListView(this);
        lv.setDivider(null); lv.setDividerHeight(dp(12));
        lv.setClipToPadding(false); lv.setPadding(0, dp(12), 0, dp(12));
        adapter = new BaseAdapter() {
            public int getCount() { return items.size(); }
            public Object getItem(int i) { return items.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i, View cv, ViewGroup p) { return Cards.card(MainActivity.this, items.get(i), d); }
        };
        lv.setAdapter(adapter);
        lv.setOnItemClickListener((p, v, i, id) ->
                startActivity(new Intent(this, PlayerActivity.class).setData(Uri.parse(items.get(i).url()))));
        lv.setOnScrollListener(new AbsListView.OnScrollListener() {
            public void onScrollStateChanged(AbsListView v, int s) { }
            public void onScroll(AbsListView v, int first, int vis, int total) {
                updateAmbient(first, first + vis - 1);
                if (token != null && !loadingMore && total > 0 && first + vis >= total - 3) more();
            }
        });
        sr = new SwipeRefreshLayout(this);
        sr.setColorSchemeColors(0xFFFFFFFF);
        sr.setProgressBackgroundColorSchemeColor(0x66062A44);
        sr.setOnRefreshListener(this::reload);
        sr.addView(lv, new ViewGroup.LayoutParams(-1, -1));
        root.addView(sr, new LinearLayout.LayoutParams(-1, 0, 1f));
        stack.addView(root, new FrameLayout.LayoutParams(-1, -1));

        pb = new ProgressBar(this);
        pb.getIndeterminateDrawable().setColorFilter(0xFFFFFFFF, PorterDuff.Mode.SRC_IN);
        stack.addView(pb, new FrameLayout.LayoutParams(dp(44), dp(44), Gravity.CENTER));

        setContentView(Net.wrap(this, stack));
        wasLoggedIn = Auth.loggedIn(this);
        reload();
    }

    private void updateAmbient(int first, int last) {
        if (items.isEmpty()) return;
        int a = Math.max(0, Math.min(first, items.size() - 1));
        int z = Math.max(0, Math.min(last, items.size() - 1));
        String t = items.get(a).thumb, bt = items.get(z).thumb;
        if (!t.equals(ambTop)) { ambTop = t; Cards.blur(this, t, amb1); }
        if (!bt.equals(ambBot)) { ambBot = bt; Cards.blur(this, bt, amb2); }
    }

    @Override protected void onResume() {
        super.onResume();
        boolean in = Auth.loggedIn(this);
        accountBtn.setText(in ? "Logout" : "Login");
        proxyBtn.setText(TrojanProxy.port > 0 ? "Proxy ✓" : "Proxy");
        if (in != wasLoggedIn) { wasLoggedIn = in; mode = "home"; reload(); }
    }

    private void proxyDialog() {
        final EditText e = new EditText(this);
        e.setHint("trojan://…"); e.setTextSize(12);
        e.setMinLines(3); e.setText(TrojanProxy.link(this));
        new AlertDialog.Builder(this).setTitle("Proxy Trojan (opsional)")
            .setMessage("Tempel link trojan:// (type=ws). Disimpan hanya di HP ini dan dipakai untuk semua koneksi JefzYT. Kosongkan lalu Simpan untuk mematikan.")
            .setView(e)
            .setPositiveButton("Simpan", (dlg, w) -> {
                TrojanProxy.save(this, e.getText().toString().trim());
                String err = TrojanProxy.apply(this);
                Toast.makeText(this, err != null ? "Proxy error: " + err : (TrojanProxy.port > 0 ? "Proxy aktif" : "Proxy dimatikan"), Toast.LENGTH_LONG).show();
                onResume(); reload();
            })
            .setNegativeButton("Batal", null).show();
    }

    private void reload() {
        boolean in = Auth.loggedIn(this);
        if (mode.equals("search")) search(lastQuery);
        else if (mode.equals("subs") && in) { contEndpoint = "browse"; run(() -> Auth.browse(this, "FEsubscriptions")); }
        else if (in) { contEndpoint = "browse"; run(() -> Auth.browse(this, "FEwhat_to_watch")); }
        else { lastQuery = "trending"; doSearch("trending"); }
    }

    private void search(final String query) {
        if (query.trim().isEmpty()) return;
        mode = "search"; lastQuery = query;
        doSearch(query);
    }

    private void doSearch(final String query) {
        contEndpoint = "search";
        run(() -> {
            try {
                Auth.Page p = Auth.page(this, "search", new JSONObject().put("query", query));
                if (!p.items.isEmpty()) return p;
            } catch (Throwable ignored) { }
            // cadangan: pencarian lewat NewPipeExtractor (tanpa scroll tanpa batas)
            SearchInfo si = SearchInfo.getInfo(ServiceList.YouTube, ServiceList.YouTube.getSearchQHFactory().fromQuery(query));
            List<Video> r = new ArrayList<>();
            for (InfoItem i : si.getRelatedItems()) if (i instanceof StreamInfoItem) r.add(Cards.from((StreamInfoItem) i));
            return Auth.pageOf(r, null);
        });
    }

    private void more() {
        loadingMore = true;
        final String tk = token;
        new Thread(() -> {
            try {
                final Auth.Page p = Auth.page(this, contEndpoint, new JSONObject().put("continuation", tk));
                runOnUiThread(() -> {
                    java.util.Set<String> have = new java.util.HashSet<>();
                    for (Video v : items) have.add(v.id);
                    for (Video v : p.items) if (have.add(v.id)) items.add(v);
                    token = p.next; adapter.notifyDataSetChanged(); loadingMore = false;
                });
            } catch (Throwable e) { runOnUiThread(() -> { token = null; loadingMore = false; }); }
        }).start();
    }

    private interface Job { Auth.Page go() throws Throwable; }

    private void run(final Job j) {
        if (items.isEmpty()) pb.setVisibility(View.VISIBLE);
        token = null;
        new Thread(() -> {
            try {
                final Auth.Page pg = j.go();
                runOnUiThread(() -> {
                    items.clear(); items.addAll(pg.items); token = pg.next; adapter.notifyDataSetChanged();
                    lv.setSelection(0); ambTop = ""; ambBot = "";
                    lv.post(() -> updateAmbient(0, Math.max(0, lv.getLastVisiblePosition())));
                    pb.setVisibility(View.GONE); sr.setRefreshing(false);
                });
            } catch (Throwable e) {
                runOnUiThread(() -> {
                    pb.setVisibility(View.GONE); sr.setRefreshing(false);
                    Toast.makeText(this, "Gagal memuat: " + e, Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }
}
