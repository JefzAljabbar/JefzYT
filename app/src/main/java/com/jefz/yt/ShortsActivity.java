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

/** Shorts: dua pemutar bergantian (video berikutnya sudah disiapkan), isi dari akun Google bila login. */
public class ShortsActivity extends Activity {
    private final List<Video> list = new ArrayList<>();
    private final ExoPlayer[] pl = new ExoPlayer[2];
    private int cur = 0, prepIdx = -1, idx = -1, seq;
    private PlayerView pv;
    private TextView title, chan;
    private ProgressBar pb;
    private ImageView fsBtn;
    private String token, endpoint = "browse";
    private boolean loadingMore, fill = true;
    private float d;

    private static boolean isShort(Video v) { return v.type.equals("s"); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Net.init();
        d = getResources().getDisplayMetrics().density;
        if (PlayerHolder.player != null) PlayerHolder.player.pause();
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
        for (int i = 0; i < 2; i++) {
            pl[i] = new ExoPlayer.Builder(this).build();
            pl[i].setRepeatMode(Player.REPEAT_MODE_ONE);
        }

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF000000);
        pv = new PlayerView(this);
        pv.setUseController(false);
        pv.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_ZOOM);   // bawaan: layar penuh
        pv.setShutterBackgroundColor(0xFF000000);
        pv.setKeepContentOnPlayerReset(true);
        pv.setPlayer(pl[cur]);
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

        ImageView back = btn(R.drawable.ic_back, v -> finish());
        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(Math.round(44 * d), Math.round(44 * d), Gravity.TOP | Gravity.START);
        bp.setMargins(Math.round(12 * d), Math.round(36 * d), 0, 0);
        back.setPadding(Math.round(10 * d), Math.round(10 * d), Math.round(10 * d), Math.round(10 * d));
        root.addView(back, bp);

        // ikon: layar penuh (isi) <-> pas
        fsBtn = btn(R.drawable.ic_fullscreen_exit, v -> toggleFill());
        FrameLayout.LayoutParams fp = new FrameLayout.LayoutParams(Math.round(44 * d), Math.round(44 * d), Gravity.TOP | Gravity.END);
        fp.setMargins(0, Math.round(36 * d), Math.round(12 * d), 0);
        fsBtn.setPadding(Math.round(10 * d), Math.round(10 * d), Math.round(10 * d), Math.round(10 * d));
        root.addView(fsBtn, fp);

        pb = new ProgressBar(this);
        pb.getIndeterminateDrawable().setColorFilter(0xFFFFFFFF, PorterDuff.Mode.SRC_IN);
        root.addView(pb, new FrameLayout.LayoutParams(Math.round(56 * d), Math.round(56 * d), Gravity.CENTER));

        final GestureDetector gd = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }
            @Override public boolean onSingleTapUp(MotionEvent e) { ExoPlayer p = pl[cur]; p.setPlayWhenReady(!p.getPlayWhenReady()); return true; }
            @Override public boolean onFling(MotionEvent a, MotionEvent c, float vx, float vy) {
                if (a == null) return false;
                if (Math.abs(vx) > Math.abs(vy)) { if (vx > 1200) finish(); return true; }   // geser kanan = kembali
                if (vy < -700) go(idx + 1); else if (vy > 700) go(idx - 1);
                return true;
            }
        });
        pv.setOnTouchListener((v, e) -> { gd.onTouchEvent(e); return true; });
        setContentView(root);
        loadMore();
    }

    private ImageView btn(int res, View.OnClickListener l) {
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

    private void toggleFill() {
        fill = !fill;
        pv.setResizeMode(fill ? AspectRatioFrameLayout.RESIZE_MODE_ZOOM : AspectRatioFrameLayout.RESIZE_MODE_FIT);
        fsBtn.setImageResource(fill ? R.drawable.ic_fullscreen_exit : R.drawable.ic_fullscreen);
    }

    /** Sumber: beranda akun Google (personal) bila login, kalau tidak pencarian "shorts". */
    private void loadMore() {
        if (loadingMore) return;
        loadingMore = true;
        final String tk = token;
        new Thread(() -> {
            try {
                final List<Video> add = new ArrayList<>();
                String next = tk, ep = endpoint;
                for (int round = 0; round < 4 && add.size() < 6; round++) {
                    Auth.Page p;
                    if (next != null) p = Auth.page(this, ep, new JSONObject().put("continuation", next));
                    else if (Auth.loggedIn(this) && round == 0) { ep = "browse"; p = Auth.browse(this, "FEwhat_to_watch"); }
                    else { ep = "search"; p = Auth.page(this, "search", new JSONObject().put("query", "shorts")); }
                    for (Video v : p.items) if (isShort(v) || (ep.equals("search") && p.items.size() > 0 && v.dur.length() > 0 && v.dur.startsWith("0:"))) add.add(v);
                    next = p.next;
                    if (next == null && add.isEmpty()) { ep = "search"; }
                }
                final String nt = next, nep = ep;
                runOnUiThread(() -> {
                    for (Video v : add) { boolean dup = false; for (Video x : list) if (x.id.equals(v.id)) { dup = true; break; } if (!dup) list.add(v); }
                    token = nt; endpoint = nep; loadingMore = false;
                    if (idx < 0 && !list.isEmpty()) go(0);
                    else if (idx >= 0 && prepIdx < 0) prefetchNext();
                });
            } catch (Throwable e) {
                runOnUiThread(() -> { loadingMore = false; pb.setVisibility(View.GONE); Toast.makeText(this, "Failed to load Shorts: " + e, Toast.LENGTH_LONG).show(); });
            }
        }).start();
    }

    private void go(int i) {
        if (i < 0) return;
        if (i >= list.size()) { if (token != null) loadMore(); return; }
        idx = i;
        final int my = ++seq;
        final Video v = list.get(i);
        title.setText(v.title); chan.setText(v.channel);
        if (prepIdx == i) {   // sudah disiapkan: tukar pemutar, langsung main
            ExoPlayer old = pl[cur];
            old.setPlayWhenReady(false); old.stop(); old.clearMediaItems();
            cur = 1 - cur; prepIdx = -1;
            pv.setPlayer(pl[cur]);
            pl[cur].setPlayWhenReady(true);
            pb.setVisibility(View.GONE);
            prefetchNext();
        } else {
            prepIdx = -1;
            pl[cur].stop(); pl[cur].clearMediaItems();
            pb.setVisibility(View.VISIBLE);
            new Thread(() -> {
                try {
                    final StreamInfo si = Streams.info(v.url());
                    runOnUiThread(() -> {
                        if (my != seq) return;
                        chan.setText(si.getUploaderName());
                        pl[cur].setMediaSource(Streams.build(si, 1300));
                        pl[cur].prepare(); pl[cur].setPlayWhenReady(true);
                        pb.setVisibility(View.GONE);
                        prefetchNext();
                    });
                } catch (Throwable e) {
                    runOnUiThread(() -> { if (my == seq) { pb.setVisibility(View.GONE); title.setText("Playback failed: " + e); } });
                }
            }).start();
        }
        if (i >= list.size() - 3 && token != null) loadMore();
    }

    /** Siapkan (buffer) short berikutnya di pemutar cadangan supaya geser langsung main. */
    private void prefetchNext() {
        final int ni = idx + 1;
        if (ni >= list.size()) return;
        final int my = seq;
        final Video v = list.get(ni);
        new Thread(() -> {
            try {
                final StreamInfo si = Streams.info(v.url());
                runOnUiThread(() -> {
                    if (my != seq) return;
                    ExoPlayer spare = pl[1 - cur];
                    spare.setMediaSource(Streams.build(si, 1300));
                    spare.setPlayWhenReady(false); spare.prepare();
                    prepIdx = ni;
                });
            } catch (Throwable ignored) { }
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

    @Override protected void onPause() { super.onPause(); pl[cur].pause(); }
    @Override protected void onDestroy() { pv.setPlayer(null); pl[0].release(); pl[1].release(); super.onDestroy(); }
}
