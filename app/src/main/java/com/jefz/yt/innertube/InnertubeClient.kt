package com.jefz.yt.innertube

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.security.MessageDigest

/**
 * Klien Innertube berautentikasi cookie (langganan, playlist, riwayat, Shorts).
 * Endpoint internal -> sering berubah. Versi klien perlu disesuaikan berkala.
 */
class InnertubeClient(private val store: CookieStore, private val http: OkHttpClient = OkHttpClient()) {
    private val origin = "https://www.youtube.com"
    private val ctxClient = """{"client":{"clientName":"WEB","clientVersion":"2.20241101.01.00","hl":"id","gl":"ID"}}"""

    private fun sapisidHash(cookie: String): String {
        val sapisid = Regex("SAPISID=([^;]+)").find(cookie)?.groupValues?.get(1) ?: error("no SAPISID")
        val ts = System.currentTimeMillis() / 1000
        val sha = MessageDigest.getInstance("SHA-1").digest("$ts $sapisid $origin".toByteArray())
        return "SAPISIDHASH ${ts}_" + sha.joinToString("") { "%02x".format(it) }
    }

    fun post(endpoint: String, extra: String = ""): JSONObject {
        val cookie = store.cookie ?: error("Belum login")
        val json = """{"context":$ctxClient${if (extra.isEmpty()) "" else ",$extra"}}"""
        val req = Request.Builder().url("$origin/youtubei/v1/$endpoint?prettyPrint=false")
            .post(json.toRequestBody("application/json".toMediaType()))
            .header("Cookie", cookie)
            .header("Authorization", sapisidHash(cookie))
            .header("X-Origin", origin).header("Origin", origin)
            .header("X-Goog-AuthUser", "0")
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/130 Safari/537.36")
            .build()
        http.newCall(req).execute().use { return JSONObject(it.body!!.string()) }
    }

    fun subscriptions() = post("browse", "\"browseId\":\"FEchannels\"")
    fun history() = post("browse", "\"browseId\":\"FEhistory\"")
    fun shortsFeed() = post("reel/reel_watch_sequence", "\"sequenceParams\":\"\"")  // TODO: parse + sequenceParams

    // TODO riwayat: ambil playbackTracking.videostatsPlaybackUrl dari respons /player
    // (klien WEB, berkuki), lalu GET url itu + &cpn=<random16>&ver=2&c=WEB&cmt=<detik>
    // saat video mulai dan berkala. Tanpa ini riwayat tidak tercatat.
}
