package com.jefz.yt;

import android.app.Activity;
import android.graphics.PorterDuff;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;

import org.json.JSONObject;
import org.schabi.newpipe.extractor.InfoItem;
import org.schabi.newpipe.extractor.ServiceList;
import org.schabi.newpipe.extractor.search.SearchInfo;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;

import java.util.*;

/** Daftar kartu video dengan scroll tanpa batas, loading, dan pull-to-refresh opsional. */
final class FeedList {
    interface Loader { Auth.Page load(String token) throws Throwable; }
    interface First { Auth.Page get() throws Throwable; }
    interface OnPage { void got(Auth.Page p, boolean first); }

    final Activity a;
    final ListView lv;
    final List<Video> items = new ArrayList<>();
    final ProgressBar pb;
    final BaseAdapter ad;
    AbsListView.OnScrollListener hook;
    OnPage onPage;
    Runnable onDone;
    boolean skipShorts;
    private Loader loader;
    private String token;
    private boolean loading;
    private int gen;

    FeedList(Activity act, final float d) {
        a = act;
        lv = new ListView(a);
        lv.setDivider(null); lv.setDividerHeight(Math.round(12 * d));
        lv.setClipToPadding(false);
        ad = new BaseAdapter() {
            public int getCount() { return items.size(); }
            public Object getItem(int i) { return items.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i, View cv, ViewGroup p) { return Cards.card(a, items.get(i), d); }
        };
        lv.setAdapter(ad);
        lv.setOnItemClickListener((p, v, i, id) -> { if (i < items.size()) Nav.open(a, items.get(i), items, i); });
        lv.setOnScrollListener(new AbsListView.OnScrollListener() {
            public void onScrollStateChanged(AbsListView v, int s) { if (hook != null) hook.onScrollStateChanged(v, s); }
            public void onScroll(AbsListView v, int first, int vis, int total) {
                if (hook != null) hook.onScroll(v, first, vis, total);
                if (token != null && !loading && total > 0 && first + vis >= total - 3) fetch(false);
            }
        });
        pb = new ProgressBar(a);
        pb.getIndeterminateDrawable().setColorFilter(0xFFFFFFFF, PorterDuff.Mode.SRC_IN);
        pb.setVisibility(View.GONE);
    }

    FrameLayout.LayoutParams pbParams(float d) { return new FrameLayout.LayoutParams(Math.round(44 * d), Math.round(44 * d), Gravity.CENTER); }

    void load(Loader l) {
        loader = l; token = null; gen++;
        items.clear(); ad.notifyDataSetChanged();
        fetch(true);
    }

    void reload() { if (loader != null) load(loader); }

    private void fetch(final boolean first) {
        loading = true;
        if (first) pb.setVisibility(View.VISIBLE);
        final int g = gen; final String tk = token; final Loader l = loader;
        new Thread(() -> {
            try {
                final Auth.Page p = l.load(first ? null : tk);
                a.runOnUiThread(() -> {
                    if (g != gen) return;
                    Set<String> have = new HashSet<>();
                    for (Video v : items) have.add(v.id);
                    for (Video v : p.items) {
                        if (skipShorts && v.type.equals("s")) continue;
                        if (have.add(v.id)) items.add(v);
                    }
                    token = p.next; loading = false; pb.setVisibility(View.GONE);
                    ad.notifyDataSetChanged();
                    if (onPage != null) onPage.got(p, first);
                    if (onDone != null) onDone.run();
                });
            } catch (Throwable e) {
                a.runOnUiThread(() -> {
                    if (g != gen) return;
                    loading = false; token = null; pb.setVisibility(View.GONE);
                    if (onDone != null) onDone.run();
                    if (first) Toast.makeText(a, "Gagal memuat: " + e, Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

    // ---- pembuat loader ----
    static Loader mk(final Activity a, final String contEp, final First f) {
        return tk -> tk == null ? f.get() : Auth.page(a, contEp, new JSONObject().put("continuation", tk));
    }

    /** Pencarian: InnerTube dulu, cadangan NewPipeExtractor. */
    static Loader search(final Activity a, final String q, final String params) {
        return mk(a, "search", () -> {
            try {
                JSONObject ex = new JSONObject().put("query", q);
                if (params != null) ex.put("params", params);
                Auth.Page p = Auth.page(a, "search", ex);
                if (!p.items.isEmpty()) return p;
            } catch (Throwable ignored) { }
            SearchInfo si = SearchInfo.getInfo(ServiceList.YouTube, ServiceList.YouTube.getSearchQHFactory().fromQuery(q));
            List<Video> r = new ArrayList<>();
            for (InfoItem i : si.getRelatedItems()) if (i instanceof StreamInfoItem) r.add(Cards.from((StreamInfoItem) i));
            return Auth.pageOf(r, null);
        });
    }

    static Loader browse(final Activity a, final String browseId, final String params) {
        return mk(a, "browse", () -> {
            JSONObject ex = new JSONObject().put("browseId", browseId);
            if (params != null) ex.put("params", params);
            return Auth.page(a, "browse", ex);
        });
    }
}
