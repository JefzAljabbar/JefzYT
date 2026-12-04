package com.jefz.yt;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Map;
import java.util.TreeMap;

/** Penyimpanan pengaturan JefzYT (on/off fitur + tema). */
public final class Prefs {

    public static final String ADBLOCK_NET = "adblock_net";     // blokir domain/URL iklan
    public static final String ADBLOCK_SKIP = "adblock_skip";   // skip iklan video otomatis
    public static final String ADBLOCK_HIDE = "adblock_hide";   // sembunyikan banner/iklan feed
    public static final String ADBLOCK_DATA = "adblock_data";   // buang data iklan dari respons player
    public static final String BG_PLAY = "bg_play";             // putar di latar
    public static final String PIP = "pip";                     // Picture-in-Picture
    public static final String BACK_MIN = "back_min";           // Back = minimize, bukan tutup app
    public static final String THEME = "theme";

    public static final String THEME_WHITE = "white";
    public static final String THEME_DARK = "dark";
    public static final String THEME_BLACK = "black";
    public static final String THEME_GLASS = "glass";

    public static final String FAB_X = "fab_x";
    public static final String FAB_Y = "fab_y";

    private Prefs() { }

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences("jefzyt_settings", Context.MODE_PRIVATE);
    }

    public static boolean get(Context c, String key) {
        return sp(c).getBoolean(key, true); // semua fitur default ON
    }

    public static void set(Context c, String key, boolean v) {
        sp(c).edit().putBoolean(key, v).apply();
    }

    public static String theme(Context c) {
        return sp(c).getString(THEME, THEME_DARK);
    }

    public static void setTheme(Context c, String id) {
        sp(c).edit().putString(THEME, id).apply();
    }

    public static float getFloat(Context c, String key, float def) {
        return sp(c).getFloat(key, def);
    }

    public static void setFloat(Context c, String key, float v) {
        sp(c).edit().putFloat(key, v).apply();
    }

    /** Kembalikan semua pengaturan ke default (posisi tombol tidak ikut direset). */
    public static void reset(Context c) {
        SharedPreferences.Editor e = sp(c).edit();
        for (String k : sp(c).getAll().keySet()) {
            if (!k.startsWith("fab_")) e.remove(k);
        }
        e.apply();
    }

    /** Tanda tangan pengaturan; berubah kalau ada pengaturan yang diganti. */
    public static String signature(Context c) {
        TreeMap<String, Object> m = new TreeMap<>();
        for (Map.Entry<String, ?> en : sp(c).getAll().entrySet()) {
            if (!en.getKey().startsWith("fab_")) m.put(en.getKey(), en.getValue());
        }
        return m.toString() + "|" + get(c, ADBLOCK_NET) + get(c, ADBLOCK_SKIP) + get(c, ADBLOCK_HIDE)
                + get(c, ADBLOCK_DATA) + get(c, BG_PLAY) + get(c, PIP) + get(c, BACK_MIN) + theme(c);
    }
}
