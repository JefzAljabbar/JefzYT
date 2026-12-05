package com.jefz.yt;

import android.app.Activity;
import android.content.Intent;
import android.graphics.PorterDuff;
import android.os.Bundle;
import android.view.*;
import android.widget.*;

import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.PlayerView;

import org.json.JSONObject;
import org.schabi.newpipe.extractor.stream.StreamInfo;

import java.util.ArrayList;
import java.util.List;

/** Shorts: layar penuh vertikal, geser atas/bawah untuk video berikutnya/sebelumnya. */
public class ShortsActivity extends Activity {
    private final List<Video> list = new ArrayList<>();
    private ExoPlayer player;
    private PlayerView pv;
    private TextView title, chan;
    private ProgressBar pb;
    private String token;
    private boolean loadingMore;
    private int idx = -1, seq;
    private float d;

    private static boolean isShort(Video v) {
        if (v.type.equals("s")) return true;
        String[] p = v.dur.split(":");
        return p.length == 2 && v.dur.length() > 0 && Integer.parseInt(p[0].replaceAll("\\D", "0")) < 1;
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Net.init();
        d = getResources().getDisplayMetrics().density;
        if (PlayerHolder.player != null) PlayerHolder.player.pause();
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
        player = new ExoPlayer.Builder(this).build();
        player.setRepeatMode(Player.REPEAT_MODE_ONE);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF000000);
        pv = new PlayerView(this);
        pv.setUseController(false);
        pv.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_ZOOM);
        pv.setShutterBackgroundColor(0xFF000000);
        pv.setPlayer(player);
        root.addView(pv, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setPadding(Math.round(16 * d), 0, Math.round(80 * d), Math.round(40 * d));
        chan = new TextView(this);
        chan.setTextColor(0xFFFFFFFF); chan.setTextSize(15);
        title = new TextView(this);
        title.setTextColor(0xFFFFFFFF); title.setTextSize(14); title.setMaxLines(2);
        info.addView(chan); info.addView(title);
        root.addView(info, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));

        LinearLayout side = new LinearLayout(this);
        side.setOrientation(LinearLayout.VERTICAL);
        side.setGravity(Gravity.CENTER_HORIZONTAL);
        side.addView(btn(R.drawable.ic_like, v -> like()));
        side.addView(btn(R.drawable.ic_share, v -> share()));
        FrameLayout.LayoutParams sp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.END);
        sp.setMargins(0, 0, Math.round(10 * d), Math.round(60 * d));
        root.addView(side, sp);

        ImageView back = new ImageView(this);
        back.setImageResource(R.drawable.ic_back);
        back.setBackground(Net.pane(30, d));
        int pd = Math.round(10 * d);
        back.setPadding(pd, pd, pd, pd);
        back.setOnClickListener(v -> finish());
        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(Math.round(44 * d), Math.round(44 * d), Gravity.TOP | Gravity.START);
        bp.setMargins(Math.round(12 * d), Math.round(36 * d), 0, 0);
        root.addView(back, bp);

        pb = new ProgressBar(this);
        pb.getIndeterminateDrawable().setColorFilter(0xFFFFFFFF, PorterDuff.Mode.SRC_IN);
        root.addView(pb, new FrameLayout.LayoutParams(Math.round(56 * d), Math.round(56 * d), Gravity.CENTER));

        final GestureDetector gd = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }
            @Override public boolean onSingleTapUp(MotionEvent e) { player.setPlayWhenReady(!player.getPlayWhenReady()); return true; }
            @Override public boolean onFling(MotionEvent a, MotionEvent c, float vx, float vy) {
                if (a == null || Math.abs(vy) < Math.abs(vx)) return false;
                if (vy < -800) go(idx + 1); else if (vy > 800) go(idx - 1);
                return true;
            }
        });
        pv.setOnTouchListener((v, e) -> { gd.onTouchEvent(e); return true; });
        setContentView(root);
        loadMore();
    }

    private View btn(int res, View.OnClickListener l) {
        ImageView i = new ImageView(this);
        i.setImageResource(res);
        i.setBackground(Net.pane(30, d));
        int p = Math.round(14 * d);
        i.setPadding(p, p, p, p);
        i.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Math.round(54 * d), Math.round(54 * d));
        lp.bottomMargin = Math.round(14 * d);
        i.setLayoutParams(lp);
        return i;
    }

    private void loadMore() {
        if (loadingMore) return;
        loadingMore = true;
        final String tk = token;
        new Thread(() -> {
            try {
                Auth.Page p = tk == null ? Auth.page(this, "search", new JSONObject().put("query", "shorts"))
                        : Auth.page(this, "search", new JSONObject().put("continuation", tk));
                final List<Video> add = new ArrayList<>();
                for (Video v : p.items) if (isShort(v)) add.add(v);
                if (add.isEmpty()) add.addAll(p.items);
                final String nt = p.next;
                runOnUiThread(() -> {
                    for (Video v : add) { boolean dup = false; for (Video x : list) if (x.id.equals(v.id)) dup = true; if (!dup) list.add(v); }
                    token = nt; loadingMore = false;
                    if (idx < 0 && !list.isEmpty()) go(0);
                });
            } catch (Throwable e) {
                runOnUiThread(() -> { loadingMore = false; pb.setVisibility(View.GONE); Toast.makeText(this, "Failed to load Shorts: " + e, Toast.LENGTH_LONG).show(); });
            }
        }).start();
    }

    private void go(int i) {
        if (i < 0 || i >= list.size()) { if (i >= list.size() && token != null) loadMore(); return; }
        idx = i;
        final int my = ++seq;
        Video v = list.get(i);
        title.setText(v.title); chan.setText(v.channel);
        player.stop(); player.clearMediaItems();
        pb.setVisibility(View.VISIBLE);
        if (i >= list.size() - 3 && token != null) loadMore();
        new Thread(() -> {
            try {
                final StreamInfo si = StreamInfo.getInfo(v.url());
                runOnUiThread(() -> {
                    if (my != seq) return;
                    chan.setText(si.getUploaderName());
                    player.setMediaSource(Streams.build(si, 720));
                    player.prepare(); player.setPlayWhenReady(true);
                    pb.setVisibility(View.GONE);
                });
            } catch (Throwable e) {
                runOnUiThread(() -> { if (my == seq) { pb.setVisibility(View.GONE); title.setText("Playback failed: " + e); } });
            }
        }).start();
    }

    private void like() {
        if (idx < 0) return;
        final String id = list.get(idx).id;
        new Thread(() -> {
            try {
                Auth.raw(this, "like/like", new JSONObject().put("target", new JSONObject().put("videoId", id)), true);
                runOnUiThread(() -> Toast.makeText(this, "Liked 👍", Toast.LENGTH_SHORT).show());
            } catch (Throwable e) { runOnUiThread(() -> Toast.makeText(this, "Failed: " + e.getMessage(), Toast.LENGTH_SHORT).show()); }
        }).start();
    }

    private void share() {
        if (idx < 0) return;
        startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, list.get(idx).url()), "Share"));
    }

    @Override protected void onPause() { super.onPause(); player.pause(); }
    @Override protected void onDestroy() { pv.setPlayer(null); player.release(); super.onDestroy(); }
}
