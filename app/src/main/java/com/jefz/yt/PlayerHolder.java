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
