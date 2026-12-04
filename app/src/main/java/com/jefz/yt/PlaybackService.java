package com.jefz.yt;

import android.app.*;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.os.IBinder;

import androidx.media3.common.Player;
import androidx.media3.ui.PlayerNotificationManager;

import com.bumptech.glide.Glide;
import com.bumptech.glide.request.target.CustomTarget;
import com.bumptech.glide.request.transition.Transition;

/** Foreground service: notifikasi kontrol + putar di latar / layar mati. */
public class PlaybackService extends Service {
    private static final String CH = "play";
    private static final int ID = 7;
    private PlayerNotificationManager nm;

    @Override public void onCreate() {
        super.onCreate();
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel c = new NotificationChannel(CH, getString(R.string.channel_play), NotificationManager.IMPORTANCE_LOW);
            getSystemService(NotificationManager.class).createNotificationChannel(c);
        }
        nm = new PlayerNotificationManager.Builder(this, ID, CH)
            .setMediaDescriptionAdapter(new PlayerNotificationManager.MediaDescriptionAdapter() {
                public CharSequence getCurrentContentTitle(Player p) { return PlayerHolder.title; }
                public PendingIntent createCurrentContentIntent(Player p) {
                    Intent i = new Intent(PlaybackService.this, PlayerActivity.class)
                            .setData(Uri.parse(PlayerHolder.url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    return PendingIntent.getActivity(PlaybackService.this, 0, i,
                            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
                }
                public CharSequence getCurrentContentText(Player p) { return PlayerHolder.channel; }
                public Bitmap getCurrentLargeIcon(Player p, PlayerNotificationManager.BitmapCallback cb) {
                    Glide.with(getApplicationContext()).asBitmap().load(PlayerHolder.thumb).into(new CustomTarget<Bitmap>() {
                        @Override public void onResourceReady(Bitmap b, Transition<? super Bitmap> t) { cb.onBitmap(b); }
                        @Override public void onLoadCleared(Drawable d) { }
                    });
                    return null;
                }
            })
            .setNotificationListener(new PlayerNotificationManager.NotificationListener() {
                public void onNotificationPosted(int id, Notification n, boolean ongoing) {
                    if (ongoing) startForeground(id, n); else stopForeground(false);
                }
                public void onNotificationCancelled(int id, boolean byUser) {
                    stopForeground(true); stopSelf();
                }
            }).build();
        nm.setSmallIcon(android.R.drawable.ic_media_play);
        nm.setUseStopAction(true);
        nm.setPlayer(PlayerHolder.get(this));
    }

    @Override public int onStartCommand(Intent i, int f, int s) {
        // wajib memanggil startForeground cepat; notifikasi asli menggantikannya
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, CH) : new Notification.Builder(this);
        startForeground(ID, b.setSmallIcon(android.R.drawable.ic_media_play).setContentTitle(PlayerHolder.title).build());
        return START_NOT_STICKY;
    }

    @Override public void onDestroy() { if (nm != null) nm.setPlayer(null); super.onDestroy(); }
    @Override public IBinder onBind(Intent i) { return null; }
}
