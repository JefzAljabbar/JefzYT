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

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.resource.bitmap.RoundedCorners;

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
            public View getView(int i, View cv, ViewGroup p) {
                Video it = items.get(i);
                LinearLayout card = new LinearLayout(MainActivity.this);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setPadding(dp(8), dp(8), dp(8), dp(8));
                card.setBackground(Net.pane(18, d));
                ImageView iv = new ImageView(MainActivity.this);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                int w = getResources().getDisplayMetrics().widthPixels - dp(56);
                card.addView(iv, new LinearLayout.LayoutParams(-1, w * 9 / 16));
                if (!it.thumb.isEmpty())
                    Glide.with(MainActivity.this).load(it.thumb).transform(new RoundedCorners(dp(12))).into(iv);
                TextView t = new TextView(MainActivity.this);
                t.setText(it.title); t.setTextColor(0xFFFFFFFF); t.setTextSize(15);
                t.setMaxLines(2); t.setPadding(dp(4), dp(8), dp(4), 0);
                card.addView(t);
                TextView s = new TextView(MainActivity.this);
                s.setText(it.channel); s.setTextColor(0xFFBCD6E8); s.setTextSize(12);
                s.setPadding(dp(4), dp(2), dp(4), 0);
                card.addView(s);
                return card;
            }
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
                StreamInfoItem s = (StreamInfoItem) i;
                String th = s.getThumbnails().isEmpty() ? "" : s.getThumbnails().get(s.getThumbnails().size() - 1).getUrl();
                r.add(new Video(s.getUrl().replaceAll(".*v=", ""), s.getName(), s.getUploaderName(), th));
            }
            return r;
        });
    }

    private interface Job { List<Video> go() throws Exception; }

    private void run(final Job j) {
        new Thread(() -> {
            try {
                final List<Video> r = j.go();
                runOnUiThread(() -> { items.clear(); items.addAll(r); adapter.notifyDataSetChanged(); });
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, "Gagal memuat: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }).start();
    }
}
