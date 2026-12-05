package com.jefz.yt;

public final class Video {
    public final String id, title, channel, thumb, meta, dur;
    public Video(String id, String title, String channel, String thumb) { this(id, title, channel, thumb, "", ""); }
    public Video(String id, String title, String channel, String thumb, String meta, String dur) {
        this.id = id; this.title = title; this.channel = channel; this.thumb = thumb; this.meta = meta; this.dur = dur;
    }
    public String url() { return "https://www.youtube.com/watch?v=" + id; }
}
