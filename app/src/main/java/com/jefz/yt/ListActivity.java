package com.jefz.yt;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.*;

import org.json.JSONObject;

import java.util.List;

/** Halaman daftar generik: playlist, mix, riwayat, disukai, tonton nanti, unduhan. */
public class ListActivity extends Activity {
    static void start(Activity a, String title, String type, String id) {
        a.startActivity(new Intent(a, ListActivity.class).putExtra("title", title).putExtra("type", type).putExtra("id", id));
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Net.init();
        final float d = getResources().getDisplayMetrics().density;
        final int p = Math.round(12 * d);
        String title = getIntent().getStringExtra("title"), type = getIntent().getStringExtra("type"), id = getIntent().getStringExtra("id");

        FrameLayout stack = new FrameLayout(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFitsSystemWindows(true);
        root.setPadding(p, p / 2, p, 0);
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(android.view.Gravity.CENTER_VERTICAL);
        bar.setBackground(Net.pane(24, d));
        ImageView back = new ImageView(this);
        back.setImageResource(R.drawable.ic_back);
        back.setPadding(p, p, p, p);
        back.setOnClickListener(v -> finish());
        bar.addView(back, new LinearLayout.LayoutParams(Math.round(48 * d), Math.round(48 * d)));
        TextView t = new TextView(this);
        t.setText(title); t.setTextColor(0xFFFFFFFF); t.setTextSize(18); t.setSingleLine(true);
        bar.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        if (type.equals("history") || type.equals("downloads")) {
            final String key = type.equals("history") ? "history" : "downloads";
            TextView clr = new TextView(this);
            clr.setText("Hapus semua"); clr.setTextColor(0xFFCFE6F5); clr.setTextSize(12); clr.setPadding(p, p, p, p);
            clr.setOnClickListener(v -> { Store.clear(this, key); recreate(); });
            bar.addView(clr);
        }
        root.addView(bar, new LinearLayout.LayoutParams(-1, -2));

        FeedList fl = new FeedList(this, d);
        fl.lv.setPadding(0, p, 0, p);
        root.addView(fl.lv, new LinearLayout.LayoutParams(-1, 0, 1f));
        stack.addView(root, new FrameLayout.LayoutParams(-1, -1));
        stack.addView(fl.pb, fl.pbParams(d));
        setContentView(Net.wrap(this, stack));

        switch (type) {
            case "history": fl.load(tk -> Auth.pageOf(Store.list(this, "history"), null)); break;
            case "downloads": fl.load(tk -> Auth.pageOf(Store.list(this, "downloads"), null)); break;
            case "browse": fl.load(FeedList.browse(this, id, null)); break;
            default: {   // playlist / mix
                final String pid = id;
                if (pid.startsWith("RD")) {
                    final String vid = pid.length() == 13 ? pid.substring(2) : null;
                    fl.load(FeedList.mk(this, "next", () -> {
                        JSONObject ex = new JSONObject().put("playlistId", pid);
                        if (vid != null) ex.put("videoId", vid);
                        return Auth.page(this, "next", ex);
                    }));
                } else fl.load(FeedList.browse(this, "VL" + pid, null));
            }
        }
    }
}
