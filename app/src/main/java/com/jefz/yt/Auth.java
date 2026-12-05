package com.jefz.yt;

import android.content.Context;
import android.content.SharedPreferences;
import android.webkit.CookieManager;

import org.json.*;

import java.io.IOException;
import java.security.MessageDigest;
import java.util.*;

import okhttp3.*;

/** Login Google (cookie dari WebView) + API internal YouTube (browse, search, next, like, subscribe). */
public final class Auth {
    private Auth() { }

    private static SharedPreferences sp(Context c) { return c.getSharedPreferences("auth", Context.MODE_PRIVATE); }
    public static String cookie(Context c) { return sp(c).getString("cookie", ""); }
    public static boolean loggedIn(Context c) { return cookie(c).contains("APISID"); }
    public static void save(Context c, String ck) { sp(c).edit().putString("cookie", ck).apply(); }
    public static void logout(Context c) {
        sp(c).edit().clear().apply();
        Cache.clear(c);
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
        byte[] h = MessageDigest.getInstance("SHA-1").digest((ts + " " + sid + " https://www.youtube.com").getBytes("UTF-8"));
        StringBuilder sb = new StringBuilder();
        for (byte x : h) sb.append(String.format("%02x", x));
        return "SAPISIDHASH " + ts + "_" + sb;
    }

    public static final class Page {
        public final List<Video> items; public final String next, title, avatar, subs;
        Page(List<Video> i, String n, String t, String a, String s) { items = i; next = n; title = t; avatar = a; subs = s; }
    }

    public static Page pageOf(List<Video> l, String n) { return new Page(l, n, null, null, null); }

    /** Panggil endpoint InnerTube dan kembalikan JSON mentah. */
    public static String raw(Context c, String endpoint, JSONObject extra, boolean needLogin) throws Exception {
        if (needLogin && !loggedIn(c)) throw new IOException("Please log in first");
        JSONObject cl = new JSONObject().put("clientName", "WEB").put("clientVersion", "2.20240701.00.00")
                .put("hl", "en").put("gl", "ID");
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
            return res.body().string();
        }
    }

    public static Page page(Context c, String endpoint, JSONObject extra) throws Exception {
        String s = raw(c, endpoint, extra, false);
        List<Video> out = new ArrayList<>();
        String[] st = new String[4];   // 0 token, 1 judul channel, 2 avatar, 3 jumlah subscriber
        walk(new JSONObject(s), out, new HashSet<>(), st);
        return new Page(out, st[0], st[1], st[2], st[3]);
    }

    private static JSONObject findKey(Object o, String key) {
        if (o instanceof JSONObject) {
            JSONObject j = (JSONObject) o;
            if (j.optJSONObject(key) != null) return j.optJSONObject(key);
            Iterator<String> k = j.keys();
            while (k.hasNext()) { JSONObject r = findKey(j.opt(k.next()), key); if (r != null) return r; }
        } else if (o instanceof JSONArray) {
            JSONArray a = (JSONArray) o;
            for (int i = 0; i < a.length(); i++) { JSONObject r = findKey(a.opt(i), key); if (r != null) return r; }
        }
        return null;
    }

    private static String findUC(Object o) {
        if (o instanceof JSONObject) {
            JSONObject j = (JSONObject) o;
            if (j.optString("browseId").startsWith("UC")) return j.optString("browseId");
            Iterator<String> k = j.keys();
            while (k.hasNext()) { String r = findUC(j.opt(k.next())); if (r != null) return r; }
        } else if (o instanceof JSONArray) {
            JSONArray a = (JSONArray) o;
            for (int i = 0; i < a.length(); i++) { String r = findUC(a.opt(i)); if (r != null) return r; }
        }
        return null;
    }

    /** {nama, handle, avatar, channelId} akun yang login. */
    public static String[] account(Context c) throws Exception {
        JSONObject root = new JSONObject(raw(c, "account/account_menu", new JSONObject(), true));
        JSONObject h = findKey(root, "activeAccountHeaderRenderer");
        if (h == null) return null;
        return new String[]{txt(h.optJSONObject("accountName")), txt(h.optJSONObject("channelHandle")),
                lastUrl(h.optJSONObject("accountPhoto")), findUC(h)};
    }

    public static Page browse(Context c, String browseId) throws Exception {
        return page(c, "browse", new JSONObject().put("browseId", browseId));
    }

    private static String lastUrl(JSONObject th) {
        JSONArray a = th == null ? null : th.optJSONArray("thumbnails");
        return a != null && a.length() > 0 ? a.optJSONObject(a.length() - 1).optString("url") : "";
    }

    private static String ytimg(String id) { return "https://i.ytimg.com/vi/" + id + "/hqdefault.jpg"; }

    private static void walk(Object o, List<Video> out, Set<String> seen, String[] st) {
        if (o instanceof JSONObject) {
            JSONObject j = (JSONObject) o;
            JSONObject v = j.optJSONObject("videoRenderer");
            if (v == null) v = j.optJSONObject("playlistVideoRenderer");
            if (v == null) v = j.optJSONObject("playlistPanelVideoRenderer");
            if (v != null) {
                String id = v.optString("videoId");
                if (!id.isEmpty() && seen.add(id)) {
                    String ch = txt(v.optJSONObject("ownerText"));
                    if (ch.isEmpty()) ch = txt(v.optJSONObject("longBylineText"));
                    if (ch.isEmpty()) ch = txt(v.optJSONObject("shortBylineText"));
                    String meta = txt(v.optJSONObject("viewCountText"));
                    String pub = txt(v.optJSONObject("publishedTimeText"));
                    if (!pub.isEmpty()) meta += (meta.isEmpty() ? "" : " • ") + pub;
                    String t = lastUrl(v.optJSONObject("thumbnail"));
                    String d = txt(v.optJSONObject("lengthText"));
                    out.add(new Video(id, txt(v.optJSONObject("title")), ch, t.isEmpty() ? ytimg(id) : t, meta, d));
                }
                return;
            }
            JSONObject pl = j.optJSONObject("playlistRenderer");
            if (pl != null) {
                String id = pl.optString("playlistId");
                JSONArray tn = pl.optJSONArray("thumbnails");
                String t = tn != null && tn.length() > 0 ? lastUrl(tn.optJSONObject(0)) : "";
                if (!id.isEmpty() && seen.add(id))
                    out.add(new Video(id, txt(pl.optJSONObject("title")), txt(pl.optJSONObject("shortBylineText")), t,
                            pl.optString("videoCount").isEmpty() ? "" : pl.optString("videoCount") + " video", "", "p"));
                return;
            }
            JSONObject reel = j.optJSONObject("reelItemRenderer");
            if (reel != null) {
                String id = reel.optString("videoId");
                if (!id.isEmpty() && seen.add(id))
                    out.add(new Video(id, txt(reel.optJSONObject("headline")), "", ytimg(id), txt(reel.optJSONObject("viewCountText")), "", "s"));
                return;
            }
            JSONObject sl = j.optJSONObject("shortsLockupViewModel");
            if (sl != null) {
                Object id = p(sl, "onTap", "innertubeCommand", "reelWatchEndpoint", "videoId");
                Object t = p(sl, "overlayMetadata", "primaryText", "content");
                Object vw = p(sl, "overlayMetadata", "secondaryText", "content");
                if (id != null && seen.add(id.toString()))
                    out.add(new Video(id.toString(), t == null ? "" : t.toString(), "", ytimg(id.toString()), vw == null ? "" : vw.toString(), "", "s"));
                return;
            }
            JSONObject lv = j.optJSONObject("lockupViewModel");
            if (lv != null) {
                String id = lv.optString("contentId"), ty = lv.optString("contentType");
                boolean isV = "LOCKUP_CONTENT_TYPE_VIDEO".equals(ty), isP = "LOCKUP_CONTENT_TYPE_PLAYLIST".equals(ty);
                if ((isV || isP) && !id.isEmpty() && seen.add(id)) {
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
                    String th = ytimg(id);
                    if (isP) {
                        Object u = p(lv, "contentImage", "collectionThumbnailViewModel", "primaryThumbnail", "thumbnailViewModel", "image", "sources", "#0", "url");
                        th = u != null ? u.toString() : (id.startsWith("RD") && id.length() == 13 ? ytimg(id.substring(2)) : "");
                    }
                    out.add(new Video(id, t == null ? "" : t.toString(), ch == null ? "" : ch.toString(), th, mt.toString(), "", isP ? "p" : "v"));
                }
                return;
            }
            JSONObject cm = j.optJSONObject("channelMetadataRenderer");
            if (cm != null) {
                st[1] = cm.optString("title");
                JSONObject av = cm.optJSONObject("avatar");
                if (av != null) st[2] = lastUrl(av);
            }
            if (j.has("subscriberCountText") && st[3] == null) {
                JSONObject sc = j.optJSONObject("subscriberCountText");
                if (sc != null) st[3] = txt(sc);
            }
            JSONObject cc = j.optJSONObject("continuationCommand");
            if (cc != null && !cc.optString("token").isEmpty()) st[0] = cc.optString("token");
            Iterator<String> k = j.keys();
            while (k.hasNext()) walk(j.opt(k.next()), out, seen, st);
        } else if (o instanceof JSONArray) {
            JSONArray a = (JSONArray) o;
            for (int i = 0; i < a.length(); i++) walk(a.opt(i), out, seen, st);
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
