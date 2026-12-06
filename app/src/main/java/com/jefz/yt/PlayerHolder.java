package com.jefz.yt;

import android.content.Context;

import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.exoplayer.DefaultLoadControl;
import androidx.media3.exoplayer.ExoPlayer;

import org.schabi.newpipe.extractor.stream.StreamInfo;

import java.util.List;

/** Satu pemutar untuk seluruh aplikasi, supaya tetap jalan di latar & bisa jadi mini player. */
public final class PlayerHolder {
    private PlayerHolder() { }
    public static ExoPlayer player;
    public static StreamInfo info;
    public static String url = "", title = "", channel = "", thumb = "";
    public static List<Video> queue;
    public static int qIndex;
    public static String queueTitle;
    public static List<Video> related;
    /** Posisi video mini player di layar (px), diisi MainActivity. */
    public static float miniX, miniY, miniW;
    /** Inset nav bar saat potret & apakah tab bawah sedang tampil (orientasi-independen), diisi MainActivity. */
    public static int miniNavInset = -1;
    public static boolean miniNavShown = true;
    /** Diisi PlayerActivity selagi hidup: dir = +1 berikutnya, -1 sebelumnya. */
    public static java.util.function.IntConsumer handler;

    public static void skip(final Context ctx, final int dir) {
        if (handler != null) { handler.accept(dir); return; }
        backgroundSkip(ctx.getApplicationContext(), dir);
    }

    /** Pindah video tanpa layar (dari tombol notifikasi saat aplikasi di latar). */
    static void backgroundSkip(final Context ctx, final int dir) {
        final Video target;
        List<Video> q = queue;
        if (q != null && qIndex + dir >= 0 && qIndex + dir < q.size()) { qIndex += dir; target = q.get(qIndex); }
        else if (dir > 0 && related != null && !related.isEmpty()) { queue = null; queueTitle = null; target = related.get(0); }
        else { if (player != null) player.seekTo(0); return; }
        new Thread(() -> {
            try {
                final StreamInfo si = Streams.info(target.url());
                new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
                    info = si; url = target.url(); title = si.getName(); channel = si.getUploaderName();
                    thumb = si.getThumbnails().isEmpty() ? "" : si.getThumbnails().get(si.getThumbnails().size() - 1).getUrl();
                    get(ctx).setMediaSource(Streams.build(si, Streams.chooseHeight(ctx, si)));
                    player.prepare(); player.setPlayWhenReady(true);
                });
            } catch (Throwable ignored) { }
        }).start();
    }

    public static synchronized ExoPlayer get(Context c) {
        if (player == null) {
            // buffer besar + mulai putar cepat
            DefaultLoadControl lc = new DefaultLoadControl.Builder()
                    .setBufferDurationsMs(30000, 120000, 1200, 2500)
                    .setPrioritizeTimeOverSizeThresholds(true).build();
            player = new ExoPlayer.Builder(c.getApplicationContext()).setLoadControl(lc).setHandleAudioBecomingNoisy(true).build();
            player.setWakeMode(C.WAKE_MODE_NETWORK);
            player.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true);
        }
        return player;
    }

    public static boolean active() {
        return player != null && player.getMediaItemCount() > 0 && player.getPlaybackState() != androidx.media3.common.Player.STATE_IDLE;
    }
}
