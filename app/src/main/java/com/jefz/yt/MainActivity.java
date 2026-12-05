package com.jefz.yt;

import android.app.Activity;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.animation.DecelerateInterpolator;
import android.widget.*;

import androidx.media3.common.Player;
import androidx.media3.ui.PlayerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

public class MainActivity extends Activity {
    private static final String[] CHIPS = {"Semua", "Musik", "Mix", "Gaming", "Berita", "Live", "Podcast", "Komedi", "Olahraga", "Belajar"};
    private static final int[] TAB_ICONS = {R.drawable.ic_home, R.drawable.ic_shorts, R.drawable.ic_subs, R.drawable.ic_you};
    private static final String[] TAB_NAMES = {"Beranda", "Shorts", "Langganan", "Anda"};

    private FeedList home, subs;
    private SwipeRefreshLayout sr;
    private ScrollView you;
    private LinearLayout needLogin, header, nav, mini, youBox;
    private FrameLayout stack;
    private ImageView amb1, amb2, miniPlay;
    private PlayerView miniPv;
    private TextView miniTitle;
    private final TextView[] chipViews = new TextView[CHIPS.length];
    private final LinearLayout[] tabs = new LinearLayout[4];
    private float d;
    private int statusH, navInset, tab = 0, chip = 0, lastFirst, lastTop;
    private boolean navShown = true, wasLoggedIn, subsLoaded;
    private String ambTop = "", ambBot = "";

    private final Player.Listener miniListener = new Player.Listener() {
        @Override public void onIsPlayingChanged(boolean b) { refreshMini(); }
        @Override public void onPlaybackStateChanged(int s) { refreshMini(); }
    };

    private int dp(int v) { return Math.round(v * d); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Net.init();
        d = getResources().getDisplayMetrics().density;
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);

        stack = new FrameLayout(this);
        amb1 = new ImageView(this); amb2 = new ImageView(this);
        amb2.setAlpha(0.5f);
        stack.addView(amb1, new FrameLayout.LayoutParams(-1, -1));
        stack.addView(amb2, new FrameLayout.LayoutParams(-1, -1));

        // ---- daftar: beranda & langganan ----
        home = new FeedList(this, d);
        home.skipShorts = true;
        home.hook = scrollHook(true);
        sr = new SwipeRefreshLayout(this);
        sr.setColorSchemeColors(0xFFFFFFFF);
        sr.setProgressBackgroundColorSchemeColor(0xCC062A44);
        sr.setOnRefreshListener(() -> home.reload());
        home.onDone = () -> sr.setRefreshing(false);
        sr.addView(home.lv);
        stack.addView(sr, new FrameLayout.LayoutParams(-1, -1));
        subs = new FeedList(this, d);
        subs.hook = scrollHook(false);
        subs.lv.setVisibility(View.GONE);
        stack.addView(subs.lv, new FrameLayout.LayoutParams(-1, -1));

        needLogin = new LinearLayout(this);
        needLogin.setOrientation(LinearLayout.VERTICAL);
        needLogin.setGravity(Gravity.CENTER);
        TextView nl = new TextView(this);
        nl.setText("Login untuk melihat langgananmu"); nl.setTextColor(0xFFFFFFFF); nl.setTextSize(16);
        needLogin.addView(nl);
        needLogin.addView(glassBtn("Login dengan Google", v -> startActivity(new Intent(this, LoginActivity.class))));
        needLogin.setVisibility(View.GONE);
        stack.addView(needLogin, new FrameLayout.LayoutParams(-1, -1));

        you = new ScrollView(this);
        you.setClipToPadding(false);
        youBox = new LinearLayout(this);
        youBox.setOrientation(LinearLayout.VERTICAL);
        you.addView(youBox);
        you.setVisibility(View.GONE);
        stack.addView(you, new FrameLayout.LayoutParams(-1, -1));

        stack.addView(home.pb, home.pbParams(d));

        buildHeader();
        buildMini();
        buildNav();

        setContentView(Net.wrap(this, stack));
        getWindow().getDecorView().setOnApplyWindowInsetsListener((v, ins) -> {
            statusH = ins.getSystemWindowInsetTop(); navInset = ins.getSystemWindowInsetBottom();
            layoutBars();
            return ins;
        });
        getWindow().getDecorView().requestApplyInsets();
        wasLoggedIn = Auth.loggedIn(this);
        loadHome();
    }

    // ---------------- header ----------------
    private void buildHeader() {
        header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xF204121F, 0xCC04121F, 0x0004121F}));
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), 0, dp(12), 0);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_logo);
        row.addView(logo, new LinearLayout.LayoutParams(dp(34), dp(34)));
        TextView name = new TextView(this);
        name.setText("JefzYT"); name.setTextColor(0xFFFFFFFF); name.setTextSize(21);
        name.setTypeface(null, android.graphics.Typeface.BOLD);
        name.setPadding(dp(6), 0, 0, 0);
        row.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));
        ImageView sIcon = new ImageView(this);
        sIcon.setImageResource(R.drawable.ic_search);
        sIcon.setPadding(dp(10), dp(10), dp(10), dp(10));
        sIcon.setBackground(Net.pane(26, d));
        sIcon.setOnClickListener(v -> startActivity(new Intent(this, SearchActivity.class)));
        row.addView(sIcon, new LinearLayout.LayoutParams(dp(46), dp(46)));
        header.addView(row, new LinearLayout.LayoutParams(-1, dp(54)));

        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout cr = new LinearLayout(this);
        cr.setPadding(dp(10), dp(2), dp(10), dp(8));
        for (int i = 0; i < CHIPS.length; i++) {
            final int idx = i;
            TextView t = new TextView(this);
            t.setText(CHIPS[i]); t.setTextSize(13);
            t.setPadding(dp(14), dp(7), dp(14), dp(7));
            t.setOnClickListener(v -> selectChip(idx));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.rightMargin = dp(8);
            cr.addView(t, lp);
            chipViews[i] = t;
        }
        hs.addView(cr);
        header.addView(hs, new LinearLayout.LayoutParams(-1, dp(46)));
        stack.addView(header, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));
        styleChips();
    }

    private void styleChips() {
        for (int i = 0; i < chipViews.length; i++) {
            if (i == chip) {
                GradientDrawable g = new GradientDrawable();
                g.setColor(0xFFFFFFFF); g.setCornerRadius(30 * d);
                chipViews[i].setBackground(g); chipViews[i].setTextColor(0xFF04121F);
            } else {
                chipViews[i].setBackground(Net.pane(30, d)); chipViews[i].setTextColor(0xFFFFFFFF);
            }
        }
    }

    private void selectChip(int i) {
        chip = i; styleChips();
        selectTab(0);
        loadHome();
    }

    private void loadHome() {
        ambTop = ""; ambBot = "";
        String c = CHIPS[chip];
        if (chip == 0) home.load(Auth.loggedIn(this) ? FeedList.browse(this, "FEwhat_to_watch", null) : FeedList.search(this, "trending", null));
        else if (c.equals("Mix")) home.load(FeedList.search(this, "mix", "EgIQAw=="));
        else if (c.equals("Live")) home.load(FeedList.search(this, "live", "EgJAAQ=="));
        else home.load(FeedList.search(this, c.toLowerCase(), null));
    }

    // ---------------- mini player ----------------
    private void buildMini() {
        mini = new LinearLayout(this);
        mini.setGravity(Gravity.CENTER_VERTICAL);
        mini.setBackground(Net.pane(16, d));
        mini.setPadding(dp(6), dp(6), dp(6), dp(6));
        mini.setVisibility(View.GONE);
        miniPv = new PlayerView(this);
        miniPv.setUseController(false);
        mini.addView(miniPv, new LinearLayout.LayoutParams(dp(96), dp(54)));
        miniTitle = new TextView(this);
        miniTitle.setTextColor(0xFFFFFFFF); miniTitle.setTextSize(13); miniTitle.setMaxLines(2);
        miniTitle.setPadding(dp(10), 0, dp(6), 0);
        mini.addView(miniTitle, new LinearLayout.LayoutParams(0, -2, 1f));
        miniPlay = new ImageView(this);
        miniPlay.setImageResource(R.drawable.ic_pause);
        miniPlay.setPadding(dp(10), dp(10), dp(10), dp(10));
        miniPlay.setOnClickListener(v -> {
            if (PlayerHolder.player != null) PlayerHolder.player.setPlayWhenReady(!PlayerHolder.player.getPlayWhenReady());
        });
        mini.addView(miniPlay, new LinearLayout.LayoutParams(dp(44), dp(44)));
        ImageView close = new ImageView(this);
        close.setImageResource(R.drawable.ic_close);
        close.setPadding(dp(10), dp(10), dp(10), dp(10));
        close.setOnClickListener(v -> {
            if (PlayerHolder.player != null) { PlayerHolder.player.stop(); PlayerHolder.player.clearMediaItems(); }
            PlayerHolder.url = "";
            stopService(new Intent(this, PlaybackService.class));
            refreshMini();
        });
        mini.addView(close, new LinearLayout.LayoutParams(dp(44), dp(44)));
        mini.setOnClickListener(v -> {
            Intent i = new Intent(this, PlayerActivity.class);
            if (!PlayerHolder.url.isEmpty()) i.setData(android.net.Uri.parse(PlayerHolder.url));
            else i.putExtra("keep", true);
            startActivity(i);
        });
        stack.addView(mini, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
    }

    private void refreshMini() {
        boolean show = PlayerHolder.active();
        mini.setVisibility(show ? View.VISIBLE : View.GONE);
        if (show) {
            miniTitle.setText(PlayerHolder.title);
            miniPlay.setImageResource(PlayerHolder.player.getPlayWhenReady() ? R.drawable.ic_pause : R.drawable.ic_play);
            miniPv.setPlayer(PlayerHolder.player);
        } else miniPv.setPlayer(null);
        layoutBars();
    }

    // ---------------- tab bawah ----------------
    private void buildNav() {
        nav = new LinearLayout(this);
        nav.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP, new int[]{0xF204121F, 0xDD062238}));
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            LinearLayout t = new LinearLayout(this);
            t.setOrientation(LinearLayout.VERTICAL);
            t.setGravity(Gravity.CENTER);
            ImageView ic = new ImageView(this);
            ic.setImageResource(TAB_ICONS[i]);
            t.addView(ic, new LinearLayout.LayoutParams(dp(24), dp(24)));
            TextView tx = new TextView(this);
            tx.setText(TAB_NAMES[i]); tx.setTextColor(0xFFFFFFFF); tx.setTextSize(10);
            tx.setPadding(0, dp(2), 0, 0);
            t.addView(tx);
            t.setOnClickListener(v -> {
                if (idx == 1) { startActivity(new Intent(this, ShortsActivity.class)); return; }
                if (idx == tab && idx == 0) { home.lv.smoothScrollToPosition(0); setNav(true); return; }
                selectTab(idx);
            });
            nav.addView(t, new LinearLayout.LayoutParams(0, -1, 1f));
            tabs[i] = t;
        }
        stack.addView(nav, new FrameLayout.LayoutParams(-1, dp(58), Gravity.BOTTOM));
        styleTabs();
    }

    private void styleTabs() { for (int i = 0; i < 4; i++) tabs[i].setAlpha(i == tab ? 1f : 0.55f); }

    private void selectTab(int i) {
        tab = i; styleTabs(); setNav(true);
        sr.setVisibility(i == 0 ? View.VISIBLE : View.GONE);
        amb1.setVisibility(i == 0 ? View.VISIBLE : View.GONE); amb2.setVisibility(i == 0 ? View.VISIBLE : View.GONE);
        boolean in = Auth.loggedIn(this);
        subs.lv.setVisibility(i == 2 && in ? View.VISIBLE : View.GONE);
        needLogin.setVisibility(i == 2 && !in ? View.VISIBLE : View.GONE);
        you.setVisibility(i == 3 ? View.VISIBLE : View.GONE);
        header.setVisibility(i == 0 ? View.VISIBLE : View.GONE);
        if (i == 2 && in && !subsLoaded) { subsLoaded = true; subs.load(FeedList.browse(this, "FEsubscriptions", null)); }
        if (i == 3) buildYou();
        layoutBars();
    }

    private void layoutBars() {
        int navH = dp(58) + navInset;
        nav.setPadding(0, 0, 0, navInset);
        FrameLayout.LayoutParams np = (FrameLayout.LayoutParams) nav.getLayoutParams();
        np.height = navH; nav.setLayoutParams(np);
        FrameLayout.LayoutParams mp = (FrameLayout.LayoutParams) mini.getLayoutParams();
        mp.setMargins(dp(8), 0, dp(8), navH + dp(6)); mini.setLayoutParams(mp);
        header.setPadding(0, statusH, 0, 0);
        int miniH = mini.getVisibility() == View.VISIBLE ? dp(70) : 0;
        int top = statusH + dp(54) + dp(46) + dp(6);
        home.lv.setPadding(dp(12), top, dp(12), navH + miniH + dp(12));
        subs.lv.setPadding(dp(12), statusH + dp(12), dp(12), navH + miniH + dp(12));
        you.setPadding(dp(12), statusH + dp(12), dp(12), navH + miniH + dp(12));
        sr.setProgressViewOffset(false, top - dp(30), top + dp(30));
        FrameLayout.LayoutParams pp = (FrameLayout.LayoutParams) home.pb.getLayoutParams();
        pp.topMargin = top; home.pb.setLayoutParams(pp);
    }

    /** Tab bawah (dan mini player) ikut hilang saat scroll ke bawah & muncul lagi saat scroll ke atas. */
    private AbsListView.OnScrollListener scrollHook(final boolean isHome) {
        return new AbsListView.OnScrollListener() {
            public void onScrollStateChanged(AbsListView v, int s) { }
            public void onScroll(AbsListView v, int first, int vis, int total) {
                if (isHome) updateAmbient(first, first + vis - 1);
                View c = v.getChildAt(0);
                if (c == null) return;
                int top = c.getTop(), dy = first == lastFirst ? lastTop - top : (first > lastFirst ? 40 : -40);
                lastFirst = first; lastTop = top;
                if (dy > 4) setNav(false); else if (dy < -4 || (first == 0 && top >= 0)) setNav(true);
            }
        };
    }

    private void setNav(boolean show) {
        if (show == navShown) return;
        navShown = show;
        float ty = show ? 0 : dp(58) + navInset + dp(80);
        nav.animate().translationY(ty).setDuration(150).setInterpolator(new DecelerateInterpolator()).start();
        mini.animate().translationY(show ? 0 : dp(58) + navInset + dp(80)).setDuration(150).setInterpolator(new DecelerateInterpolator()).start();
    }

    private void updateAmbient(int first, int last) {
        if (home.items.isEmpty()) return;
        int a = Math.max(0, Math.min(first, home.items.size() - 1)), z = Math.max(0, Math.min(last, home.items.size() - 1));
        String t = home.items.get(a).thumb, bt = home.items.get(z).thumb;
        if (!t.equals(ambTop)) { ambTop = t; Cards.blur(this, t, amb1); }
        if (!bt.equals(ambBot)) { ambBot = bt; Cards.blur(this, bt, amb2); }
    }

    // ---------------- tab "Anda" ----------------
    private TextView glassBtn(String t, View.OnClickListener l) {
        TextView c = new TextView(this);
        c.setText(t); c.setTextColor(0xFFFFFFFF); c.setTextSize(15); c.setGravity(Gravity.CENTER_VERTICAL);
        c.setPadding(dp(18), dp(16), dp(18), dp(16));
        c.setBackground(Net.pane(20, d));
        c.setOnClickListener(l);
        return c;
    }

    private void row(int icon, String text, View.OnClickListener l) {
        TextView t = glassBtn(text, l);
        t.setCompoundDrawablePadding(dp(14));
        t.setCompoundDrawablesWithIntrinsicBounds(icon, 0, 0, 0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(10);
        youBox.addView(t, lp);
    }

    private void buildYou() {
        youBox.removeAllViews();
        final boolean in = Auth.loggedIn(this);
        TextView head = new TextView(this);
        head.setText(in ? "Akun Google terhubung ✓" : "Belum login");
        head.setTextColor(0xFFFFFFFF); head.setTextSize(20);
        head.setPadding(dp(4), dp(14), dp(4), dp(14));
        youBox.addView(head);
        if (in) row(R.drawable.ic_close, "Logout", v -> { Auth.logout(this); subsLoaded = false; onResume(); buildYou(); });
        else row(R.drawable.ic_you, "Login dengan Google", v -> startActivity(new Intent(this, LoginActivity.class)));
        row(R.drawable.ic_history, in ? "Riwayat (YouTube)" : "Riwayat",
                v -> { if (in) ListActivity.start(this, "Riwayat", "browse", "FEhistory"); else ListActivity.start(this, "Riwayat", "history", ""); });
        row(R.drawable.ic_history, "Riwayat di perangkat ini", v -> ListActivity.start(this, "Riwayat di perangkat", "history", ""));
        row(R.drawable.ic_playlist, "Playlist", v -> needLoginThen(() -> ListActivity.start(this, "Playlist", "browse", "FEplaylist_aggregation")));
        row(R.drawable.ic_like, "Video yang disukai", v -> needLoginThen(() -> ListActivity.start(this, "Disukai", "browse", "VLLL")));
        row(R.drawable.ic_history, "Tonton nanti", v -> needLoginThen(() -> ListActivity.start(this, "Tonton nanti", "browse", "VLWL")));
        row(R.drawable.ic_download, "Unduhan", v -> ListActivity.start(this, "Unduhan", "downloads", ""));
    }

    private void needLoginThen(Runnable r) {
        if (Auth.loggedIn(this)) r.run(); else { Toast.makeText(this, "Login dulu", Toast.LENGTH_SHORT).show(); startActivity(new Intent(this, LoginActivity.class)); }
    }

    // ---------------- siklus hidup ----------------
    @Override protected void onResume() {
        super.onResume();
        boolean in = Auth.loggedIn(this);
        if (in != wasLoggedIn) { wasLoggedIn = in; subsLoaded = false; loadHome(); if (tab == 2 || tab == 3) selectTab(tab); }
        if (PlayerHolder.player != null) PlayerHolder.player.addListener(miniListener);
        refreshMini();
    }

    @Override protected void onPause() {
        super.onPause();
        if (PlayerHolder.player != null) PlayerHolder.player.removeListener(miniListener);
        miniPv.setPlayer(null);
    }

    @Override public void onBackPressed() {
        if (tab != 0) selectTab(0); else super.onBackPressed();
    }
}
