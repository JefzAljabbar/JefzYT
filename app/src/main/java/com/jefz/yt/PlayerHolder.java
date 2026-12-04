package com.jefz.yt;

import android.content.Context;

import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.exoplayer.ExoPlayer;

import org.schabi.newpipe.extractor.stream.StreamInfo;

/** Satu pemutar untuk seluruh aplikasi, supaya tetap jalan di latar. */
public final class PlayerHolder {
    private PlayerHolder() { }
    public static ExoPlayer player;
    public static StreamInfo info;
    public static String url = "", title = "", channel = "", thumb = "";

    public static synchronized ExoPlayer get(Context c) {
        if (player == null) {
            player = new ExoPlayer.Builder(c.getApplicationContext()).setHandleAudioBecomingNoisy(true).build();
            player.setWakeMode(C.WAKE_MODE_NETWORK);
            player.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true);
        }
        return player;
    }
}
