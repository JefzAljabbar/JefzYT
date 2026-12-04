package com.jefz.yt;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

/** Layar Pengaturan: pilih tema + on/off fitur. Dibuat lewat kode (tanpa XML layout). */
public class SettingsActivity extends Activity {

    private JTheme t;
    private ValueAnimator anim;
    private LinearLayout content;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        t = JTheme.of(Prefs.theme(this));
        applyBars();

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        applyBackground(scroll);

        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(12), dp(16), dp(28));
        scroll.addView(content, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(scroll);

        build();
    }

    private void build() {
        // Header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = label("←", 24, t.text, true);
        back.setPadding(dp(4), dp(8), dp(16), dp(8));
        back.setOnClickListener(v -> finish());
        header.addView(back);
        header.addView(label("Pengaturan", 22, t.text, true));
        content.addView(header);

        // Tema
        section("Tema");
        LinearLayout themeCard = card();
        for (int i = 0; i < JTheme.ALL.length; i++) {
            if (i > 0) themeCard.addView(divider());
            themeCard.addView(themeRow(JTheme.ALL[i]));
        }
        content.addView(themeCard);

        // Blokir iklan
        section("Blokir iklan");
        LinearLayout ads = card();
        ads.addView(switchRow("Blokir iklan di jaringan", "Tahan permintaan ke domain & URL iklan", Prefs.ADBLOCK_NET));
        ads.addView(divider());
        ads.addView(switchRow("Lewati iklan video otomatis", "Skip/percepat iklan yang tetap muncul di player", Prefs.ADBLOCK_SKIP));
        ads.addView(divider());
        ads.addView(switchRow("Sembunyikan banner & iklan feed", "Sembunyikan kartu iklan, promo, dan banner", Prefs.ADBLOCK_HIDE));
        ads.addView(divider());
        ads.addView(switchRow("Bersihkan data iklan player", "Buang data iklan dari respons video", Prefs.ADBLOCK_DATA));
        content.addView(ads);

        // Pemutaran
        section("Pemutaran");
        LinearLayout play = card();
        play.addView(switchRow("Putar di latar", "Video/audio tetap jalan saat aplikasi diminimize", Prefs.BG_PLAY));
        play.addView(divider());
        play.addView(switchRow("Picture-in-Picture", "Mode jendela kecil saat fullscreen lalu tekan Home", Prefs.PIP));
        content.addView(play);

        // Aplikasi
        section("Aplikasi");
        LinearLayout app = card();
        app.addView(switchRow("Back = minimize", "Tombol Back terakhir meminimize app, bukan menutup", Prefs.BACK_MIN));
        content.addView(app);

        // Reset
        TextView reset = label("Kembalikan ke default", 15, t.accent, true);
        reset.setGravity(Gravity.CENTER);
        reset.setPadding(dp(12), dp(16), dp(12), dp(16));
        reset.setOnClickListener(v -> { Prefs.reset(this); recreate(); });
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = dp(16);
        content.addView(reset, rlp);

        TextView note = label("Perubahan diterapkan saat kembali ke halaman video.", 12, t.sub, false);
        note.setGravity(Gravity.CENTER);
        content.addView(note);
    }

    // ---------- Baris ----------
    private View themeRow(JTheme th) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(12), dp(14), dp(12));

        View dot = new View(this);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        if (th.glass) {
            g.setOrientation(GradientDrawable.Orientation.TL_BR);
            g.setColors(new int[]{Color.parseColor("#29D3FF"), Color.parseColor("#0A4A6E"), Color.parseColor("#04121F")});
        } else {
            g.setColor(th.bg);
        }
        g.setStroke(dp(1), th.light ? Color.parseColor("#BDBDBD") : Color.parseColor("#6B6B6B"));
        dot.setBackground(g);
        row.addView(dot, new LinearLayout.LayoutParams(dp(28), dp(28)));

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(dp(14), 0, dp(8), 0);
        texts.addView(label(th.label, 16, t.text, true));
        texts.addView(label(th.desc, 12, t.sub, false));
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        boolean selected = th.id.equals(t.id);
        TextView check = label(selected ? "✓" : "", 20, t.accent, true);
        row.addView(check);

        row.setOnClickListener(v -> {
            if (!th.id.equals(Prefs.theme(this))) {
                Prefs.setTheme(this, th.id);
                recreate();
            }
        });
        return row;
    }

    private View switchRow(String title, String sub, final String key) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(12), dp(14), dp(12));

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(label(title, 16, t.text, true));
        texts.addView(label(sub, 12, t.sub, false));
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final Switch sw = new Switch(this);
        sw.setChecked(Prefs.get(this, key));
        if (Build.VERSION.SDK_INT >= 23) {
            int[][] st = {{android.R.attr.state_checked}, {}};
            sw.setThumbTintList(new ColorStateList(st, new int[]{t.accent, t.sub}));
            sw.setTrackTintList(new ColorStateList(st, new int[]{
                    withAlpha(t.accent, 0x66), withAlpha(t.sub, 0x55)}));
        }
        sw.setOnCheckedChangeListener((b, checked) -> Prefs.set(this, key, checked));
        row.addView(sw);

        row.setOnClickListener(v -> sw.toggle());
        return row;
    }

    // ---------- Util UI ----------
    private void section(String title) {
        TextView tv = label(title.toUpperCase(), 12, t.accent, true);
        tv.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(20);
        lp.bottomMargin = dp(8);
        lp.leftMargin = dp(4);
        content.addView(tv, lp);
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(16));
        g.setColor(t.surface);
        g.setStroke(dp(1), t.stroke);
        c.setBackground(g);
        return c;
    }

    private View divider() {
        View v = new View(this);
        v.setBackgroundColor(t.stroke);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1) / 2));
        lp.leftMargin = dp(14);
        lp.rightMargin = dp(14);
        v.setLayoutParams(lp);
        return v;
    }

    private TextView label(String s, int sp, int color, boolean bold) {
        TextView tv = new TextView(this);
        tv.setText(s);
        tv.setTextSize(sp);
        tv.setTextColor(color);
        if (bold) tv.setTypeface(Typeface.DEFAULT_BOLD);
        return tv;
    }

    private void applyBackground(View v) {
        if (!t.glass) {
            v.setBackgroundColor(t.bg);
            return;
        }
        // Latar "air" yang bergerak pelan
        final GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF04121F, 0xFF0A4A6E, 0xFF053B52});
        v.setBackground(g);
        final int[] a = {0xFF04121F, 0xFF0A4A6E, 0xFF053B52};
        final int[] b = {0xFF062B45, 0xFF04121F, 0xFF0B5A7A};
        final ArgbEvaluator ev = new ArgbEvaluator();
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(7000);
        anim.setRepeatMode(ValueAnimator.REVERSE);
        anim.setRepeatCount(ValueAnimator.INFINITE);
        anim.addUpdateListener(an -> {
            float f = (float) an.getAnimatedValue();
            int[] cols = new int[3];
            for (int i = 0; i < 3; i++) cols[i] = (Integer) ev.evaluate(f, a[i], b[i]);
            g.setColors(cols);
        });
        anim.start();
    }

    @SuppressWarnings("deprecation")
    private void applyBars() {
        getWindow().setStatusBarColor(t.bg);
        getWindow().setNavigationBarColor(t.bg);
        int flags = View.SYSTEM_UI_FLAG_VISIBLE;
        if (t.light) {
            if (Build.VERSION.SDK_INT >= 23) flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= 26) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        getWindow().getDecorView().setSystemUiVisibility(flags);
    }

    private static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (alpha << 24);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        if (anim != null) anim.cancel();
        super.onDestroy();
    }
}
