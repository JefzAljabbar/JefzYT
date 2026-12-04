package com.jefz.yt;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.*;


import org.schabi.newpipe.extractor.InfoItem;
import org.schabi.newpipe.extractor.ServiceList;
import org.schabi.newpipe.extractor.search.SearchInfo;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {
    private final List<Video> items = new ArrayList<>();
    private BaseAdapter adapter;
    private TextView accountBtn;
    private float d;
    private boolean wasLoggedIn;
    private String mode = "home";

    private int dp(int v) { return Math.round(v * d); }

    private TextView chip(String t) {
        TextView c = new TextView(this);
        c.setText(t); c.setTextColor(0xFFFFFFFF); c.setGravity(Gravity.CENTER);
        c.setPadding(dp(8), dp(10), dp(8), dp(10));
        c.setBackground(Net.pane(20, d));
        return c;
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Net.init();
        d = getResources().getDisplayMetrics().density;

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
        accountBtn = chip("Login");
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, -2, 1f);
        tp.setMargins(dp(3), dp(10), dp(3), 0);
        tabs.addView(home, tp); tabs.addView(subs, tp); tabs.addView(accountBtn, tp);
        root.addView(tabs, new LinearLayout.LayoutParams(-1, -2));
        home.setOnClickListener(v -> { mode = "home"; reload(); });
        subs.setOnClickListener(v -> {
            if (!Auth.loggedIn(this)) { startActivity(new Intent(this, LoginActivity.class)); return; }
            mode = "subs"; reload();
        });
        accountBtn.setOnClickListener(v -> {
            if (Auth.loggedIn(this)) {
                Auth.logout(this); Toast.makeText(this, "Sudah logout", Toast.LENGTH_SHORT).show(); onResume();
            } else startActivity(new Intent(this, LoginActivity.class));
        });

        ListView lv = new ListView(this);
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
        root.addView(lv, new LinearLayout.LayoutParams(-1, 0, 1f));
        setContentView(Net.wrap(this, root));
        wasLoggedIn = Auth.loggedIn(this);
        reload();
    }

    @Override protected void onResume() {
        super.onResume();
        boolean in = Auth.loggedIn(this);
        accountBtn.setText(in ? "Logout" : "Login");
        if (in != wasLoggedIn) { wasLoggedIn = in; mode = "home"; reload(); }
    }

    private void reload() {
        boolean in = Auth.loggedIn(this);
        if (mode.equals("subs") && in) run(() -> Auth.browse(this, "FEsubscriptions"));
        else if (in) run(() -> Auth.browse(this, "FEwhat_to_watch"));
        else search("trending");
    }

    private void search(final String query) {
        if (query.trim().isEmpty()) return;
        run(() -> {
            SearchInfo si = SearchInfo.getInfo(ServiceList.YouTube, ServiceList.YouTube.getSearchQHFactory().fromQuery(query));
            List<Video> r = new ArrayList<>();
            for (InfoItem i : si.getRelatedItems()) if (i instanceof StreamInfoItem) {
                r.add(Cards.from((StreamInfoItem) i));
            }
            return r;
        });
    }

    private interface Job { List<Video> go() throws Throwable; }

    private void run(final Job j) {
        new Thread(() -> {
            try {
                final List<Video> r = j.go();
                runOnUiThread(() -> { items.clear(); items.addAll(r); adapter.notifyDataSetChanged(); });
            } catch (Throwable e) {
                runOnUiThread(() -> Toast.makeText(this, "Gagal memuat: " + e, Toast.LENGTH_LONG).show());
            }
        }).start();
    }
}
