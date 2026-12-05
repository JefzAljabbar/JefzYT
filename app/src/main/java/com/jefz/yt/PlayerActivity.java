package com.jefz.yt;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.PictureInPictureParams;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Html;
import android.util.Rational;
import android.view.*;
import android.widget.*;

import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackParameters;
import androidx.media3.common.Player;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.MediaSource;
import androidx.media3.exoplayer.source.MergingMediaSource;
import androidx.media3.exoplayer.source.ProgressiveMediaSource;
import androidx.media3.ui.PlayerView;

import org.schabi.newpipe.extractor.InfoItem;
import org.schabi.newpipe.extractor.MediaFormat;
import org.schabi.newpipe.extractor.stream.AudioStream;
import org.schabi.newpipe.extractor.stream.StreamInfo;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;
import org.schabi.newpipe.extractor.stream.VideoStream;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class PlayerActivity extends Activity {
    private ExoPlayer player;
    private PlayerView pv;
    private FrameLayout box;
    private ListView lv;
    private TextView title, sub, desc, hud;
    private ImageView ambient;
    private StreamInfo info;
    private final List<Video> related = new ArrayList<>();
    private BaseAdapter adapter;
    private float d, curSpeed = 1f, volAcc = -1, totalDy;
    private boolean fs, inPip, consumeUp, longPress, descOpen;
    private int height = 720, playerH;
    private final Handler h = new Handler(Looper.getMainLooper());

    private final Player.Listener ended = new Player.Listener() {
        @Override public void onPlaybackStateChanged(int st) {
            if (st == Player.STATE_ENDED && !related.isEmpty()) open(related.get(0).url());  // putar otomatis berikutnya
        }
    };

    private int dp(int v) { return Math.round(v * d); }

    private TextView chip(String t, View.OnClickListener l) {
        TextView c = new TextView(this);
        c.setText(t); c.setTextColor(0xFFFFFFFF); c.setTextSize(13);
        c.setPadding(dp(14), dp(8), dp(14), dp(8));
        c.setBackground(Net.pane(20, d));
        c.setOnClickListener(l);
        return c;
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Net.init();
        d = getResources().getDisplayMetrics().density;
        player = PlayerHolder.get(this);
        player.addListener(ended);
        playerH = Math.min(getResources().getDisplayMetrics().widthPixels, getResources().getDisplayMetrics().heightPixels) * 9 / 16;

        FrameLayout stack = new FrameLayout(this);
        ambient = new ImageView(this);
        stack.addView(ambient, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setFitsSystemWindows(true);

        pv = new PlayerView(this);
        pv.setPlayer(player);
        pv.setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS);
        pv.setFullscreenButtonClickListener(on -> setFs(on));
        setupGestures();
        box = new FrameLayout(this);
        box.setBackgroundColor(0xFF000000);
        box.addView(pv, new FrameLayout.LayoutParams(-1, -1));
        hud = new TextView(this);
        hud.setTextColor(0xFFFFFFFF); hud.setTextSize(16); hud.setAlpha(0f);
        hud.setPadding(dp(18), dp(10), dp(18), dp(10));
        hud.setBackground(Net.pane(20, d));
        box.addView(hud, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        col.addView(box, new LinearLayout.LayoutParams(-1, playerH));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(dp(4), dp(10), dp(4), dp(10));
        title = new TextView(this);
        title.setTextColor(0xFFFFFFFF); title.setTextSize(17); title.setText("Memuat…");
        sub = new TextView(this);
        sub.setTextColor(0xFFCFE6F5); sub.setTextSize(12); sub.setPadding(0, dp(4), 0, dp(8));
        LinearLayout chips = new LinearLayout(this);
        chips.addView(chip("Kualitas ▾", v -> pickQuality()));
        chips.addView(chip("Kecepatan ▾", v -> pickSpeed()), mlp());
        chips.addView(chip("Komentar", v -> showComments()), mlp());
        chips.addView(chip("Bagikan", v -> share()), mlp());
        desc = new TextView(this);
        desc.setTextColor(0xFFE3F1FA); desc.setTextSize(13); desc.setMaxLines(3);
        desc.setPadding(dp(12), dp(10), dp(12), dp(10)); desc.setBackground(Net.pane(14, d)); desc.setVisibility(View.GONE);
        desc.setOnClickListener(v -> { descOpen = !descOpen; desc.setMaxLines(descOpen ? 200 : 3); });
        sub.setOnClickListener(v -> openChannel());
        header.addView(title); header.addView(sub);
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false); hs.addView(chips); header.addView(hs);
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(-1, -2);
        dl.topMargin = dp(10);
        header.addView(desc, dl);

        lv = new ListView(this);
        lv.setDivider(null); lv.setDividerHeight(dp(12));
        lv.setClipToPadding(false); lv.setPadding(dp(12), 0, dp(12), dp(12));
        lv.addHeaderView(header, null, false);
        adapter = new BaseAdapter() {
            public int getCount() { return related.size(); }
            public Object getItem(int i) { return related.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i, View cv, ViewGroup p) { return Cards.card(PlayerActivity.this, related.get(i), d); }
        };
        lv.setAdapter(adapter);
        lv.setOnItemClickListener((p, v, i, id) -> {
            Object o = p.getItemAtPosition(i);
            if (o instanceof Video) open(((Video) o).url());
        });
        col.addView(lv, new LinearLayout.LayoutParams(-1, 0, 1f));
        stack.addView(col, new FrameLayout.LayoutParams(-1, -1));
        setContentView(Net.wrap(this, stack));

        if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        if (getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE) setFs(true);
        handle(getIntent());
    }

    private LinearLayout.LayoutParams mlp() {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-2, -2);
        l.leftMargin = dp(8);
        return l;
    }

    // ---------- gestur: dobel-tap ±10 dtk, tahan = 2x, geser kiri/kanan = kecerahan/volume (layar penuh), geser atas = layar penuh ----------
    private void setupGestures() {
        final GestureDetector gd = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { totalDy = 0; volAcc = -1; return true; }
            @Override public boolean onDoubleTap(MotionEvent e) {
                consumeUp = true;
                boolean right = e.getX() > pv.getWidth() / 2f;
                long np = player.getCurrentPosition() + (right ? 10000 : -10000);
                long du = player.getDuration();
                np = Math.max(0, du > 0 ? Math.min(np, du) : np);
                player.seekTo(np);
                hud(right ? "10 detik ⏩" : "⏪ 10 detik");
                return true;
            }
            @Override public boolean onDoubleTapEvent(MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_UP) consumeUp = true;
                return false;
            }
            @Override public void onLongPress(MotionEvent e) {
                longPress = true; consumeUp = true;
                player.setPlaybackParameters(new PlaybackParameters(2f));
                hud("⏩ 2x");
            }
            @Override public boolean onScroll(MotionEvent e1, MotionEvent e2, float dx, float dy) {
                if (e1 == null || longPress || Math.abs(dy) < Math.abs(dx)) return false;
                consumeUp = true; totalDy += dy;
                if (fs) {
                    if (e1.getX() < pv.getWidth() / 2f) brightness(dy / pv.getHeight());
                    else volume(dy / pv.getHeight());
                } else if (totalDy > dp(80)) { setFs(true); totalDy = -1e9f; }
                return true;
            }
        });
        pv.setOnTouchListener((v, e) -> {
            gd.onTouchEvent(e);
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                if (longPress) { longPress = false; player.setPlaybackParameters(new PlaybackParameters(curSpeed)); }
                if (consumeUp) { consumeUp = false; return true; }
            }
            return false;
        });
    }

    private void hud(String t) {
        hud.setText(t);
        hud.animate().cancel();
        hud.setAlpha(1f);
        hud.animate().alpha(0f).setStartDelay(500).setDuration(300).start();
    }

    private void brightness(float delta) {
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        float cur = lp.screenBrightness < 0 ? 0.5f : lp.screenBrightness;
        cur = Math.max(0.02f, Math.min(1f, cur + delta));
        lp.screenBrightness = cur;
        getWindow().setAttributes(lp);
        hud("☀ " + Math.round(cur * 100) + "%");
    }

    private void volume(float delta) {
        AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
        int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        if (volAcc < 0) volAcc = am.getStreamVolume(AudioManager.STREAM_MUSIC) / (float) max;
        volAcc = Math.max(0f, Math.min(1f, volAcc + delta));
        am.setStreamVolume(AudioManager.STREAM_MUSIC, Math.round(volAcc * max), 0);
        hud("🔊 " + Math.round(volAcc * 100) + "%");
    }

    // ---------- muat & putar ----------
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); handle(i); }

    private void open(String url) {
        Intent i = new Intent(this, PlayerActivity.class).setData(Uri.parse(url));
        setIntent(i); handle(i);
    }

    private void handle(Intent in) {
        String url = null;
        if (in.getData() != null) url = in.getData().toString();
        else {
            String t = in.getStringExtra(Intent.EXTRA_TEXT);
            if (t != null) { Matcher m = Pattern.compile("https?://\\S+").matcher(t); if (m.find()) url = m.group(); }
        }
        if (url == null) { finish(); return; }
        final String u = url;
        if (u.equals(PlayerHolder.url) && PlayerHolder.info != null) { bind(PlayerHolder.info, false); return; }
        title.setText("Memuat…");
        new Thread(() -> {
            try {
                final StreamInfo si = StreamInfo.getInfo(u);
                runOnUiThread(() -> { PlayerHolder.url = u; PlayerHolder.info = si; bind(si, true); });
            } catch (Throwable e) {
                runOnUiThread(() -> title.setText((Auth.loggedIn(this) ? "" : "Login dulu lewat tombol Login di beranda (YouTube memblokir akses anonim).\n\n") + "Gagal memuat: " + e));
            }
        }).start();
    }

    private void bind(StreamInfo si, boolean start) {
        info = si;
        title.setText(si.getName());
        sub.setText(si.getUploaderName() + (si.getViewCount() >= 0 ? "  •  " + Cards.count(si.getViewCount()) + " x ditonton" : ""));
        try {
            String c = Rf.text(si.getDescription());
            if (!c.trim().isEmpty()) {
                desc.setText(c.contains("<") || c.contains("&") ? Html.fromHtml(c.replace("\n", "<br>"), 0) : c);
                desc.setVisibility(View.VISIBLE);
            } else desc.setVisibility(View.GONE);
        } catch (Throwable ignored) { desc.setVisibility(View.GONE); }
        String th = si.getThumbnails().isEmpty() ? "" : si.getThumbnails().get(si.getThumbnails().size() - 1).getUrl();
        PlayerHolder.title = si.getName(); PlayerHolder.channel = si.getUploaderName(); PlayerHolder.thumb = th;
        Cards.blur(this, th, ambient);
        related.clear();
        for (InfoItem i : si.getRelatedItems()) if (i instanceof StreamInfoItem) related.add(Cards.from((StreamInfoItem) i));
        adapter.notifyDataSetChanged();
        lv.setSelection(0);
        if (start) {
            play(0);
            Intent s = new Intent(this, PlaybackService.class);
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(s); else startService(s);
        }
    }

    private void play(long pos) {
        try {
            player.setMediaSource(build(info, height), pos);
            player.setPlaybackParameters(new PlaybackParameters(curSpeed));
            player.prepare(); player.setPlayWhenReady(true);
        } catch (Throwable e) { title.setText("Gagal memutar: " + e); }
    }

    private MediaSource build(StreamInfo si, int maxH) {
        ProgressiveMediaSource.Factory f = new ProgressiveMediaSource.Factory(
                new DefaultHttpDataSource.Factory().setUserAgent(Net.UA));
        VideoStream v = null;
        for (VideoStream s : si.getVideoOnlyStreams()) {
            if (s.getHeight() > maxH) continue;
            if (v == null || s.getHeight() > v.getHeight()
                    || (s.getHeight() == v.getHeight() && s.getFormat() == MediaFormat.MPEG_4 && v.getFormat() != MediaFormat.MPEG_4)) v = s;
        }
        AudioStream a = null;
        for (AudioStream s : si.getAudioStreams()) {
            boolean m4a = s.getFormat() == MediaFormat.M4A;
            if (a == null || (m4a && a.getFormat() != MediaFormat.M4A)
                    || (m4a == (a.getFormat() == MediaFormat.M4A) && s.getAverageBitrate() > a.getAverageBitrate())) a = s;
        }
        if (v != null && a != null) {
            return new MergingMediaSource(
                    f.createMediaSource(MediaItem.fromUri(Uri.parse(v.getContent()))),
                    f.createMediaSource(MediaItem.fromUri(Uri.parse(a.getContent()))));
        }
        return f.createMediaSource(MediaItem.fromUri(Uri.parse(si.getVideoStreams().get(0).getContent())));
    }

    // ---------- menu ----------
    private void pickQuality() {
        if (info == null) return;
        TreeSet<Integer> hs = new TreeSet<>(Collections.reverseOrder());
        for (VideoStream s : info.getVideoOnlyStreams()) if (s.getHeight() <= 1080) hs.add(s.getHeight());
        if (hs.isEmpty()) { Toast.makeText(this, "Hanya satu kualitas tersedia", Toast.LENGTH_SHORT).show(); return; }
        final Integer[] arr = hs.toArray(new Integer[0]);
        String[] labels = new String[arr.length];
        for (int i = 0; i < arr.length; i++) labels[i] = arr[i] + "p";
        new AlertDialog.Builder(this).setTitle("Kualitas").setItems(labels, (dlg, i) -> {
            height = arr[i]; play(player.getCurrentPosition());
        }).show();
    }

    private void pickSpeed() {
        final float[] v = {0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f};
        String[] l = new String[v.length];
        for (int i = 0; i < v.length; i++) l[i] = v[i] == 1f ? "Normal" : v[i] + "x";
        new AlertDialog.Builder(this).setTitle("Kecepatan").setItems(l, (dlg, i) -> {
            curSpeed = v[i]; player.setPlaybackParameters(new PlaybackParameters(curSpeed));
        }).show();
    }

    private void openChannel() {
        if (info == null) return;
        String u = info.getUploaderUrl();
        if (u == null || !u.contains("/channel/")) { Toast.makeText(this, "Channel tidak tersedia", Toast.LENGTH_SHORT).show(); return; }
        startActivity(new Intent(this, ChannelActivity.class)
                .putExtra("id", u.substring(u.lastIndexOf('/') + 1)).putExtra("name", info.getUploaderName()));
    }

    private void showComments() {
        if (PlayerHolder.url.isEmpty()) return;
        Toast.makeText(this, "Memuat komentar…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            try {
                Object ci = Class.forName("org.schabi.newpipe.extractor.comments.CommentsInfo")
                        .getMethod("getInfo", String.class).invoke(null, PlayerHolder.url);
                List<?> list = (List<?>) Rf.call(ci, "getRelatedItems");
                final List<String[]> rows = new ArrayList<>();
                for (Object it : list) {
                    String likes = "";
                    try { likes = Rf.str(Rf.call(it, "getLikeCount")); } catch (Exception ignored) { }
                    String date = "";
                    try { date = Rf.str(Rf.call(it, "getTextualUploadDate")); } catch (Exception ignored) { }
                    String body = Rf.text(Rf.call(it, "getCommentText"));
                    if (body.contains("<")) body = Html.fromHtml(body, 0).toString();
                    rows.add(new String[]{Rf.str(Rf.call(it, "getUploaderName")), date, body, likes});
                }
                runOnUiThread(() -> {
                    if (rows.isEmpty()) { Toast.makeText(this, "Tidak ada komentar", Toast.LENGTH_SHORT).show(); return; }
                    LinearLayout box2 = new LinearLayout(this);
                    box2.setOrientation(LinearLayout.VERTICAL);
                    box2.setPadding(dp(12), dp(8), dp(12), dp(8));
                    for (String[] r : rows) {
                        TextView tv = new TextView(this);
                        tv.setText(r[0] + (r[1].isEmpty() ? "" : "  •  " + r[1]) + "\n" + r[2] + (r[3].isEmpty() ? "" : "\n👍 " + r[3]));
                        tv.setTextColor(0xFFFFFFFF); tv.setTextSize(13);
                        tv.setPadding(dp(12), dp(10), dp(12), dp(10)); tv.setBackground(Net.pane(14, d));
                        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                        lp.bottomMargin = dp(8);
                        box2.addView(tv, lp);
                    }
                    ScrollView sv = new ScrollView(this); sv.addView(box2);
                    new AlertDialog.Builder(this).setTitle("Komentar").setView(sv).setPositiveButton("Tutup", null).show();
                });
            } catch (Throwable e) {
                runOnUiThread(() -> Toast.makeText(this, "Komentar gagal: " + e, Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    private void share() {
        if (PlayerHolder.url.isEmpty()) return;
        Intent s = new Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, PlayerHolder.title + "\n" + PlayerHolder.url);
        startActivity(Intent.createChooser(s, "Bagikan"));
    }

    // ---------- layar penuh / rotasi / PiP ----------
    private void setFs(boolean on) {
        if (fs == on) return;
        fs = on;
        if (on) setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        else {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
            h.postDelayed(() -> { if (!fs) setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED); }, 1500);
        }
        lv.setVisibility(on ? View.GONE : View.VISIBLE);
        box.setLayoutParams(new LinearLayout.LayoutParams(-1, on ? -1 : playerH));
        getWindow().getDecorView().setSystemUiVisibility(on
                ? View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY : 0);
    }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        if (!inPip) setFs(c.orientation == Configuration.ORIENTATION_LANDSCAPE);   // putar HP = layar penuh otomatis
    }

    @Override public void onBackPressed() { if (fs) setFs(false); else super.onBackPressed(); }

    @Override protected void onUserLeaveHint() {
        if (Build.VERSION.SDK_INT >= 26 && player != null && player.isPlaying())
            enterPictureInPictureMode(new PictureInPictureParams.Builder().setAspectRatio(new Rational(16, 9)).build());
    }

    @Override public void onPictureInPictureModeChanged(boolean in, Configuration c) {
        super.onPictureInPictureModeChanged(in, c);
        inPip = in;
        pv.setUseController(!in);
        lv.setVisibility(in || fs ? View.GONE : View.VISIBLE);
    }

    @Override protected void onDestroy() {
        player.removeListener(ended);
        pv.setPlayer(null);
        super.onDestroy();   // pemutar tetap jalan di latar
    }
}
