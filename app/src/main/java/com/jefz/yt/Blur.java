package com.jefz.yt;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.widget.ImageView;

import java.util.List;

/** Blur "kaca" sungguhan: menggambar isi di belakang bar ke bitmap kecil, dikaburkan, lalu dipasang sebagai latar bar. */
final class Blur {
    private Blur() { }

    static void render(List<View> srcs, int top, int h, int w, ImageView target) {
        if (w <= 0 || h <= 0) return;
        final int S = 6;
        int bw = Math.max(2, w / S), bh = Math.max(2, h / S);
        Bitmap bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        c.drawColor(0xFF050505);
        c.scale(bw / (float) w, bh / (float) h);
        c.translate(0, -top);
        for (View v : srcs) {
            if (v == null || v.getVisibility() != View.VISIBLE || v.getWidth() == 0) continue;
            int sc = c.save();
            if (v.getAlpha() < 1f) c.saveLayerAlpha(null, (int) (v.getAlpha() * 255));
            try { v.draw(c); } catch (Throwable ignored) { }
            c.restoreToCount(sc);
        }
        int[] a = new int[bw * bh], b = new int[bw * bh];
        bmp.getPixels(a, 0, bw, 0, 0, bw, bh);
        for (int i = 0; i < 2; i++) { pass(a, b, bw, bh, 2, true); pass(b, a, bw, bh, 2, false); }
        bmp.setPixels(a, 0, bw, 0, 0, bw, bh);
        target.setImageBitmap(bmp);
    }

    private static void pass(int[] src, int[] dst, int w, int h, int r, boolean horiz) {
        int lines = horiz ? h : w, len = horiz ? w : h;
        for (int line = 0; line < lines; line++) {
            for (int i = 0; i < len; i++) {
                int a = 0, rr = 0, g = 0, bb = 0, n = 0;
                for (int k = -r; k <= r; k++) {
                    int j = i + k;
                    if (j < 0 || j >= len) continue;
                    int p = horiz ? src[line * w + j] : src[j * w + line];
                    a += p >>> 24; rr += (p >> 16) & 255; g += (p >> 8) & 255; bb += p & 255; n++;
                }
                int o = ((a / n) << 24) | ((rr / n) << 16) | ((g / n) << 8) | (bb / n);
                if (horiz) dst[line * w + i] = o; else dst[i * w + line] = o;
            }
        }
    }
}
