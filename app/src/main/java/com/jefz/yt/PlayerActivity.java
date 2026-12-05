package com.jefz.yt;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.PictureInPictureParams;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.Rational;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;

import androidx.media3.common.MediaItem;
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
    private ListView lv;
    private TextView title, sub;
    private ImageView ambient;
    private StreamInfo info;
    private final List<Video> related = new ArrayList<>();
    private BaseAdapter adapter;
    private float d;
    private boolean fs;
    private int height = 720, playerH;

    private int dp(int v) { return Math.round(v * d); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Net.init();
        d = getResources().getDisplayMetrics().density;
        player = PlayerHolder.get(this);
        playerH = Math.min(getResources().getDisplayMetrics().widthPixels, getResources().getDisplayMetrics().heightPixels) * 9 / 16;

        FrameLayout stack = new FrameLayout(this);
        ambient = new ImageView(this);
        ambient.setAlpha(0.8f);
        stack.addView(ambient, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setFitsSystemWindows(true);
        pv = new PlayerView(this);
        pv.setPlayer(player);
        pv.setFullscreenButtonClickListener(on -> setFs(on));
        col.addView(pv, new LinearLayout.LayoutParams(-1, playerH));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(dp(4), dp(10), dp(4), dp(10));
        title = new TextView(this);
        title.setTextColor(0xFFFFFFFF); title.setTextSize(17); title.setText("Memuat…");
        sub = new TextView(this);
        sub.setTextColor(0xFFCFE6F5); sub.setTextSize(12); sub.setPadding(0, dp(4), 0, dp(8));
        TextView q = new TextView(this);
        q.setText("Kualitas ▾"); q.setTextColor(0xFFFFFFFF); q.setPadding(dp(16), dp(8), dp(16), dp(8));
        q.setBackground(Net.pane(20, d));
        q.setOnClickListener(v -> pickQuality());
        header.addView(title); header.addView(sub);
        header.addView(q, new LinearLayout.LayoutParams(-2, -2));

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
            if (o instanceof Video) startActivity(new Intent(this, PlayerActivity.class).setData(Uri.parse(((Video) o).url())));
        });
        col.addView(lv, new LinearLayout.LayoutParams(-1, 0, 1f));
        stack.addView(col, new FrameLayout.LayoutParams(-1, -1));
        setContentView(Net.wrap(this, stack));

        if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        handle(getIntent());
    }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); handle(i); }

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
        sub.setText(si.getUploaderName() + (si.getViewCount() >= 0 ? "  •  " + String.format(Locale.US, "%,d", si.getViewCount()) + " x ditonton" : ""));
        String th = si.getThumbnails().isEmpty() ? "" : si.getThumbnails().get(si.getThumbnails().size() - 1).getUrl();
        PlayerHolder.title = si.getName(); PlayerHolder.channel = si.getUploaderName(); PlayerHolder.thumb = th;
        Cards.blur(this, th, ambient);
        related.clear();
        for (InfoItem i : si.getRelatedItems()) if (i instanceof StreamInfoItem) related.add(Cards.from((StreamInfoItem) i));
        adapter.notifyDataSetChanged();
        if (start) {
            play(0);
            Intent s = new Intent(this, PlaybackService.class);
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(s); else startService(s);
        }
    }

    private void play(long pos) {
        try {
            player.setMediaSource(build(info, height), pos);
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

    private void setFs(boolean on) {
        fs = on;
        setRequestedOrientation(on ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE : ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
        lv.setVisibility(on ? View.GONE : View.VISIBLE);
        pv.setLayoutParams(on ? new LinearLayout.LayoutParams(-1, -1) : new LinearLayout.LayoutParams(-1, playerH));
        getWindow().getDecorView().setSystemUiVisibility(on
                ? View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY : 0);
    }

    @Override public void onBackPressed() { if (fs) setFs(false); else super.onBackPressed(); }

    @Override protected void onUserLeaveHint() {
        if (Build.VERSION.SDK_INT >= 26 && player != null && player.isPlaying())
            enterPictureInPictureMode(new PictureInPictureParams.Builder().setAspectRatio(new Rational(16, 9)).build());
    }

    @Override public void onPictureInPictureModeChanged(boolean in, Configuration c) {
        super.onPictureInPictureModeChanged(in, c);
        pv.setUseController(!in);
        if (!in && !fs) lv.setVisibility(View.VISIBLE); else if (in) lv.setVisibility(View.GONE);
    }

    @Override protected void onDestroy() { pv.setPlayer(null); super.onDestroy(); }  // pemutar tetap jalan di latar
}
