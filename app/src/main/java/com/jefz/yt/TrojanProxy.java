package com.jefz.yt;

import android.content.Context;
import android.net.Uri;

import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;

import okhttp3.*;
import okio.ByteString;

/**
 * Klien Trojan (WebSocket + TLS) bawaan. Membuka SOCKS5 lokal di 127.0.0.1; seluruh koneksi
 * aplikasi (API, thumbnail, video) diarahkan ke sana lewat ProxySelector. Link disimpan
 * di HP pengguna (SharedPreferences), tidak ada yang tertanam di kode.
 */
public final class TrojanProxy {
    private TrojanProxy() { }

    public static volatile int port = 0;
    private static ServerSocket server;
    private static OkHttpClient wsClient;
    private static String wsUrl, hostHeader, hash;
    private static final ExecutorService POOL = Executors.newCachedThreadPool();

    public static final ProxySelector SELECTOR = new ProxySelector() {
        @Override public List<Proxy> select(URI u) {
            String h = u == null ? null : u.getHost();
            if (port > 0 && h != null && !h.equals("127.0.0.1") && !h.equals("localhost"))
                return Collections.singletonList(new Proxy(Proxy.Type.SOCKS, new InetSocketAddress("127.0.0.1", port)));
            return Collections.singletonList(Proxy.NO_PROXY);
        }
        @Override public void connectFailed(URI u, SocketAddress a, IOException e) { }
    };

    public static String link(Context c) { return c.getSharedPreferences("proxy", Context.MODE_PRIVATE).getString("link", ""); }
    public static void save(Context c, String l) { c.getSharedPreferences("proxy", Context.MODE_PRIVATE).edit().putString("link", l).apply(); }

    /** Menjalankan/menghentikan proxy sesuai link tersimpan. Mengembalikan pesan error, atau null jika sukses. */
    public static synchronized String apply(Context c) {
        stop();
        ProxySelector.setDefault(SELECTOR);
        String l = link(c).trim();
        if (l.isEmpty()) return null;
        try {
            parse(l);
            server = new ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"));
            final ServerSocket ss = server;
            port = ss.getLocalPort();
            POOL.execute(() -> {
                while (!ss.isClosed()) {
                    try { final Socket s = ss.accept(); POOL.execute(() -> handle(s)); }
                    catch (IOException e) { break; }
                }
            });
            return null;
        } catch (Exception e) { port = 0; return e.getMessage(); }
    }

    private static void stop() {
        port = 0;
        try { if (server != null) server.close(); } catch (IOException ignored) { }
        server = null;
    }

    private static void parse(String l) throws Exception {
        Uri u = Uri.parse(l);
        if (!"trojan".equals(u.getScheme())) throw new IllegalArgumentException("Link harus diawali trojan://");
        String pass = Uri.decode(u.getUserInfo());
        final String srv = u.getHost();
        if (pass == null || pass.isEmpty() || srv == null) throw new IllegalArgumentException("Link tidak lengkap");
        int sp = u.getPort() > 0 ? u.getPort() : 443;
        String type = u.getQueryParameter("type");
        if (type != null && !type.equals("ws")) throw new IllegalArgumentException("Baru mendukung type=ws");
        boolean tls = !"none".equals(u.getQueryParameter("security"));
        String path = u.getQueryParameter("path");
        if (path == null || path.isEmpty()) path = "/";
        String host = u.getQueryParameter("host"), sni = u.getQueryParameter("sni");
        final String urlHost = sni != null && !sni.isEmpty() ? sni : (host != null && !host.isEmpty() ? host : srv);
        hostHeader = host != null && !host.isEmpty() ? host : urlHost;
        wsUrl = (tls ? "https://" : "http://") + urlHost + ":" + sp + path;
        byte[] d = MessageDigest.getInstance("SHA-224").digest(pass.getBytes("UTF-8"));
        StringBuilder sb = new StringBuilder();
        for (byte b : d) sb.append(String.format("%02x", b));
        hash = sb.toString();
        wsClient = new OkHttpClient.Builder().proxy(Proxy.NO_PROXY)
                .dns(h -> h.equals(urlHost) ? Arrays.asList(InetAddress.getAllByName(srv)) : Dns.SYSTEM.lookup(h))
                .readTimeout(0, TimeUnit.MILLISECONDS).pingInterval(25, TimeUnit.SECONDS).build();
    }

    private static byte[] readFully(InputStream in, int n) throws IOException {
        byte[] b = new byte[n]; int o = 0;
        while (o < n) { int r = in.read(b, o, n - o); if (r < 0) throw new EOFException(); o += r; }
        return b;
    }

    private static void handle(final Socket s) {
        try {
            s.setTcpNoDelay(true);
            final InputStream in = s.getInputStream();
            final OutputStream out = s.getOutputStream();
            in.read();                                   // versi
            readFully(in, in.read());                    // daftar metode
            out.write(new byte[]{5, 0}); out.flush();    // tanpa autentikasi
            byte[] h = readFully(in, 4);
            if (h[1] != 1) { out.write(new byte[]{5, 7, 0, 1, 0, 0, 0, 0, 0, 0}); s.close(); return; }
            ByteArrayOutputStream hd = new ByteArrayOutputStream();
            hd.write(hash.getBytes("US-ASCII")); hd.write(new byte[]{13, 10, 1});
            int atyp = h[3]; hd.write(atyp);
            if (atyp == 1) hd.write(readFully(in, 4));
            else if (atyp == 4) hd.write(readFully(in, 16));
            else if (atyp == 3) { int len = in.read(); hd.write(len); hd.write(readFully(in, len)); }
            else { s.close(); return; }
            hd.write(readFully(in, 2));                  // port tujuan
            hd.write(new byte[]{13, 10});

            final CountDownLatch opened = new CountDownLatch(1);
            final boolean[] ok = {false};
            Request req = new Request.Builder().url(wsUrl).header("Host", hostHeader)
                    .header("User-Agent", Net.UA).build();
            WebSocket ws = wsClient.newWebSocket(req, new WebSocketListener() {
                @Override public void onOpen(WebSocket w, Response r) { ok[0] = true; opened.countDown(); }
                @Override public void onMessage(WebSocket w, ByteString b) {
                    try { out.write(b.toByteArray()); out.flush(); } catch (IOException e) { w.cancel(); }
                }
                @Override public void onMessage(WebSocket w, String t) {
                    try { out.write(t.getBytes("UTF-8")); out.flush(); } catch (IOException e) { w.cancel(); }
                }
                @Override public void onClosing(WebSocket w, int c, String r) { w.close(1000, null); closeQuiet(s); }
                @Override public void onFailure(WebSocket w, Throwable t, Response r) { opened.countDown(); closeQuiet(s); }
            });
            if (!opened.await(15, TimeUnit.SECONDS) || !ok[0]) {
                ws.cancel();
                try { out.write(new byte[]{5, 5, 0, 1, 0, 0, 0, 0, 0, 0}); } catch (IOException ignored) { }
                s.close(); return;
            }
            out.write(new byte[]{5, 0, 0, 1, 0, 0, 0, 0, 0, 0}); out.flush();
            byte[] buf = new byte[16384];
            int r = in.read(buf);
            if (r > 0) {
                hd.write(buf, 0, r);                     // header + data pertama dalam satu frame
                ws.send(ByteString.of(hd.toByteArray()));
                while ((r = in.read(buf)) > 0) ws.send(ByteString.of(buf, 0, r));
            }
            ws.close(1000, null);
        } catch (Exception e) {
            // koneksi ditutup
        } finally { closeQuiet(s); }
    }

    private static void closeQuiet(Socket s) { try { s.close(); } catch (IOException ignored) { } }
}
