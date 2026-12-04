package com.jefz.yt;

import android.app.Activity;
import android.graphics.Outline;
import android.graphics.PorterDuff;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.*;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.resource.bitmap.RoundedCorners;

import org.schabi.newpipe.extractor.stream.StreamInfoItem;

/** Kartu kaca: latar = thumbnail yang di-blur (diperkecil lalu dihaluskan), ditimpa tint + kilau + garis tepi. */
public final class Cards {
    private Cards() { }

    public static Video from(StreamInfoItem s) {
        String th = s.getThumbnails().isEmpty() ? "" : s.getThumbnails().get(s.getThumbnails().size() - 1).getUrl();
        return new Video(s.getUrl().replaceAll(".*v=", ""), s.getName(), s.getUploaderName(), th);
    }

    /** Isi ImageView dengan versi blur dari gambar. */
    public static void blur(Activity a, String url, ImageView iv) {
        if (url == null || url.isEmpty()) return;
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        iv.setColorFilter(0x88041829, PorterDuff.Mode.SRC_OVER);
        Glide.with(a).load(url).override(20, 12).centerCrop().into(iv);
    }

    public static View card(Activity a, Video it, float d) {
        FrameLayout f = new FrameLayout(a);
        f.setBackgroundColor(0x33061C30);
        final float r = 18 * d;
        f.setClipToOutline(true);
        f.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), r); }
        });
        ImageView bg = new ImageView(a);
        blur(a, it.thumb, bg);
        f.addView(bg, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout c = new LinearLayout(a);
        c.setOrientation(LinearLayout.VERTICAL);
        int p = Math.round(8 * d);
        c.setPadding(p, p, p, p);
        ImageView iv = new ImageView(a);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        int w = a.getResources().getDisplayMetrics().widthPixels - Math.round(56 * d);
        c.addView(iv, new LinearLayout.LayoutParams(-1, w * 9 / 16));
        if (!it.thumb.isEmpty())
            Glide.with(a).load(it.thumb).transform(new RoundedCorners(Math.round(12 * d))).into(iv);
        TextView t = new TextView(a);
        t.setText(it.title); t.setTextColor(0xFFFFFFFF); t.setTextSize(15);
        t.setMaxLines(2); t.setPadding(p / 2, p, p / 2, 0);
        c.addView(t);
        TextView s = new TextView(a);
        s.setText(it.channel); s.setTextColor(0xFFCFE6F5); s.setTextSize(12);
        s.setPadding(p / 2, 2, p / 2, 0);
        c.addView(s);
        f.addView(c, new FrameLayout.LayoutParams(-1, -2));

        GradientDrawable fg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0x38FFFFFF, 0x08FFFFFF});
        fg.setCornerRadius(r);
        fg.setStroke(Math.max(1, Math.round(d)), 0x66FFFFFF);
        f.setForeground(fg);
        return f;
    }
}
