package com.jefz.yt;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.PorterDuff;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.*;
import android.view.animation.DecelerateInterpolator;
import android.widget.*;

import androidx.media3.common.PlaybackParameters;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.PlayerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.resource.bitmap.CircleCrop;

import org.json.JSONObject;
import org.schabi.newpipe.extractor.stream.StreamInfo;

import java.util.*;

/**
 * Shorts: dua halaman (pemutar masing-masing) yang mengikuti jari. Video berikutnya sudah disiapkan,
 * isi dari akun Google (beranda + langganan), video yang sudah dilihat tidak diulang.
 */
public class ShortsActivity extends Activity {
    /** Satu halaman Short. */
    private final class Page {
        FrameLayout root; PlayerView pv; ImageView thumb, avatar, band; TextView chan, title; PlayerControls.TimeBar bar;
        int bound = -1;
        boolean rendered;      // frame pertama sudah tampil
        Bitmap tbmp, bandBmp;  // cadangan bitmap tekstur video & hasil blur
        View info, side;
    }

    private int navInset;
    private final List<Video> list = new ArrayList<>();
    private final ExoPlayer[] pl = new ExoPlayer[2];
    private final Page[] pg = new Page[2];
    private int cur = 0, idx = -1;
    private FrameLayout root;
    private TextView hud;
    private ImageView ind, fsBtn;
    private TextView qBtn;
    private final StreamInfo[] infos = new StreamInfo[2];
    private ProgressBar pb;
    private final Handler h = new Handler(Looper.getMainLooper());
    private boolean fill = true, loading, dragging, hold, consumed, hDrag;
    private int dragTarget = -1, src = 0, srcPages = 0;
    private String tok, srcEp = "browse";
    private float d, downX, downY, lastY, vy;
    private long lastT;

    private int dp(int v) { return Math.round(v * d); }

    private static boolean isShort(Video v) { return v.type.equals("s") || v.dur.matches("0:\\d\\d"); }

    private ImageView icon(int res, boolean glass) {
        ImageView i = new ImageView(this);
        i.setImageResource(res);
        if (glass) i.setBackground(Net.pane(30, d));
        int p = dp(13);
        i.setPadding(p, p, p, p);
        return i;
    }

    private Page makePage(final int pi) {
        final Page p = new Page();
        p.root = new FrameLayout(this);
        p.root.setBackgroundColor(0xFF000000);
        p.pv = (PlayerView) getLayoutInflater().inflate(R.layout.shorts_player, null);
        p.pv.setResizeMode(fill ? AspectRatioFrameLayout.RESIZE_MODE_ZOOM : AspectRatioFrameLayout.RESIZE_MODE_FIT);   // bawaan: layar penuh
        p.root.addView(p.pv, new FrameLayout.LayoutParams(-1, -1));
        p.thumb = new ImageView(this);
        p.thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
        p.root.addView(p.thumb, new FrameLayout.LayoutParams(-1, -1));

        View shade = new View(this);   // gradasi gelap di bawah supaya teks terbaca
        shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP, new int[]{0xBB000000, 0x00000000}));
        p.root.addView(shade, new FrameLayout.LayoutParams(-1, dp(260), Gravity.BOTTOM));
        // area navigasi HP (bawah): video di belakangnya diblur
        p.band = new ImageView(this);
        p.band.setScaleType(ImageView.ScaleType.FIT_XY);
        p.band.setVisibility(View.GONE);
        p.root.addView(p.band, new FrameLayout.LayoutParams(-1, 0, Gravity.BOTTOM));

        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setPadding(dp(14), 0, dp(76), dp(18));
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        p.avatar = new ImageView(this);
        row.addView(p.avatar, new LinearLayout.LayoutParams(dp(36), dp(36)));
        p.chan = new TextView(this);
        p.chan.setTextColor(0xFFFFFFFF); p.chan.setTextSize(15); p.chan.setSingleLine(true);
        p.chan.setTypeface(null, android.graphics.Typeface.BOLD);
        p.chan.setPadding(dp(10), 0, 0, 0);
        row.addView(p.chan);
        info.addView(row);
        p.title = new TextView(this);
        p.title.setTextColor(0xFFFFFFFF); p.title.setTextSize(14); p.title.setMaxLines(2);
        p.title.setPadding(0, dp(8), 0, 0);
        info.addView(p.title);
        p.info = info;
        p.root.addView(info, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));

        LinearLayout side = new LinearLayout(this);
        side.setOrientation(LinearLayout.VERTICAL);
        side.setGravity(Gravity.CENTER_HORIZONTAL);
        side.addView(sideBtn(icon(R.drawable.ic_like, true), v -> like()));
        side.addView(sideBtn(icon(R.drawable.ic_share, true), v -> share()));
        FrameLayout.LayoutParams sp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.END);
        sp.setMargins(0, 0, dp(10), dp(26));
        p.side = side;
        p.root.addView(side, sp);

        p.bar = new PlayerControls.TimeBar(this);
        p.bar.cb = new PlayerControls.TimeBar.Seek() {
            public void preview(long ms) { }
            public void commit(long ms) { pl[pi].seekTo(ms); }
        };
        p.root.addView(p.bar, new FrameLayout.LayoutParams(-1, dp(14), Gravity.BOTTOM));
        return p;
    }

    private View sideBtn(ImageView i, View.OnClickListener l) {
        i.setOnClickListener(l);
        i.setLayoutParams(new LinearLayout.LayoutParams(dp(52), dp(52)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(52), dp(52));
        lp.bottomMargin = dp(12);
        i.setLayoutParams(lp);
        return i;
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Net.init();
        d = getResources().getDisplayMetrics().density;
        if (PlayerHolder.player != null) PlayerHolder.player.pause();
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        getWindow().setNavigationBarColor(0x00000000);

        root = new FrameLayout(this);
        root.setBackgroundColor(0xFF000000);
        for (int i = 0; i < 2; i++) { pg[i] = makePage(i); root.addView(pg[i].root, new FrameLayout.LayoutParams(-1, -1)); }
        for (int i = 0; i < 2; i++) {
            final int pi = i;
            pl[i] = new ExoPlayer.Builder(this).build();
            pl[i].setRepeatMode(Player.REPEAT_MODE_ONE);
            pg[i].pv.setPlayer(pl[i]);
            pl[i].addListener(new Player.Listener() {
                @Override public void onRenderedFirstFrame() { pg[pi].rendered = true; pg[pi].thumb.animate().alpha(0f).setDuration(120).start(); }
                @Override public void onPlaybackStateChanged(int s) { updSpinner(); }
            });
        }
        root.post(() -> { if (idx < 0 || cur == 0) pg[1].root.setTranslationY(root.getHeight() + 50); });   // halaman cadangan di luar layar (aman untuk layar tinggi)
        pg[1].root.setTranslationY(5000);

        ImageView back = icon(R.drawable.ic_back, true);
        back.setOnClickListener(v -> leave(-1));
        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(dp(46), dp(46), Gravity.TOP | Gravity.START);
        bp.setMargins(dp(12), dp(34), 0, 0);
        root.addView(back, bp);
        fsBtn = icon(R.drawable.ic_fullscreen_exit, true);   // layar penuh <-> pas
        fsBtn.setOnClickListener(v -> toggleFill());
        FrameLayout.LayoutParams fp = new FrameLayout.LayoutParams(dp(46), dp(46), Gravity.TOP | Gravity.END);
        fp.setMargins(0, dp(34), dp(12), 0);
        root.addView(fsBtn, fp);

        // kualitas (bawaan Auto) di sebelah ikon layar penuh
        qBtn = new TextView(this);
        qBtn.setText(Store.shortsQuality(this).equals("auto") ? "Auto" : Store.shortsQuality(this) + "p");
        qBtn.setTextColor(0xFFFFFFFF); qBtn.setTextSize(13); qBtn.setGravity(Gravity.CENTER);
        GradientDrawable qg = new GradientDrawable();
        qg.setColor(0x77000000); qg.setStroke(Math.max(1, Math.round(d)), 0x66FFFFFF); qg.setCornerRadius(23 * d);
        qBtn.setBackground(qg);
        qBtn.setOnClickListener(v -> pickQuality());
        FrameLayout.LayoutParams qp = new FrameLayout.LayoutParams(dp(64), dp(46), Gravity.TOP | Gravity.END);
        qp.setMargins(0, dp(34), dp(12 + 46 + 8), 0);
        root.addView(qBtn, qp);

        hud = new TextView(this);
        hud.setTextColor(0xFFFFFFFF); hud.setTextSize(16); hud.setAlpha(0f);
        hud.setPadding(dp(18), dp(10), dp(18), dp(10));
        hud.setBackground(Net.pane(20, d));
        root.addView(hud, new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL));
        ind = icon(R.drawable.ic_play, true);   // penanda play/pause (hilang sendiri)
        ind.setAlpha(0f);
        root.addView(ind, new FrameLayout.LayoutParams(dp(72), dp(72), Gravity.CENTER));
        pb = new ProgressBar(this);
        pb.getIndeterminateDrawable().setColorFilter(0xFFFFFFFF, PorterDuff.Mode.SRC_IN);
        root.addView(pb, new FrameLayout.LayoutParams(dp(56), dp(56), Gravity.CENTER));

        setupTouch();
        setContentView(root);
        getWindow().getDecorView().setOnApplyWindowInsetsListener((v, ins) -> { applyNavInset(ins.getSystemWindowInsetBottom()); return ins; });
        getWindow().getDecorView().requestApplyInsets();
        // transisi masuk digerakkan sendiri (tidak bergantung animasi jendela sistem): meluncur dari kanan/kiri
        final boolean fromRight = getIntent().getBooleanExtra("fromRight", true);
        final boolean instant = getIntent().getBooleanExtra("instant", false);   // MainActivity sudah menggeser halamannya mengikuti jari
        final int sw = getResources().getDisplayMetrics().widthPixels;
        if (!instant) {
            root.setTranslationX(fromRight ? sw : -sw);
            root.post(() -> root.animate().translationX(0f).setDuration(260).setInterpolator(new DecelerateInterpolator()).start());
        }
        root.post(() -> {   // beri tahu Main: Shorts sudah tampil, panel peek boleh disembunyikan
            final Runnable r = onShown; onShown = null;
            if (r != null) h.postDelayed(r, 120);
        });
        h.postDelayed(tick, 250);
        h.postDelayed(bandTick, 150);
        loadMore();
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            ExoPlayer p = pl[cur];
            long du = p.getDuration() == androidx.media3.common.C.TIME_UNSET ? 0 : p.getDuration();
            pg[cur].bar.set(p.getCurrentPosition(), p.getBufferedPosition(), du);
            h.postDelayed(this, 250);
        }
    };

    /** Konten naik di atas bar navigasi HP; area bar navigasi sendiri diisi blur video. */
    private void applyNavInset(int n) {
        navInset = n;
        for (Page p : pg) {
            FrameLayout.LayoutParams ip = (FrameLayout.LayoutParams) p.info.getLayoutParams(); ip.bottomMargin = n; p.info.setLayoutParams(ip);
            FrameLayout.LayoutParams sp = (FrameLayout.LayoutParams) p.side.getLayoutParams(); sp.bottomMargin = dp(26) + n; p.side.setLayoutParams(sp);
            FrameLayout.LayoutParams bp = (FrameLayout.LayoutParams) p.bar.getLayoutParams(); bp.bottomMargin = n; p.bar.setLayoutParams(bp);
            FrameLayout.LayoutParams gp = (FrameLayout.LayoutParams) p.band.getLayoutParams(); gp.height = n > 0 ? n + dp(10) : 0; p.band.setLayoutParams(gp);
            p.band.setVisibility(n > 0 ? View.VISIBLE : View.GONE);
        }
    }

    private final Runnable bandTick = new Runnable() {
        @Override public void run() {
            try { for (int i = 0; i < 2; i++) if (pg[i].bound >= 0) updBand(pg[i]); } catch (Throwable ignored) { }
            h.postDelayed(this, 130);
        }
    };

    /** Blur bagian bawah halaman dari frame video (atau thumbnail sebelum frame pertama), gelap & memudar ke atas. */
    private void updBand(Page p) {
        if (navInset <= 0) return;
        int w = p.root.getWidth(), H = p.root.getHeight(), bandH = navInset + dp(10);
        if (w <= 0 || H <= 0) return;
        final int S = 4;
        int bw = Math.max(2, w / S), bh = Math.max(2, bandH / S);
        float sx = bw / (float) w, sy = bh / (float) bandH;
        Bitmap bmp = (p.bandBmp != null && p.bandBmp.getWidth() == bw && p.bandBmp.getHeight() == bh) ? p.bandBmp : Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
        p.bandBmp = bmp;
        Canvas c = new Canvas(bmp);
        c.drawColor(0xFF000000);
        int top = H - bandH;
        // thumbnail (selalu sebagai dasar)
        int sc = c.save();
        c.scale(sx, sy); c.translate(0, -top);
        try { p.thumb.draw(c); } catch (Throwable ignored) { }
        c.restoreToCount(sc);
        // frame video di atasnya
        if (p.rendered && p.pv.getVideoSurfaceView() instanceof TextureView) {
            TextureView tv = (TextureView) p.pv.getVideoSurfaceView();
            if (tv.isAvailable() && tv.getWidth() > 0) {
                int tw = Math.max(2, Math.round(tv.getWidth() * sx)), th = Math.max(2, Math.round(tv.getHeight() * sy));
                if (p.tbmp == null || p.tbmp.getWidth() != tw || p.tbmp.getHeight() != th) p.tbmp = Bitmap.createBitmap(tw, th, Bitmap.Config.ARGB_8888);
                tv.getBitmap(p.tbmp);
                int[] a = new int[2], b = new int[2];
                tv.getLocationInWindow(a); p.root.getLocationInWindow(b);
                float dx = (a[0] - b[0]) * sx, dy = (a[1] - b[1] - top) * sy;
                c.drawBitmap(p.tbmp, null, new RectF(dx, dy, dx + tv.getWidth() * sx, dy + tv.getHeight() * sy), null);
            }
        }
        Blur.blurInPlace(bmp, 3);
        // gelapkan + pudar ke atas (tanpa tepi solid)
        int[] px = new int[bw * bh];
        bmp.getPixels(px, 0, bw, 0, 0, bw, bh);
        for (int y = 0; y < bh; y++) {
            float t = Math.min(1f, y / (bh * 0.3f));
            float f = t * t * (3 - 2 * t);
            int al = (int) (255 * f);
            for (int x = 0; x < bw; x++) {
                int q = px[y * bw + x];
                int r = (int) (((q >> 16) & 255) * 0.6f), g = (int) (((q >> 8) & 255) * 0.6f), bl = (int) ((q & 255) * 0.6f);
                px[y * bw + x] = (al << 24) | (r << 16) | (g << 8) | bl;
            }
        }
        Bitmap out = p.band.getTag() instanceof Bitmap && ((Bitmap) p.band.getTag()).getWidth() == bw && ((Bitmap) p.band.getTag()).getHeight() == bh
                ? (Bitmap) p.band.getTag() : Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
        out.setPixels(px, 0, bw, 0, 0, bw, bh);
        p.band.setTag(out);
        p.band.setImageBitmap(null);
        p.band.setImageBitmap(out);
    }

    private void updSpinner() {
        ExoPlayer p = pl[cur];
        boolean wait = idx >= 0 && (p.getMediaItemCount() == 0 || p.getPlaybackState() == Player.STATE_BUFFERING);
        pb.setVisibility(wait || (idx < 0 && loading) ? View.VISIBLE : View.GONE);
    }

    private void toggleFill() {
        fill = !fill;
        for (Page p : pg) p.pv.setResizeMode(fill ? AspectRatioFrameLayout.RESIZE_MODE_ZOOM : AspectRatioFrameLayout.RESIZE_MODE_FIT);
        fsBtn.setImageResource(fill ? R.drawable.ic_fullscreen_exit : R.drawable.ic_fullscreen);
    }

    private void hud(String t) {
        hud.setText(t);
        hud.animate().cancel();
        hud.setAlpha(1f);
        hud.animate().alpha(0f).setStartDelay(450).setDuration(250).start();
    }

    private void showInd(boolean playing) {
        ind.setImageResource(playing ? R.drawable.ic_play : R.drawable.ic_pause);
        ind.animate().cancel();
        ind.setAlpha(1f);
        ind.animate().alpha(0f).setStartDelay(500).setDuration(250).start();
    }

    // ---------------- sentuhan: seret mengikuti jari, ketuk, dobel-tap, tahan 2x ----------------
    private void setupTouch() {
        final GestureDetector gd = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }
            @Override public boolean onSingleTapUp(MotionEvent e) {
                ExoPlayer p = pl[cur];
                p.setPlayWhenReady(!p.getPlayWhenReady());
                showInd(p.getPlayWhenReady());
                return true;
            }
            @Override public boolean onDoubleTap(MotionEvent e) {
                if (!AppPrefs.on(ShortsActivity.this, "double_tap")) return false;
                consumed = true;
                boolean right = e.getX() > root.getWidth() / 2f;
                ExoPlayer p = pl[cur];
                long np = p.getCurrentPosition() + (right ? 10000 : -10000);
                long du = p.getDuration();
                p.seekTo(Math.max(0, du > 0 ? Math.min(np, du) : np));
                hud(right ? "10 sec ⏩" : "⏪ 10 sec");
                return true;
            }
            @Override public void onLongPress(MotionEvent e) {
                if (!AppPrefs.on(ShortsActivity.this, "hold_2x")) return;
                hold = true;
                pl[cur].setPlaybackParameters(new PlaybackParameters(2f));
                hud("⏩ 2x");
            }
        });
        root.setOnTouchListener((v, e) -> {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) {
                downX = e.getRawX(); downY = e.getRawY(); lastY = downY; lastT = e.getEventTime(); vy = 0; dragging = false; hold = false; consumed = false; hDrag = false;
            }
            float dy = e.getRawY() - downY, dx = e.getRawX() - downX;
            if (a == MotionEvent.ACTION_MOVE) {
                long now = e.getEventTime();
                if (now > lastT) vy = 0.7f * vy + 0.3f * ((e.getRawY() - lastY) / (now - lastT) * 1000f);
                lastY = e.getRawY(); lastT = now;
                if (!dragging && !hold && Math.abs(dy) > dp(10) && Math.abs(dy) > Math.abs(dx)) {
                    dragging = true;
                    MotionEvent c = MotionEvent.obtain(e); c.setAction(MotionEvent.ACTION_CANCEL);
                    gd.onTouchEvent(c); c.recycle();
                    startDrag(dy);
                }
                if (dragging) { updateDrag(dy); return true; }
            }
            if (a == MotionEvent.ACTION_MOVE && !dragging && !hold && !hDrag && !leaving && Math.abs(dx) > dp(24) && Math.abs(dx) > Math.abs(dy) * 1.5f) {
                hDrag = true;   // geser horizontal: halaman Shorts ikut jari
                MotionEvent c = MotionEvent.obtain(e); c.setAction(MotionEvent.ACTION_CANCEL);
                gd.onTouchEvent(c); c.recycle();
            }
            if (hDrag) {
                if (a == MotionEvent.ACTION_MOVE) root.setTranslationX(dx);
                else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                    hDrag = false;
                    int sw = getResources().getDisplayMetrics().widthPixels;
                    if (a == MotionEvent.ACTION_UP && Math.abs(dx) > sw * 0.25f) leave(dx > 0 ? 0 : 2);   // kanan = Home, kiri = Subscriptions
                    else root.animate().translationX(0f).setDuration(180).setInterpolator(new DecelerateInterpolator()).start();
                }
                return true;
            }
            if (dragging && (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL)) { endDrag(dy); return true; }
            gd.onTouchEvent(e);
            if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                if (hold) { hold = false; pl[cur].setPlaybackParameters(new PlaybackParameters(1f)); }
            }
            return true;
        });
    }

    /** Callback ke MainActivity supaya tab di belakang sudah berganti selagi Shorts meluncur keluar. */
    interface LeaveListener { void onLeave(int tab); }
    static LeaveListener onLeave;
    static Runnable onShown;
    private boolean leaving;

    /** tab: 0 = Home (keluar ke kanan), 2 = Subscriptions (keluar ke kiri), -1 = kembali (ke kanan). */
    private void leave(final int tab) {
        if (leaving) return;
        leaving = true;
        pl[cur].pause();
        if (tab >= 0 && onLeave != null) onLeave.onLeave(tab);
        final int sw = getResources().getDisplayMetrics().widthPixels;
        root.animate().translationX(tab == 2 ? -sw : sw).setDuration(220).setInterpolator(new DecelerateInterpolator())
                .withEndAction(() -> {
                    if (tab >= 0) setResult(RESULT_OK, new Intent().putExtra("tab", tab));
                    finish();
                    overridePendingTransition(0, 0);
                }).start();
    }

    @Override public void onBackPressed() { leave(-1); }

    private void startDrag(float dy) {
        int dir = dy < 0 ? 1 : -1;
        int t = idx + dir;
        dragTarget = (t >= 0 && t < list.size()) ? t : -1;
        if (dragTarget >= 0) {
            int o = 1 - cur;
            if (pg[o].bound != dragTarget) { bindPage(o, dragTarget); prepare(o, dragTarget); }
        }
    }

    private void updateDrag(float dy) {
        int H = root.getHeight(), o = 1 - cur;
        if (dragTarget < 0) { pg[cur].root.setTranslationY(dy * 0.25f); return; }
        pg[cur].root.setTranslationY(dy);
        pg[o].root.setTranslationY(dy < 0 ? H + dy : -H + dy);
    }

    private void endDrag(float dy) {
        dragging = false;
        final int H = root.getHeight(), o = 1 - cur, target = dragTarget;
        boolean commit = target >= 0 && (Math.abs(dy) > H * 0.2f || (dy < 0 && vy < -900) || (dy > 0 && vy > 900));
        DecelerateInterpolator ip = new DecelerateInterpolator();
        if (dragTarget < 0) { pg[cur].root.animate().translationY(0).setDuration(160).setInterpolator(ip).start(); return; }
        if (commit) {
            pg[cur].root.animate().translationY(dy < 0 ? -H : H).setDuration(190).setInterpolator(ip).start();
            pg[o].root.animate().translationY(0).setDuration(190).setInterpolator(ip).withEndAction(() -> finishSwap(target)).start();
        } else {
            pg[cur].root.animate().translationY(0).setDuration(170).setInterpolator(ip).start();
            pg[o].root.animate().translationY(dy < 0 ? H : -H).setDuration(170).setInterpolator(ip)
                    .withEndAction(() -> { if (pg[o].bound != idx + 1) preloadNext(); }).start();
        }
    }

    private void finishSwap(int target) {
        int old = cur;
        pl[old].setPlayWhenReady(false); pl[old].stop(); pl[old].clearMediaItems();
        pg[old].bound = -1;
        pg[old].root.setTranslationY(root.getHeight() + 50);
        cur = 1 - old; idx = target;
        pl[cur].setPlaybackParameters(new PlaybackParameters(1f));
        pl[cur].setPlayWhenReady(true);
        Store.addSeen(this, list.get(idx).id);
        updSpinner();
        preloadNext();
        if (idx >= list.size() - 4) loadMore();
    }

    // ---------------- halaman & pemutar ----------------
    private void bindPage(int pi, int i) {
        Video v = list.get(i);
        Page p = pg[pi];
        p.bound = i;
        p.rendered = false;
        p.title.setText(v.title); p.chan.setText(v.channel);
        p.avatar.setImageDrawable(null);
        pl[pi].setPlayWhenReady(false); pl[pi].stop(); pl[pi].clearMediaItems();
        p.thumb.animate().cancel(); p.thumb.setAlpha(1f);
        Glide.with(this).load(v.thumb).disallowHardwareConfig().centerCrop().into(p.thumb);
    }

    private void prepare(final int pi, final int i) {
        final Video v = list.get(i);
        new Thread(() -> {
            try {
                final StreamInfo si = Streams.info(v.url());
                runOnUiThread(() -> {
                    if (pg[pi].bound != i) return;
                    pg[pi].chan.setText(si.getUploaderName());
                    String av = Streams.avatar(si);
                    if (av != null) Glide.with(this).load(av).transform(new CircleCrop()).into(pg[pi].avatar);
                    infos[pi] = si;
                    pl[pi].setMediaSource(Streams.build(si, shortsH(si)));
                    pl[pi].prepare();
                    pl[pi].setPlayWhenReady(pi == cur && !dragging);
                    updSpinner();
                });
            } catch (Throwable e) {
                runOnUiThread(() -> { if (pg[pi].bound == i) { pg[pi].title.setText("Playback failed: " + e.getMessage()); pb.setVisibility(View.GONE); } });
            }
        }).start();
    }

    private void preloadNext() {
        int o = 1 - cur, ni = idx + 1;
        pg[o].root.setTranslationY(root.getHeight() + 50);
        if (ni >= list.size() || !AppPrefs.on(this, "shorts_prefetch")) { pg[o].bound = -1; return; }
        bindPage(o, ni);
        prepare(o, ni);
    }

    // ---------------- sumber video: akun Google ----------------
    private String topicQuery() {
        List<Video> hist = Store.list(this, "history");
        if (hist.isEmpty()) return "shorts";
        String t = hist.get(new Random().nextInt(Math.min(10, hist.size()))).title;
        String[] w = t.split("\\s+");
        return (w.length > 1 ? w[0] + " " + w[1] : t) + " shorts";
    }

    private Auth.Page nextSourcePage() throws Exception {
        boolean in = Auth.loggedIn(this);
        if (tok == null || srcPages >= 3) {
            if (srcPages >= 3) src++;
            srcPages = 0; tok = null;
            if (!in && src < 2) src = 2;
            if (src > 3) src = in ? 0 : 2;
            if (src == 0) { srcEp = "browse"; return track(Auth.browse(this, "FEwhat_to_watch")); }
            if (src == 1) { srcEp = "browse"; return track(Auth.browse(this, "FEsubscriptions")); }
            srcEp = "search";
            return track(Auth.page(this, "search", new JSONObject().put("query", src == 2 ? topicQuery() : "shorts")));
        }
        return track(Auth.page(this, srcEp, new JSONObject().put("continuation", tok)));
    }

    private Auth.Page track(Auth.Page p) {
        tok = p.next; srcPages++;
        if (tok == null) srcPages = 3;   // sumber habis: berikutnya pindah sumber
        return p;
    }

    private void loadMore() {
        if (loading) return;
        loading = true;
        updSpinner();
        new Thread(() -> {
            try {
                final List<Video> add = new ArrayList<>();
                Set<String> seen = Store.seen(this);
                for (int round = 0; round < 8 && add.size() < 8; round++) {
                    Auth.Page p = nextSourcePage();
                    for (Video v : p.items) if (isShort(v) && !seen.contains(v.id)) add.add(v);
                }
                runOnUiThread(() -> {
                    Set<String> have = new HashSet<>();
                    for (Video v : list) have.add(v.id);
                    for (Video v : add) if (have.add(v.id)) list.add(v);
                    loading = false;
                    if (idx < 0 && !list.isEmpty()) startFirst();
                    else if (pg[1 - cur].bound < 0) preloadNext();
                    updSpinner();
                });
            } catch (Throwable e) {
                runOnUiThread(() -> { loading = false; updSpinner(); Toast.makeText(this, "Failed to load Shorts: " + e, Toast.LENGTH_LONG).show(); });
            }
        }).start();
    }

    private void startFirst() {
        idx = 0;
        bindPage(cur, 0);
        pg[cur].root.setTranslationY(0);
        prepare(cur, 0);
        Store.addSeen(this, list.get(0).id);
        preloadNext();
    }

    /** Tinggi video: Auto = menyesuaikan jaringan (480-1080p); manual = pilihan tersimpan. */
    private int shortsH(StreamInfo si) {
        String q = Store.shortsQuality(this);
        if (q.equals("auto")) return Streams.autoShortsHeight(this, si);
        try { return Integer.parseInt(q); } catch (Exception e) { return Streams.autoShortsHeight(this, si); }
    }

    private void pickQuality() {
        final StreamInfo si = infos[cur];
        if (si == null) { Toast.makeText(this, "Not ready", Toast.LENGTH_SHORT).show(); return; }
        final List<String> vals = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        vals.add("auto"); labels.add("Auto");
        for (int hh : Streams.heights(si)) { vals.add(String.valueOf(hh)); labels.add(hh + "p"); }
        int sel = Math.max(0, vals.indexOf(Store.shortsQuality(this)));
        GlassMenu.show(this, qBtn, labels.toArray(new String[0]), sel, i -> {
            Store.setShortsQuality(this, vals.get(i));
            qBtn.setText(i == 0 ? "Auto" : labels.get(i));
            long pos = pl[cur].getCurrentPosition();
            pl[cur].setMediaSource(Streams.build(si, shortsH(si)), pos);
            pl[cur].prepare(); pl[cur].setPlayWhenReady(true);
            preloadNext();
        });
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

    @Override protected void onDestroy() {
        h.removeCallbacksAndMessages(null);
        for (int i = 0; i < 2; i++) { pg[i].pv.setPlayer(null); pl[i].release(); }
        super.onDestroy();
    }
}
