package com.jefz.yt;

import android.graphics.Color;

/** Warna tema native (Pengaturan, tombol, status bar). Tema web ada di assets/theme.js. */
public final class JTheme {
    public final String id;
    public final String label;
    public final String desc;
    public final int bg, surface, stroke, text, sub, accent;
    public final boolean light;
    public final boolean glass;

    private JTheme(String id, String label, String desc, int bg, int surface, int stroke,
                   int text, int sub, int accent, boolean light, boolean glass) {
        this.id = id; this.label = label; this.desc = desc;
        this.bg = bg; this.surface = surface; this.stroke = stroke;
        this.text = text; this.sub = sub; this.accent = accent;
        this.light = light; this.glass = glass;
    }

    public static final JTheme WHITE = new JTheme(Prefs.THEME_WHITE, "Putih", "Terang, bersih",
            Color.parseColor("#FFFFFF"), Color.parseColor("#F2F2F2"), Color.parseColor("#E0E0E0"),
            Color.parseColor("#0F0F0F"), Color.parseColor("#606060"), Color.parseColor("#FF0033"), true, false);

    public static final JTheme DARK = new JTheme(Prefs.THEME_DARK, "Gelap", "Gelap standar YouTube",
            Color.parseColor("#0F0F0F"), Color.parseColor("#212121"), Color.parseColor("#303030"),
            Color.parseColor("#F1F1F1"), Color.parseColor("#AAAAAA"), Color.parseColor("#FF0033"), false, false);

    public static final JTheme BLACK = new JTheme(Prefs.THEME_BLACK, "Hitam", "Hitam pekat (hemat baterai layar AMOLED)",
            Color.parseColor("#000000"), Color.parseColor("#121212"), Color.parseColor("#262626"),
            Color.parseColor("#FFFFFF"), Color.parseColor("#9A9A9A"), Color.parseColor("#FF0033"), false, false);

    public static final JTheme GLASS = new JTheme(Prefs.THEME_GLASS, "Glasses Blur Water", "Kaca transparan, blur, nuansa air",
            Color.parseColor("#061826"), Color.parseColor("#2EFFFFFF"), Color.parseColor("#47FFFFFF"),
            Color.parseColor("#FFFFFF"), Color.parseColor("#BCD6E8"), Color.parseColor("#29D3FF"), false, true);

    public static final JTheme[] ALL = { WHITE, DARK, BLACK, GLASS };

    public static JTheme of(String id) {
        for (JTheme t : ALL) if (t.id.equals(id)) return t;
        return DARK;
    }
}
