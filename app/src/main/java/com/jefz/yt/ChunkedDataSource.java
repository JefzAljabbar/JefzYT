package com.jefz.yt;

import android.net.Uri;

import androidx.media3.common.C;
import androidx.media3.datasource.DataSource;
import androidx.media3.datasource.DataSpec;
import androidx.media3.datasource.TransferListener;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * Mengunduh stream googlevideo per potongan (Range 3 MB) seperti yt-dlp / aplikasi YouTube.
 * Satu permintaan terbuka tanpa batas sering di-throttle YouTube sehingga video terus buffering.
 */
final class ChunkedDataSource implements DataSource {
    private static final long CHUNK = 3L * 1024 * 1024;
    private final DataSource up;
    private DataSpec spec;
    private long pos, limit;
    private boolean plain;

    ChunkedDataSource(DataSource upstream) { up = upstream; }

    @Override public void addTransferListener(TransferListener l) { up.addTransferListener(l); }

    @Override public long open(DataSpec s) throws IOException {
        spec = s;
        String host = s.uri.getHost();
        if (host == null || !host.contains("googlevideo")) { plain = true; return up.open(s); }
        plain = false;
        pos = s.position;
        limit = s.length == C.LENGTH_UNSET ? Long.MAX_VALUE : s.position + s.length;
        long first = openChunk();
        long total = parseTotal();
        if (total < 0) { plain = true; return first; }   // server mengabaikan Range: baca apa adanya
        limit = Math.min(limit, total);
        return limit - s.position;
    }

    private long openChunk() throws IOException {
        long len = limit == Long.MAX_VALUE ? CHUNK : Math.min(CHUNK, limit - pos);
        return up.open(spec.buildUpon().setPosition(pos).setLength(len).build());
    }

    private long parseTotal() {
        Map<String, List<String>> h = up.getResponseHeaders();
        List<String> cr = h == null ? null : h.get("Content-Range");
        if (cr == null || cr.isEmpty()) return -1;
        String s = cr.get(0);
        int i = s.lastIndexOf('/');
        if (i < 0) return -1;
        try { return Long.parseLong(s.substring(i + 1).trim()); } catch (Exception e) { return -1; }
    }

    @Override public int read(byte[] b, int off, int len) throws IOException {
        if (plain) return up.read(b, off, len);
        if (pos >= limit) return C.RESULT_END_OF_INPUT;
        int r = up.read(b, off, len);
        if (r == C.RESULT_END_OF_INPUT) {
            if (pos >= limit) return C.RESULT_END_OF_INPUT;
            up.close();
            openChunk();
            r = up.read(b, off, len);
            if (r == C.RESULT_END_OF_INPUT) return r;
        }
        pos += r;
        return r;
    }

    @Override public Uri getUri() { return up.getUri(); }
    @Override public Map<String, List<String>> getResponseHeaders() { return up.getResponseHeaders(); }
    @Override public void close() throws IOException { up.close(); }
}
