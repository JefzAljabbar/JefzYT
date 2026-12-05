package com.jefz.yt;

import android.app.Activity;
import android.content.Intent;
import android.graphics.PorterDuff;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Daftar video sebuah channel (tab Video) dengan scroll tanpa batas. */
public class ChannelActivity extends Activity {
    private final List<Video> items = new ArrayList<>();
    private BaseAdapter adapter;
    private ProgressBar pb;
    private String token, channelId;
    private boolean loading;
    private float d;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Net.init();
        d = getResources().getDisplayMetrics().density;
        channelId = getIntent().getStringExtra("id");
        String name = getIntent().getStringExtra("name");

        FrameLayout stack = new FrameLayout(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFitsSystemWindows(true);
        int p = Math.round(12 * d);
        root.setPadding(p, p / 2, p, 0);
        TextView t = new TextView(this);
        t.setText(name == null ? "Channel" : name); t.setTextColor(0xFFFFFFFF); t.setTextSize(20);
        t.setPadding(p, p, p, p); t.setBackground(Net.pane(20, d));
        root.addView(t, new LinearLayout.LayoutParams(-1, -2));
        ListView lv = new ListView(this);
        lv.setDivider(null); lv.setDividerHeight(p);
        lv.setClipToPadding(false); lv.setPadding(0, p, 0, p);
        adapter = new BaseAdapter() {
            public int getCount() { return items.size(); }
            public Object getItem(int i) { return items.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i, View cv, ViewGroup g) { return Cards.card(ChannelActivity.this, items.get(i), d); }
        };
        lv.setAdapter(adapter);
        lv.setOnItemClickListener((pp, v, i, id) ->
                startActivity(new Intent(this, PlayerActivity.class).setData(Uri.parse(items.get(i).url()))));
        lv.setOnScrollListener(new AbsListView.OnScrollListener() {
            public void onScrollStateChanged(AbsListView v, int s) { }
            public void onScroll(AbsListView v, int first, int vis, int total) {
                if (token != null && !loading && first + vis >= total - 3) load();
            }
        });
        root.addView(lv, new LinearLayout.LayoutParams(-1, 0, 1f));
        stack.addView(root, new FrameLayout.LayoutParams(-1, -1));
        pb = new ProgressBar(this);
        pb.getIndeterminateDrawable().setColorFilter(0xFFFFFFFF, PorterDuff.Mode.SRC_IN);
        stack.addView(pb, new FrameLayout.LayoutParams(Math.round(44 * d), Math.round(44 * d), Gravity.CENTER));
        setContentView(Net.wrap(this, stack));
        load();
    }

    private void load() {
        loading = true;
        final String tk = token;
        new Thread(() -> {
            try {
                JSONObject ex = tk == null
                        ? new JSONObject().put("browseId", channelId).put("params", "EgZ2aWRlb3PyBgQKAjoA")  // tab "Video"
                        : new JSONObject().put("continuation", tk);
                final Auth.Page pg = Auth.page(this, "browse", ex);
                runOnUiThread(() -> {
                    items.addAll(pg.items); token = pg.next;
                    adapter.notifyDataSetChanged(); pb.setVisibility(View.GONE); loading = false;
                });
            } catch (Throwable e) {
                runOnUiThread(() -> { pb.setVisibility(View.GONE); loading = false; token = null;
                    Toast.makeText(this, "Gagal memuat channel: " + e, Toast.LENGTH_LONG).show(); });
            }
        }).start();
    }
}
