package com.jefz.yt.ui

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.jefz.yt.innertube.CookieStore

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun LoginScreen(store: CookieStore, onDone: () -> Unit, modifier: Modifier = Modifier) {
    AndroidView(modifier = modifier, factory = { ctx ->
        WebView(ctx).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            // Google menolak WebView ber-UA "wv"; pakai UA Chrome biasa.
            settings.userAgentString = "Mozilla/5.0 (Linux; Android 10; Pixel 4) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/130.0.0.0 Mobile Safari/537.36"
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(v: WebView, url: String) {
                    if (url.startsWith("https://m.youtube.com") || url.startsWith("https://www.youtube.com")) {
                        val c = CookieManager.getInstance().getCookie("https://www.youtube.com")
                        if (c != null && c.contains("SAPISID=")) { store.cookie = c; onDone() }
                    }
                }
            }
            loadUrl("https://accounts.google.com/ServiceLogin?service=youtube&continue=https%3A%2F%2Fm.youtube.com%2F")
        }
    })
}
