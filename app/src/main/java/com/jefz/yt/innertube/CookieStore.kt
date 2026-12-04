package com.jefz.yt.innertube

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

class CookieStore(ctx: Context) {
    private val prefs = EncryptedSharedPreferences.create(
        ctx, "jefz_auth",
        MasterKey.Builder(ctx).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )
    var cookie: String?
        get() = prefs.getString("cookie", null)
        set(v) = prefs.edit().putString("cookie", v).apply()
    val loggedIn get() = cookie?.contains("SAPISID=") == true
    fun clear() = prefs.edit().clear().apply()
}
