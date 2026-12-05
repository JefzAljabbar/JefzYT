package com.jefz.yt;

import android.content.Context;
import android.content.SharedPreferences;
import android.webkit.CookieManager;

import org.json.*;

import java.io.IOException;
import java.security.MessageDigest;
import java.util.*;

import okhttp3.*;

/** Login Google (cookie dari WebView) + ambil Beranda/Langganan lewat API internal YouTube. */
public final class Auth {
    private Auth() { }

    private static SharedPreferences sp(Context c) { return c.getSharedPreferences("auth", Context.MODE_PRIVATE); }
    public static String cookie(Context c) { return sp(c).getString("cookie", ""); }
    public static boolean loggedIn(Context c) { return cookie(c).contains("APISID"); }
    public static void save(Context c, String ck) { sp(c).edit().putString("cookie", ck).apply(); }
    public static void logout(Context c) {
        sp(c).edit().clear().apply();
        CookieManager.getInstance().removeAllCookies(null);
    }

    private static String cv(String ck, String name) {
        for (String s : ck.split(";\\s*")) if (s.startsWith(name + "=")) return s.substring(name.length() + 1);
        return null;
    }

    static String sapisidHash(String ck) throws Exception {
        String sid = cv(ck, "SAPISID");
        if (sid == null) sid = cv(ck, "__Secure-3PAPISID");
        long ts = System.currentTimeMillis() / 1000;
        MessageDigest md = MessageDigest.getInstance("SHA-1");
        byte[] h = md.digest((ts + " " + sid + " https://www.youtube.com").getBytes("UTF-8"));
        StringBuilder sb = new StringBuilder();
        for (byte x : h) sb.append(String.format("%02x", x));
        return "SAPISIDHASH " + ts + "_" + sb;
    }

    /** browseId: FEwhat_to_watch (beranda) atau FEsubscriptions (langganan). */
    public static List<Video> browse(Context c, String browseId) throws Exception {
        String ck = cookie(c);
        String json = "{\"context\":{\"client\":{\"clientName\":\"WEB\",\"clientVersion\":\"2.20240701.00.00\",\"hl\":\"id\",\"gl\":\"ID\"}},\"browseId\":\"" + browseId + "\"}";
        Request r = new Request.Builder().url("https://www.youtube.com/youtubei/v1/browse?prettyPrint=false")
                .post(RequestBody.create(json, MediaType.parse("application/json")))
                .header("User-Agent", Net.UA).header("Cookie", ck)
                .header("Authorization", sapisidHash(ck))
                .header("Origin", "https://www.youtube.com").header("X-Origin", "https://www.youtube.com")
                .header("X-Goog-AuthUser", "0").build();
        try (Response res = Net.CLIENT.newCall(r).execute()) {
            if (!res.isSuccessful()) throw new IOException("HTTP " + res.code() + " (login kadaluarsa? coba login ulang)");
            List<Video> out = new ArrayList<>();
            walk(new JSONObject(res.body().string()), out, new HashSet<>());
            return out;
        }
    }

    private static void walk(Object o, List<Video> out, Set<String> seen) {
        if (o instanceof JSONObject) {
            JSONObject j = (JSONObject) o;
            JSONObject v = j.optJSONObject("videoRenderer");
            if (v != null && seen.add(v.optString("videoId"))) {
                JSONArray th = v.optJSONObject("thumbnail") != null ? v.optJSONObject("thumbnail").optJSONArray("thumbnails") : null;
                String tu = th != null && th.length() > 0 ? th.optJSONObject(th.length() - 1).optString("url") : "";
                String ch = txt(v.optJSONObject("ownerText"));
                if (ch.isEmpty()) ch = txt(v.optJSONObject("longBylineText"));
                String meta = txt(v.optJSONObject("viewCountText"));
                String pub = txt(v.optJSONObject("publishedTimeText"));
                if (!pub.isEmpty()) meta += (meta.isEmpty() ? "" : " • ") + pub;
                out.add(new Video(v.optString("videoId"), txt(v.optJSONObject("title")), ch, tu, meta, txt(v.optJSONObject("lengthText"))));
                return;
            }
            JSONObject lv = j.optJSONObject("lockupViewModel");
            if (lv != null) {
                String id = lv.optString("contentId");
                if ("LOCKUP_CONTENT_TYPE_VIDEO".equals(lv.optString("contentType")) && !id.isEmpty() && seen.add(id)) {
                    Object t = p(lv, "metadata", "lockupMetadataViewModel", "title", "content");
                    Object ch = p(lv, "metadata", "lockupMetadataViewModel", "metadata", "contentMetadataViewModel",
                            "metadataRows", "#0", "metadataParts", "#0", "text", "content");
                    StringBuilder mt = new StringBuilder();
                    Object parts = p(lv, "metadata", "lockupMetadataViewModel", "metadata", "contentMetadataViewModel",
                            "metadataRows", "#1", "metadataParts");
                    if (parts instanceof JSONArray) {
                        JSONArray pa = (JSONArray) parts;
                        for (int i = 0; i < pa.length(); i++) {
                            Object x = p(pa.opt(i), "text", "content");
                            if (x != null) mt.append(mt.length() > 0 ? " • " : "").append(x);
                        }
                    }
                    out.add(new Video(id, t == null ? "" : t.toString(), ch == null ? "" : ch.toString(),
                            "https://i.ytimg.com/vi/" + id + "/hqdefault.jpg", mt.toString(), ""));
                }
                return;
            }
            Iterator<String> k = j.keys();
            while (k.hasNext()) walk(j.opt(k.next()), out, seen);
        } else if (o instanceof JSONArray) {
            JSONArray a = (JSONArray) o;
            for (int i = 0; i < a.length(); i++) walk(a.opt(i), out, seen);
        }
    }

    private static Object p(Object o, String... ks) {
        try {
            for (String k : ks) {
                if (o == null) return null;
                o = k.startsWith("#") ? ((JSONArray) o).opt(Integer.parseInt(k.substring(1))) : ((JSONObject) o).opt(k);
            }
            return o;
        } catch (Exception e) { return null; }
    }

    private static String txt(JSONObject o) {
        if (o == null) return "";
        if (o.has("simpleText")) return o.optString("simpleText");
        JSONArray r = o.optJSONArray("runs");
        StringBuilder sb = new StringBuilder();
        if (r != null) for (int i = 0; i < r.length(); i++) sb.append(r.optJSONObject(i).optString("text"));
        return sb.toString();
    }
}
