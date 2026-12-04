package com.jefz.yt;

import android.net.Uri;

public final class AdBlocker {

    private static final String[] HOSTS = {
            "doubleclick.net",
            "googlesyndication.com",
            "googleadservices.com",
            "googletagservices.com",
            "googletagmanager.com",
            "google-analytics.com",
            "adservice.google.com",
            "pagead2.googlesyndication.com",
            "imasdk.googleapis.com",
            "static.doubleclick.net",
            "ad.youtube.com",
            "ads.youtube.com",
    };

    private static final String[] PATHS = {
            "/pagead/",
            "/api/stats/ads",
            "/api/stats/atr",
            "/ptracking",
            "/get_midroll_",
            "/youtubei/v1/player/ad_break",
            "/pcs/activeview",
            "/ad_data_",
            "/adview",
            "ad_type=",
    };

    private AdBlocker() { }

    public static boolean isAd(Uri uri) {
        if (uri == null) return false;
        String host = uri.getHost();
        if (host == null) return false;
        for (String h : HOSTS) {
            if (host.equals(h) || host.endsWith("." + h)) return true;
        }
        String full = uri.toString();
        for (String p : PATHS) {
            if (full.contains(p)) return true;
        }
        return false;
    }
}
