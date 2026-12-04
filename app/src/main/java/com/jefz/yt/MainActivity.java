package com.jefz.yt;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.PictureInPictureParams;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.Rational;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.ProgressBar;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends Activity {

    private static final String HOME = "https://m.youtube.com/";

    private FrameLayout root;
    private WebView web;
    private ProgressBar progress;
    private View customView;
    private WebChromeClient.CustomViewCallback customCallback;
    private String adblockJs = "";
    private String themeJs = "";
    private ImageView fab;
    private JTheme theme;
    private String lastSig = "";
    private boolean netBlock = true;
    private boolean inPip = false;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        theme = JTheme.of(Prefs.theme(this));
        lastSig = Prefs.signature(this);
        netBlock = Prefs.get(this, Prefs.ADBLOCK_NET);

        adblockJs = readAsset("adblock.js");
        themeJs = readAsset("theme.js");

        root = new FrameLayout(this);

        web = new WebView(this);
        root.addView(web, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setProgressTintList(ColorStateList.valueOf(theme.accent));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(3), Gravity.TOP);
        root.addView(progress, lp);

        setContentView(root);
        setupFab();
        applyNativeTheme();

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setSupportZoom(false);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        if (Build.VERSION.SDK_INT >= 29 && Build.VERSION.SDK_INT < 33) {
            s.setForceDark(WebSettings.FORCE_DARK_OFF); // tema diatur sendiri oleh JefzYT
        }

        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(web, true);

        web.setWebViewClient(new Client());
        web.setWebChromeClient(new Chrome());

        syncThemeCookie();
        if (savedInstanceState != null) {
            web.restoreState(savedInstanceState);
        } else {
            web.loadUrl(resolveIntent(getIntent()));
        }
    }

    // ================= Navigasi & blokir iklan =================
    private class Client extends WebViewClient {
        @Override
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) {
            Uri u = req.getUrl();
            String host = u.getHost() == null ? "" : u.getHost();
            String scheme = u.getScheme() == null ? "" : u.getScheme();

            if (scheme.equals("intent") || scheme.equals("vnd.youtube")) {
                return true; // jangan lempar ke aplikasi YouTube resmi
            }
            if (isInternal(host)) return false;

            try {
                startActivity(new Intent(Intent.ACTION_VIEW, u));
            } catch (ActivityNotFoundException ignored) { }
            return true;
        }

        @Override
        public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest req) {
            if (netBlock && AdBlocker.isAd(req.getUrl())) {
                return new WebResourceResponse("text/plain", "utf-8",
                        new ByteArrayInputStream(new byte[0]));
            }
            return super.shouldInterceptRequest(view, req);
        }

        @Override
        public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
            inject();
        }

        @Override
        public void onPageCommitVisible(WebView view, String url) {
            inject();
        }

        @Override
        public void onPageFinished(WebView view, String url) {
            inject();
            CookieManager.getInstance().flush();
        }

        @Override
        public void doUpdateVisitedHistory(WebView view, String url, boolean isReload) {
            inject();
        }
    }

    private boolean isInternal(String host) {
        return host.endsWith("youtube.com") || host.equals("youtu.be")
                || host.endsWith("accounts.google.com") || host.endsWith("google.com")
                || host.endsWith("google.co.id") || host.endsWith("gstatic.com")
                || host.endsWith("googleusercontent.com") || host.endsWith("ytimg.com");
    }

    private String cfgJs() {
        return "window.__jefzCfg={"
                + "skip:" + Prefs.get(this, Prefs.ADBLOCK_SKIP)
                + ",hide:" + Prefs.get(this, Prefs.ADBLOCK_HIDE)
                + ",data:" + Prefs.get(this, Prefs.ADBLOCK_DATA)
                + ",bg:" + Prefs.get(this, Prefs.BG_PLAY)
                + ",theme:'" + theme.id + "'};\n";
    }

    private void inject() {
        if (web == null) return;
        web.evaluateJavascript(cfgJs() + themeJs + "\n" + adblockJs, null);
    }

    // ================= Fullscreen & progress =================
    private class Chrome extends WebChromeClient {
        @Override
        public void onProgressChanged(WebView view, int p) {
            progress.setProgress(p);
            progress.setVisibility(p >= 100 ? View.GONE : View.VISIBLE);
            if (p > 30) inject();
        }

        @Override
        public void onShowCustomView(View view, CustomViewCallback callback) {
            if (customView != null) { callback.onCustomViewHidden(); return; }
            customView = view;
            customCallback = callback;
            root.addView(view, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            web.setVisibility(View.GONE);
            fab.setVisibility(View.GONE);
            setFullscreen(true);
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        }

        @Override
        public void onHideCustomView() {
            exitFullscreen();
        }
    }

    private void exitFullscreen() {
        if (customView == null) return;
        root.removeView(customView);
        customView = null;
        web.setVisibility(View.VISIBLE);
        if (!inPip) fab.setVisibility(View.VISIBLE);
        setFullscreen(false);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
        if (customCallback != null) customCallback.onCustomViewHidden();
        customCallback = null;
    }

    @SuppressWarnings("deprecation")
    private void setFullscreen(boolean on) {
        View d = getWindow().getDecorView();
        if (on) {
            d.setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            applySystemBars();
        }
    }

    // ================= Picture-in-Picture =================
    @Override
    protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        if (customView != null && Prefs.get(this, Prefs.PIP) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                enterPictureInPictureMode(new PictureInPictureParams.Builder()
                        .setAspectRatio(new Rational(16, 9)).build());
            } catch (Exception ignored) { }
        }
    }

    @Override
    public void onPictureInPictureModeChanged(boolean inPip, Configuration cfg) {
        super.onPictureInPictureModeChanged(inPip, cfg);
        this.inPip = inPip;
        fab.setVisibility(inPip || customView != null ? View.GONE : View.VISIBLE);
    }

    // ================= Intent (link & share) =================
    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        String url = resolveIntent(intent);
        if (!url.equals(HOME) || Intent.ACTION_VIEW.equals(intent.getAction())) {
            exitFullscreen();
            web.loadUrl(url);
        }
    }

    private String resolveIntent(Intent intent) {
        if (intent == null) return HOME;
        String raw = null;
        if (Intent.ACTION_VIEW.equals(intent.getAction()) && intent.getData() != null) {
            raw = intent.getData().toString();
        } else if (Intent.ACTION_SEND.equals(intent.getAction())) {
            String text = intent.getStringExtra(Intent.EXTRA_TEXT);
            if (text != null) {
                Matcher m = Pattern.compile("https?://\\S+").matcher(text);
                if (m.find()) raw = m.group();
            }
        }
        if (raw == null) return HOME;
        return normalize(raw);
    }

    private String normalize(String url) {
        Uri u = Uri.parse(url);
        String host = u.getHost() == null ? "" : u.getHost();
        if (host.equals("youtu.be")) {
            String id = u.getLastPathSegment();
            String t = u.getQueryParameter("t");
            return "https://m.youtube.com/watch?v=" + id + (t != null ? "&t=" + t : "");
        }
        if (host.endsWith("youtube.com") && !host.startsWith("music.")) {
            return url.replaceFirst("://(www\\.)?youtube\\.com", "://m.youtube.com");
        }
        return url;
    }

    // ================= Lifecycle =================
    @Override
    public void onBackPressed() {
        if (customView != null) { exitFullscreen(); return; }
        if (web.canGoBack()) { web.goBack(); return; }
        if (Prefs.get(this, Prefs.BACK_MIN)) {
            moveTaskToBack(true); // tetap jalan di latar, tidak menutup aplikasi
        } else {
            finish();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        // Kalau "Putar di latar" aktif, web.onPause() sengaja TIDAK dipanggil agar audio tetap jalan.
        if (!Prefs.get(this, Prefs.BG_PLAY) && !inPip) web.onPause();
        CookieManager.getInstance().flush();
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.onResume();
        String sig = Prefs.signature(this);
        if (!sig.equals(lastSig)) {
            lastSig = sig;
            netBlock = Prefs.get(this, Prefs.ADBLOCK_NET);
            theme = JTheme.of(Prefs.theme(this));
            applyNativeTheme();
            boolean cookieChanged = syncThemeCookie();
            if (cookieChanged) web.reload(); else inject();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        web.saveState(outState);
    }

    @Override
    protected void onDestroy() {
        if (web != null) {
            root.removeView(web);
            web.destroy();
        }
        super.onDestroy();
    }

    // ================= Tema & tombol Pengaturan =================
    private void applyNativeTheme() {
        root.setBackgroundColor(theme.bg);
        web.setBackgroundColor(theme.bg);
        progress.setProgressTintList(ColorStateList.valueOf(theme.accent));
        applySystemBars();
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(theme.glass ? Color.parseColor("#59FFFFFF")
                : (theme.light ? Color.parseColor("#CCF2F2F2") : Color.parseColor("#CC212121")));
        g.setStroke(dp(1), theme.stroke);
        fab.setBackground(g);
        fab.setColorFilter(theme.light ? Color.parseColor("#0F0F0F") : Color.WHITE);
    }

    @SuppressWarnings("deprecation")
    private void applySystemBars() {
        getWindow().setStatusBarColor(theme.bg);
        getWindow().setNavigationBarColor(theme.bg);
        int flags = View.SYSTEM_UI_FLAG_VISIBLE;
        if (theme.light) {
            if (Build.VERSION.SDK_INT >= 23) flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= 26) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        if (customView == null) getWindow().getDecorView().setSystemUiVisibility(flags);
    }

    /** Samakan tema YouTube (cookie PREF f6) dengan tema aplikasi. true = cookie berubah. */
    private boolean syncThemeCookie() {
        String want = theme.light ? "80000" : "400"; // 80000 = terang, 400 = gelap
        CookieManager cm = CookieManager.getInstance();
        String all = cm.getCookie("https://m.youtube.com");
        String pref = "";
        if (all != null) {
            for (String part : all.split(";")) {
                part = part.trim();
                if (part.startsWith("PREF=")) pref = part.substring(5);
            }
        }
        Map<String, String> m = new LinkedHashMap<>();
        if (!pref.isEmpty()) {
            for (String kv : pref.split("&")) {
                int i = kv.indexOf('=');
                if (i > 0) m.put(kv.substring(0, i), kv.substring(i + 1));
            }
        }
        if (want.equals(m.get("f6"))) return false;
        m.put("f6", want);
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : m.entrySet()) {
            if (sb.length() > 0) sb.append('&');
            sb.append(e.getKey()).append('=').append(e.getValue());
        }
        cm.setCookie("https://m.youtube.com",
                "PREF=" + sb + "; Domain=.youtube.com; Path=/; Secure; Max-Age=31536000");
        cm.flush();
        return true;
    }

    private void setupFab() {
        fab = new ImageView(this);
        fab.setImageResource(R.drawable.ic_settings);
        fab.setPadding(dp(9), dp(9), dp(9), dp(9));
        fab.setAlpha(0.72f);
        fab.setContentDescription("Pengaturan");
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(40), dp(40));
        root.addView(fab, lp);

        root.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> positionFab());

        fab.setOnTouchListener(new View.OnTouchListener() {
            float sx, sy, dx, dy;
            boolean moved;

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        sx = e.getRawX(); sy = e.getRawY();
                        dx = v.getX() - sx; dy = v.getY() - sy;
                        moved = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        if (Math.abs(e.getRawX() - sx) > dp(8) || Math.abs(e.getRawY() - sy) > dp(8)) moved = true;
                        if (moved) {
                            v.setX(Math.max(0, Math.min(root.getWidth() - v.getWidth(), e.getRawX() + dx)));
                            v.setY(Math.max(0, Math.min(root.getHeight() - v.getHeight(), e.getRawY() + dy)));
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (!moved) {
                            startActivity(new Intent(MainActivity.this, SettingsActivity.class));
                        } else {
                            boolean left = v.getX() + v.getWidth() / 2f < root.getWidth() / 2f;
                            float tx = left ? dp(4) : root.getWidth() - v.getWidth() - dp(4);
                            v.animate().x(tx).setDuration(150).start();
                            Prefs.setFloat(MainActivity.this, Prefs.FAB_X, left ? 0f : 1f);
                            Prefs.setFloat(MainActivity.this, Prefs.FAB_Y,
                                    v.getY() / Math.max(1, root.getHeight() - v.getHeight()));
                        }
                        return true;
                    default:
                        return false;
                }
            }
        });
    }

    private void positionFab() {
        if (fab == null || root.getWidth() == 0) return;
        float fx = Prefs.getFloat(this, Prefs.FAB_X, 1f);
        float fy = Prefs.getFloat(this, Prefs.FAB_Y, 0.38f);
        fab.setX(fx < 0.5f ? dp(4) : root.getWidth() - fab.getWidth() - dp(4));
        fab.setY(Math.max(0, Math.min(1f, fy)) * Math.max(1, root.getHeight() - fab.getHeight()));
    }

    // ================= Util =================
    private String readAsset(String name) {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(getAssets().open(name), "UTF-8"))) {
            String line;
            while ((line = br.readLine()) != null) sb.append(line).append('\n');
        } catch (Exception ignored) { }
        return sb.toString();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
