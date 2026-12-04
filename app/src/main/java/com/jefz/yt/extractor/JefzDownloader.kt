package com.jefz.yt.extractor

import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException

class JefzDownloader(private val client: OkHttpClient = OkHttpClient()) : Downloader() {
    override fun execute(request: Request): Response {
        val method = request.httpMethod()
        val body = request.dataToSend()?.toRequestBody()
            ?: if (method == "POST" || method == "PUT") ByteArray(0).toRequestBody() else null
        val rb = okhttp3.Request.Builder().url(request.url()).method(method, body)
        rb.header("User-Agent", UA)
        request.headers().forEach { (k, vs) -> vs.forEachIndexed { i, v -> if (i == 0) rb.header(k, v) else rb.addHeader(k, v) } }
        client.newCall(rb.build()).execute().use { r ->
            if (r.code == 429) throw ReCaptchaException("reCAPTCHA", request.url())
            return Response(r.code, r.message, r.headers.toMultimap(), r.body?.string(), r.request.url.toString())
        }
    }
    companion object { const val UA = "Mozilla/5.0 (Windows NT 10.0; rv:128.0) Gecko/20100101 Firefox/128.0" }
}
