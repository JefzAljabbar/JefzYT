package com.jefz.yt;

import android.app.Activity;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.Window;

import org.schabi.newpipe.extractor.NewPipe;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.downloader.Request;
import org.schabi.newpipe.extractor.downloader.Response;
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.RequestBody;

/** Downloader untuk NewPipeExtractor + helper tema kaca. */
public final class Net extends Downloader {
    public static final String UA = "Mozilla/5.0 (Windows NT 10.0; rv:128.0) Gecko/20100101 Firefox/128.0";
    public static android.content.Context ctx;
    private static Net inst;
    public static final OkHttpClient CLIENT = build();

    private static OkHttpClient build() {
        okhttp3.Dispatcher dp = new okhttp3.Dispatcher();
        dp.setMaxRequests(64); dp.setMaxRequestsPerHost(16);
        return new OkHttpClient.Builder().dispatcher(dp)
                .connectionPool(new okhttp3.ConnectionPool(12, 5, java.util.concurrent.TimeUnit.MINUTES))
                .connectTimeout(8, java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(20, java.util.concurrent.TimeUnit.SECONDS).build();
    }

    public static synchronized void init() {
        if (inst == null) { inst = new Net(); NewPipe.init(inst); }
    }

    @Override
    public Response execute(Request r) throws IOException, ReCaptchaException {
        byte[] data = r.dataToSend();
        String m = r.httpMethod();
        RequestBody body = data != null ? RequestBody.create(data, (MediaType) null)
                : ("POST".equals(m) ? RequestBody.create(new byte[0], (MediaType) null) : null);
        okhttp3.Request.Builder b = new okhttp3.Request.Builder().url(r.url()).method(m, body).header("User-Agent", UA);
        for (Map.Entry<String, List<String>> e : r.headers().entrySet()) {
            b.removeHeader(e.getKey());
            for (String v : e.getValue()) b.addHeader(e.getKey(), v);
        }
        String url = r.url();
        boolean yt = url.contains("youtube.com") || url.contains("youtubei.googleapis.com");
        okhttp3.Request base;
        okhttp3.Request signed = null;
        if (ctx != null && yt && Auth.loggedIn(ctx)) {
            // pakai sesi login supaya tidak diblokir "Sign in to confirm you're not a bot"
            // dan agar pencarian/tontonan masuk riwayat akun Google
            String ck = Auth.cookie(ctx);
            b.header("Cookie", ck);
            base = b.build();
            // tanda tangan login untuk endpoint player & search (youtube.com maupun youtubei.googleapis.com)
            if (url.contains("/youtubei/v1/player") || url.contains("/youtubei/v1/search")) {
                try {
                    okhttp3.Request.Builder sb = base.newBuilder()
                            .header("X-Goog-AuthUser", "0").header("X-Origin", "https://www.youtube.com")
                            .header("Authorization", Auth.sapisidHash(ck));
                    if (url.contains("youtube.com/")) sb.header("Origin", "https://www.youtube.com");
                    signed = sb.build();
                } catch (Exception ignored) { }
            }
        } else {
            base = b.build();
        }
        okhttp3.Response res = CLIENT.newCall(signed != null ? signed : base).execute();
        String text = res.body() != null ? res.body().string() : "";
        // Kalau permintaan bertanda tangan ditolak / dibalas HTML, ulangi tanpa tanda tangan (perilaku lama).
        if (signed != null && ((res.code() >= 400 && res.code() != 429) || text.trim().startsWith("<"))) {
            res.close();
            res = CLIENT.newCall(base).execute();
            text = res.body() != null ? res.body().string() : "";
        }
        if (res.code() == 429) { res.close(); throw new ReCaptchaException("captcha", r.url()); }
        return new Response(res.code(), res.message(), res.headers().toMultimap(), text, res.request().url().toString());
    }

    /** Latar air beranimasi di belakang konten. */
    public static android.view.View wrap(Activity a, android.view.View content) {
        final JTheme th = JTheme.cur();
        a.getWindow().setBackgroundDrawable(new ColorDrawable(th.bg));
        android.widget.FrameLayout f = new android.widget.FrameLayout(a);
        f.addView(new WaterView(a), new android.widget.FrameLayout.LayoutParams(-1, -1));
        f.addView(content, new android.widget.FrameLayout.LayoutParams(-1, -1));
        // ikon status bar / nav bar gelap untuk tema terang
        android.view.View dv = a.getWindow().getDecorView();
        int fl = dv.getSystemUiVisibility();
        int light = android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        dv.setSystemUiVisibility(th.light ? (fl | light) : (fl & ~light));
        // tema terang: ikon vektor putih diwarnai ulang agar tetap terlihat
        if (th.light) {
            f.getViewTreeObserver().addOnGlobalLayoutListener(() -> tintIcons(f, th.text));
        }
        return f;
    }

    private static void tintIcons(android.view.View v, int color) {
        if (v instanceof android.widget.ImageView) {
            android.widget.ImageView iv = (android.widget.ImageView) v;
            if (iv.getDrawable() instanceof android.graphics.drawable.VectorDrawable && iv.getColorFilter() == null) {
                iv.setColorFilter(color, android.graphics.PorterDuff.Mode.SRC_IN);
            }
        } else if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) tintIcons(g.getChildAt(i), color);
        }
    }

    public static GradientDrawable pane(float dp, float density) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(JTheme.cur().paneFill);
        g.setStroke(Math.round(density), JTheme.cur().paneStroke);
        g.setCornerRadius(dp * density);
        return g;
    }
}
