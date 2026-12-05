package com.jefz.yt;

import android.app.Activity;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.*;

/** Login Google lewat halaman resmi; hanya cookie yang disimpan, password tidak pernah dibaca aplikasi. */
public class LoginActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        WebView w = new WebView(this);
        WebSettings s = w.getSettings();
        s.setJavaScriptEnabled(true); s.setDomStorageEnabled(true);
        // UA browser biasa (tanpa "wv") supaya Google mengizinkan login
        s.setUserAgentString("Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36");
        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true); cm.setAcceptThirdPartyCookies(w, true);
        w.setWebViewClient(new WebViewClient() {
            @Override public void onPageStarted(WebView v, String url, Bitmap f) { check(url); }
            @Override public void onPageFinished(WebView v, String url) { check(url); }
            private void check(String url) {
                // Halaman bisa m.youtube.com / www.youtube.com; yang penting sudah di youtube.com (bukan accounts.google.com)
                String host = url == null ? "" : Uri.parse(url).getHost();
                if (host != null && host.endsWith("youtube.com")) {
                    String ck = CookieManager.getInstance().getCookie("https://www.youtube.com");
                    if (ck != null && ck.contains("APISID")) {
                        CookieManager.getInstance().flush();
                        Auth.save(LoginActivity.this, ck);
                        finish();
                    }
                }
            }
        });
        setContentView(w);
        w.loadUrl("https://accounts.google.com/ServiceLogin?service=youtube&continue=https%3A%2F%2Fwww.youtube.com%2F");
    }
}
