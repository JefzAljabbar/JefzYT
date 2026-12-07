package com.jefz.yt;

import android.content.Context;
import android.net.Uri;

import androidx.media3.common.MediaItem;
import androidx.media3.datasource.okhttp.OkHttpDataSource;
import androidx.media3.exoplayer.source.MediaSource;
import androidx.media3.exoplayer.source.MergingMediaSource;
import androidx.media3.exoplayer.source.ProgressiveMediaSource;
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter;

import org.schabi.newpipe.extractor.MediaFormat;
import org.schabi.newpipe.extractor.stream.AudioStream;
import org.schabi.newpipe.extractor.stream.StreamInfo;
import org.schabi.newpipe.extractor.stream.VideoStream;

import java.util.*;

/** Memilih stream & membangun sumber media (HTTP/2 lewat OkHttp supaya cepat). */
final class Streams {
    private Streams() { }

    private static final LinkedHashMap<String, Object[]> IC = new LinkedHashMap<>();

    /** StreamInfo dengan cache 10 menit (putar ulang / video berikutnya jadi instan). */
    static StreamInfo info(String url) throws Exception {
        synchronized (IC) {
            Object[] e = IC.get(url);
            if (e != null && System.currentTimeMillis() - (Long) e[0] < 600_000) return (StreamInfo) e[1];
        }
        StreamInfo si = null;
        Exception last = null;
        // Bot-check bisa muncul sesekali karena IP keluar Worker berganti-ganti: ulangi dengan koneksi baru.
        for (int i = 0; i < 6 && si == null; i++) {
            try {
                si = StreamInfo.getInfo(url);
            } catch (Exception e) {
                last = e;
                String m = String.valueOf(e);
                if (!(m.contains("SignInConfirmNotBot") || m.contains("not a bot") || m.contains("LOGIN_REQUIRED"))) throw e;
                Net.CLIENT.connectionPool().evictAll();
                Thread.sleep(400L + 300L * i);
            }
        }
        if (si == null) throw last;
        synchronized (IC) {
            IC.put(url, new Object[]{System.currentTimeMillis(), si});
            while (IC.size() > 16) IC.remove(IC.keySet().iterator().next());
        }
        return si;
    }

    static void prefetch(final String url) {
        synchronized (IC) { if (IC.containsKey(url)) return; }
        new Thread(() -> { try { info(url); } catch (Throwable ignored) { } }).start();
    }

    /** Resolusi menurut label YouTube (sisi pendek): video vertikal/Shorts 1080x1920 = 1080p, bukan 1920. */
    static int res(VideoStream s) {
        try {
            String r = s.getResolution();
            if (r != null) {
                int n = 0, i = 0;
                while (i < r.length() && Character.isDigit(r.charAt(i))) n = n * 10 + (r.charAt(i++) - '0');
                if (n > 0) return n;
            }
        } catch (Throwable ignored) { }
        int w = s.getWidth(), h = s.getHeight();
        return (w > 0 && h > w) ? w : h;
    }

    static TreeSet<Integer> heights(StreamInfo si) {
        TreeSet<Integer> hs = new TreeSet<>(Collections.reverseOrder());
        for (VideoStream s : si.getVideoOnlyStreams()) if (res(s) <= 1080) hs.add(res(s));
        if (hs.isEmpty()) for (VideoStream s : si.getVideoStreams()) hs.add(res(s));
        return hs;
    }

    /** Auto untuk Shorts: kualitas tertinggi yang muat di jaringan, minimal 480p, maksimal 1080p. */
    static int autoShortsHeight(Context c, StreamInfo si) {
        long bps = DefaultBandwidthMeter.getSingletonInstance(c).getBitrateEstimate();
        TreeSet<Integer> hs = heights(si);   // urut dari tinggi ke rendah
        int low = 0;
        for (int h : hs) {
            if (h < 480 || h > 1080) continue;
            if (bps > 0 && need(h) * 1.4 <= bps) return h;
            low = h;                           // yang terendah (>= 480) sampai sekarang
        }
        if (bps <= 0) { for (int h : hs) if (h >= 480 && h <= 720) return h; }   // belum terukur: 720/480
        return low > 0 ? low : 360;
    }

    private static long need(int h) {   // perkiraan bit/detik yang dibutuhkan
        if (h >= 1080) return 5_000_000; if (h >= 720) return 2_800_000; if (h >= 480) return 1_400_000;
        if (h >= 360) return 800_000; if (h >= 240) return 400_000; return 200_000;
    }

    /** Tinggi video yang dipakai: manual (tersimpan) atau otomatis menurut kecepatan jaringan. */
    static int chooseHeight(Context c, StreamInfo si) {
        String q = Store.quality(c);
        if (!q.equals("auto")) { try { return Integer.parseInt(q); } catch (Exception ignored) { } }
        long bps = DefaultBandwidthMeter.getSingletonInstance(c).getBitrateEstimate();
        TreeSet<Integer> hs = heights(si);
        int last = 360;
        for (int h : hs) { last = h; if (need(h) * 1.4 <= bps) return h; }
        return last;
    }

    static MediaSource build(StreamInfo si, int maxH) {
        final OkHttpDataSource.Factory ok = new OkHttpDataSource.Factory(Net.CLIENT).setUserAgent(Net.UA);
        androidx.media3.datasource.DataSource.Factory df = () -> new ChunkedDataSource(ok.createDataSource());
        ProgressiveMediaSource.Factory f = new ProgressiveMediaSource.Factory(df);
        // kualitas rendah: pakai stream gabungan (1 permintaan, tidak di-throttle) -> langsung main
        if (maxH <= 360 && !si.getVideoStreams().isEmpty()) {
            VideoStream m = null;
            for (VideoStream x : si.getVideoStreams()) if (m == null || res(x) > res(m)) m = x;
            return f.createMediaSource(MediaItem.fromUri(Uri.parse(m.getContent())));
        }
        VideoStream v = null;
        for (VideoStream s : si.getVideoOnlyStreams()) {
            if (res(s) > maxH) continue;
            if (v == null || res(s) > res(v)
                    || (res(s) == res(v) && s.getFormat() == MediaFormat.MPEG_4 && v.getFormat() != MediaFormat.MPEG_4)) v = s;
        }
        AudioStream a = null;
        for (AudioStream s : si.getAudioStreams()) {
            if (a == null || rank(s) > rank(a) || (rank(s) == rank(a) && s.getAverageBitrate() > a.getAverageBitrate())) a = s;
        }
        if (v != null && a != null) {
            return new MergingMediaSource(
                    f.createMediaSource(MediaItem.fromUri(Uri.parse(v.getContent()))),
                    f.createMediaSource(MediaItem.fromUri(Uri.parse(a.getContent()))));
        }
        return f.createMediaSource(MediaItem.fromUri(Uri.parse(si.getVideoStreams().get(0).getContent())));
    }

    /** Prioritas: trek audio asli (bukan dubbing), lalu M4A. */
    private static int rank(AudioStream s) {
        int r = s.getFormat() == MediaFormat.M4A ? 1 : 0;
        try {
            Object t = Rf.call(s, "getAudioTrackType");
            if (t != null && t.toString().equals("ORIGINAL")) r += 4;
            else if (t != null) r -= 2;   // DUBBED / DESCRIPTIVE / SECONDARY
        } catch (Exception ignored) { }
        return r;
    }

    static void invalidate(String url) { synchronized (IC) { IC.remove(url); } }

    static String avatar(StreamInfo si) {
        try {
            Object l = Rf.call(si, "getUploaderAvatars");
            if (l instanceof List && !((List<?>) l).isEmpty()) {
                List<?> li = (List<?>) l;
                return Rf.str(Rf.call(li.get(li.size() - 1), "getUrl"));
            }
        } catch (Exception ignored) { }
        try { Object u = Rf.call(si, "getUploaderAvatarUrl"); if (u != null) return u.toString(); } catch (Exception ignored) { }
        return null;
    }

    static MediaSource file(String path) {
        return new ProgressiveMediaSource.Factory(new androidx.media3.datasource.DefaultDataSource.Factory(Net.ctx))
                .createMediaSource(MediaItem.fromUri(Uri.fromFile(new java.io.File(path))));
    }
}
