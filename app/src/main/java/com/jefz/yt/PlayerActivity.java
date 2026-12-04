package com.jefz.yt;

import android.app.Activity;
import android.app.PictureInPictureParams;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.Rational;
import android.widget.*;

import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.MediaSource;
import androidx.media3.exoplayer.source.MergingMediaSource;
import androidx.media3.exoplayer.source.ProgressiveMediaSource;
import androidx.media3.ui.PlayerView;

import org.schabi.newpipe.extractor.stream.AudioStream;
import org.schabi.newpipe.extractor.stream.StreamInfo;
import org.schabi.newpipe.extractor.stream.VideoStream;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class PlayerActivity extends Activity {
    private ExoPlayer player;
    private TextView title;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Net.init(); Net.glass(this);
        float d = getResources().getDisplayMetrics().density;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFitsSystemWindows(true);
        PlayerView pv = new PlayerView(this);
        player = new ExoPlayer.Builder(this).setHandleAudioBecomingNoisy(true).build();
        player.setWakeMode(C.WAKE_MODE_NETWORK);   // lanjut putar saat layar mati / app di latar
        pv.setPlayer(player);
        root.addView(pv, new LinearLayout.LayoutParams(-1, getResources().getDisplayMetrics().widthPixels * 9 / 16));
        title = new TextView(this);
        title.setTextColor(0xFFFFFFFF); title.setTextSize(16); title.setText("Memuat…");
        title.setPadding((int) (16 * d), (int) (14 * d), (int) (16 * d), (int) (14 * d));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins((int) (12 * d), (int) (12 * d), (int) (12 * d), 0);
        title.setBackground(Net.pane(18, d));
        root.addView(title, lp);
        setContentView(root);

        String url = null;
        if (getIntent().getData() != null) url = getIntent().getData().toString();
        else {
            String t = getIntent().getStringExtra(android.content.Intent.EXTRA_TEXT);
            if (t != null) { Matcher m = Pattern.compile("https?://\\S+").matcher(t); if (m.find()) url = m.group(); }
        }
        if (url == null) { finish(); return; }
        final String u = url;
        new Thread(() -> {
            try {
                StreamInfo info = StreamInfo.getInfo(u);
                final MediaSource src = build(info);
                runOnUiThread(() -> {
                    title.setText(info.getName());
                    player.setMediaSource(src); player.prepare(); player.play();
                });
            } catch (Exception e) {
                runOnUiThread(() -> title.setText("Gagal memutar: " + e.getMessage()));
            }
        }).start();
    }

    private MediaSource build(StreamInfo info) {
        ProgressiveMediaSource.Factory f = new ProgressiveMediaSource.Factory(
                new DefaultHttpDataSource.Factory().setUserAgent(Net.UA));
        VideoStream v = null;
        for (VideoStream s : info.getVideoOnlyStreams())
            if (s.getHeight() <= 1080 && (v == null || s.getHeight() > v.getHeight())) v = s;
        AudioStream a = null;
        for (AudioStream s : info.getAudioStreams())
            if (a == null || s.getAverageBitrate() > a.getAverageBitrate()) a = s;
        if (v != null && a != null) {
            return new MergingMediaSource(
                    f.createMediaSource(MediaItem.fromUri(Uri.parse(v.getContent()))),
                    f.createMediaSource(MediaItem.fromUri(Uri.parse(a.getContent()))));
        }
        return f.createMediaSource(MediaItem.fromUri(Uri.parse(info.getVideoStreams().get(0).getContent())));
    }

    @Override protected void onUserLeaveHint() {
        if (Build.VERSION.SDK_INT >= 26 && player != null && player.isPlaying())
            enterPictureInPictureMode(new PictureInPictureParams.Builder().setAspectRatio(new Rational(16, 9)).build());
    }

    @Override protected void onDestroy() { super.onDestroy(); if (player != null) player.release(); }
}
