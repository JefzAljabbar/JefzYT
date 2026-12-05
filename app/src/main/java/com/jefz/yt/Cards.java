package com.jefz.yt;

import android.app.Activity;
import android.graphics.Outline;
import android.graphics.PorterDuff;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.*;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.resource.bitmap.RoundedCorners;
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions;

import org.schabi.newpipe.extractor.stream.StreamInfoItem;

import java.util.Locale;

/** Kartu kaca + helper blur latar. */
public final class Cards {
    private Cards() { }

    static String one(double v) {
        String s = String.format(Locale.US, "%.1f", v);
        return s.endsWith(".0") ? s.substring(0, s.length() - 2) : s;
    }

    public static String count(long n) {
        if (n < 0) return "";
        if (n >= 1_000_000_000L) return one(n / 1e9) + "B";
        if (n >= 1_000_000L) return one(n / 1e6) + "M";
        if (n >= 1000) return one(n / 1e3) + "K";
        return String.valueOf(n);
    }

    public static String dur(long s) {
        if (s <= 0) return "";
        long h = s / 3600, m = (s % 3600) / 60, x = s % 60;
        return h > 0 ? String.format(Locale.US, "%d:%02d:%02d", h, m, x) : String.format(Locale.US, "%d:%02d", m, x);
    }

    public static Video from(StreamInfoItem s) {
        String th = s.getThumbnails().isEmpty() ? "" : s.getThumbnails().get(s.getThumbnails().size() - 1).getUrl();
        String meta = s.getViewCount() >= 0 ? count(s.getViewCount()) + " views" : "";
        if (s.getTextualUploadDate() != null) meta += (meta.isEmpty() ? "" : " • ") + s.getTextualUploadDate();
        return new Video(s.getUrl().replaceAll(".*v=", ""), s.getName(), s.getUploaderName(), th, meta, dur(s.getDuration()));
    }

    /** Isi ImageView dengan versi blur (diperkecil lalu dihaluskan) + transisi halus. */
    public static void blur(Activity a, String url, ImageView iv) {
        if (url == null || url.isEmpty()) return;
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        iv.setColorFilter(0x880A0A0A, PorterDuff.Mode.SRC_OVER);
        Glide.with(a).load(url).override(20, 12).centerCrop()
                .transition(DrawableTransitionOptions.withCrossFade(500)).into(iv);
    }

    public static View card(Activity a, Video it, float d) {
        FrameLayout f = new FrameLayout(a);
        f.setBackgroundColor(0x22121212);
        final float r = 18 * d;
        f.setClipToOutline(true);
        f.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), r); }
        });
        ImageView bg = new ImageView(a);
        blur(a, it.thumb, bg);
        bg.setAlpha(0.7f);
        f.addView(bg, new FrameLayout.LayoutParams(-1, -1));
        View shine = new View(a);
        shine.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0x30FFFFFF, 0x06FFFFFF}));
        f.addView(shine, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout c = new LinearLayout(a);
        c.setOrientation(LinearLayout.VERTICAL);
        int p = Math.round(8 * d);
        c.setPadding(p, p, p, p);
        FrameLayout tf = new FrameLayout(a);
        ImageView iv = new ImageView(a);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        tf.addView(iv, new FrameLayout.LayoutParams(-1, -1));
        if (!it.thumb.isEmpty())
            Glide.with(a).load(it.thumb).transform(new RoundedCorners(Math.round(12 * d)))
                    .transition(DrawableTransitionOptions.withCrossFade(250)).into(iv);
        if (!it.dur.isEmpty()) {
            TextView b = new TextView(a);
            b.setText(it.dur); b.setTextColor(0xFFFFFFFF); b.setTextSize(11);
            b.setPadding(Math.round(6 * d), Math.round(2 * d), Math.round(6 * d), Math.round(2 * d));
            GradientDrawable g = new GradientDrawable();
            g.setColor(0xCC000000); g.setCornerRadius(6 * d);
            b.setBackground(g);
            FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.END);
            bp.setMargins(0, 0, p, p);
            tf.addView(b, bp);
        }
        int w = a.getResources().getDisplayMetrics().widthPixels - Math.round(56 * d);
        c.addView(tf, new LinearLayout.LayoutParams(-1, w * 9 / 16));
        TextView t = new TextView(a);
        t.setText(it.title); t.setTextColor(0xFFFFFFFF); t.setTextSize(15);
        t.setMaxLines(2); t.setPadding(p / 2, p, p / 2, 0);
        c.addView(t);
        TextView s = new TextView(a);
        s.setText(it.channel + (it.meta.isEmpty() ? "" : " • " + it.meta));
        s.setTextColor(0xFFD0D0D0); s.setTextSize(12); s.setMaxLines(1);
        s.setPadding(p / 2, 2, p / 2, 0);
        c.addView(s);
        f.addView(c, new FrameLayout.LayoutParams(-1, -2));

        GradientDrawable fg = new GradientDrawable();
        fg.setCornerRadius(r);
        fg.setStroke(Math.max(1, Math.round(d)), 0x66FFFFFF);
        f.setForeground(fg);
        return f;
    }

    /** Baris ringkas: thumbnail kiri, teks kanan (riwayat, playlist, antrean). */
    public static View row(Activity a, Video it, float d, boolean hi) {
        int p = Math.round(8 * d);
        LinearLayout r = new LinearLayout(a);
        r.setPadding(p, p / 2, p, p / 2);
        if (hi) r.setBackgroundColor(0x33FFFFFF);
        FrameLayout tf = new FrameLayout(a);
        ImageView iv = new ImageView(a);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        tf.addView(iv, new FrameLayout.LayoutParams(-1, -1));
        if (!it.thumb.isEmpty())
            Glide.with(a).load(it.thumb).transform(new RoundedCorners(Math.round(8 * d))).into(iv);
        String bt = it.type.equals("p") ? "Mix/List" : it.dur;
        if (!bt.isEmpty()) {
            TextView b = new TextView(a);
            b.setText(bt); b.setTextColor(0xFFFFFFFF); b.setTextSize(11);
            b.setPadding(Math.round(5 * d), Math.round(1 * d), Math.round(5 * d), Math.round(1 * d));
            GradientDrawable g = new GradientDrawable();
            g.setColor(0xCC000000); g.setCornerRadius(5 * d);
            b.setBackground(g);
            FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.END);
            bp.setMargins(0, 0, p / 2, p / 2);
            tf.addView(b, bp);
        }
        r.addView(tf, new LinearLayout.LayoutParams(Math.round(160 * d), Math.round(90 * d)));
        LinearLayout tx = new LinearLayout(a);
        tx.setOrientation(LinearLayout.VERTICAL);
        tx.setPadding(p + 2, 0, 0, 0);
        TextView t = new TextView(a);
        t.setText(it.title); t.setTextColor(0xFFFFFFFF); t.setTextSize(14); t.setMaxLines(3);
        tx.addView(t);
        TextView s = new TextView(a);
        s.setText(it.channel); s.setTextColor(0xFFC8C8C8); s.setTextSize(12); s.setMaxLines(1);
        s.setPadding(0, Math.round(4 * d), 0, 0);
        tx.addView(s);
        if (!it.meta.isEmpty()) {
            TextView m = new TextView(a);
            m.setText(it.meta); m.setTextColor(0xFFA8A8A8); m.setTextSize(12); m.setMaxLines(1);
            tx.addView(m);
        }
        r.addView(tx, new LinearLayout.LayoutParams(0, -2, 1f));
        return r;
    }
}
