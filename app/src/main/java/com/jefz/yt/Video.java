package com.jefz.yt;

public final class Video {
    public final String id, title, channel, thumb;
    public Video(String id, String title, String channel, String thumb) {
        this.id = id; this.title = title; this.channel = channel; this.thumb = thumb;
    }
    public String url() { return "https://www.youtube.com/watch?v=" + id; }
}
