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

    public static final class Page {
        public final List<Video> items; public final String next;
        Page(List<Video> i, String n) { items = i; next = n; }
    }

    /** Panggil endpoint InnerTube (browse / search). extra: browseId, query, params, continuation. */
    public static Page page(Context c, String endpoint, JSONObject extra) throws Exception {
        JSONObject cl = new JSONObject().put("clientName", "WEB").put("clientVersion", "2.20240701.00.00")
                .put("hl", "id").put("gl", "ID");
        JSONObject body = new JSONObject().put("context", new JSONObject().put("client", cl));
        Iterator<String> k = extra.keys();
        while (k.hasNext()) { String key = k.next(); body.put(key, extra.get(key)); }
        Request.Builder rb = new Request.Builder().url("https://www.youtube.com/youtubei/v1/" + endpoint + "?prettyPrint=false")
                .post(RequestBody.create(body.toString(), MediaType.parse("application/json")))
                .header("User-Agent", Net.UA).header("Origin", "https://www.youtube.com");
        if (loggedIn(c)) {
            String ck = cookie(c);
            rb.header("Cookie", ck).header("Authorization", sapisidHash(ck))
              .header("X-Origin", "https://www.youtube.com").header("X-Goog-AuthUser", "0");
        }
        try (Response res = Net.CLIENT.newCall(rb.build()).execute()) {
            if (!res.isSuccessful()) throw new IOException("HTTP " + res.code() + (loggedIn(c) ? " (login kadaluarsa? coba login ulang)" : ""));
            List<Video> out = new ArrayList<>();
            String[] tok = {null};
            walk(new JSONObject(res.body().string()), out, new HashSet<>(), tok);
            return new Page(out, tok[0]);
        }
    }

    public static Page pageOf(List<Video> l, String n) { return new Page(l, n); }

    public static Page browse(Context c, String browseId) throws Exception {
        return page(c, "browse", new JSONObject().put("browseId", browseId));
    }

    private static void walk(Object o, List<Video> out, Set<String> seen, String[] tok) {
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
            JSONObject cc = j.optJSONObject("continuationCommand");
            if (cc != null && !cc.optString("token").isEmpty()) tok[0] = cc.optString("token");
            Iterator<String> k = j.keys();
            while (k.hasNext()) walk(j.opt(k.next()), out, seen, tok);
        } else if (o instanceof JSONArray) {
            JSONArray a = (JSONArray) o;
            for (int i = 0; i < a.length(); i++) walk(a.opt(i), out, seen, tok);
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
