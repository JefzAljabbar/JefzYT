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
    private static Net inst;
    private final OkHttpClient client = new OkHttpClient();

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
        okhttp3.Response res = client.newCall(b.build()).execute();
        if (res.code() == 429) { res.close(); throw new ReCaptchaException("captcha", r.url()); }
        String text = res.body() != null ? res.body().string() : "";
        return new Response(res.code(), res.message(), res.headers().toMultimap(), text, res.request().url().toString());
    }

    /** Window tembus penuh; di Android 12+ latar di belakang jadi blur (kaca buram). */
    public static void glass(Activity a) {
        Window w = a.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(0x5504182A));
        if (Build.VERSION.SDK_INT >= 31) w.setBackgroundBlurRadius(70);
    }

    public static GradientDrawable pane(float dp, float density) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(0x26FFFFFF);
        g.setStroke(Math.round(density), 0x55FFFFFF);
        g.setCornerRadius(dp * density);
        return g;
    }
}
