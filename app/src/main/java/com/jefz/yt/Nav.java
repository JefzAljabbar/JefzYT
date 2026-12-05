package com.jefz.yt;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;

import java.util.ArrayList;
import java.util.List;

final class Nav {
    private Nav() { }

    static void open(Activity a, Video v, List<Video> queue, int index) {
        if (v.type.equals("p")) { ListActivity.start(a, v.title, "playlist", v.id); return; }
        Intent i = new Intent(a, PlayerActivity.class);
        if (v.type.equals("d")) {
            i.putExtra("file", v.id).putExtra("title", v.title);
            PlayerHolder.queue = null;
        } else {
            i.setData(Uri.parse(v.url()));
            if (queue != null && index >= 0) {
                List<Video> q = new ArrayList<>();
                for (Video x : queue) if (x.type.equals("v") || x.type.equals("s")) q.add(x);
                PlayerHolder.queue = q;
                PlayerHolder.qIndex = q.indexOf(v);
            } else PlayerHolder.queue = null;
        }
        a.startActivity(i);
    }
}
