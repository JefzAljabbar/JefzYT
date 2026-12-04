package com.jefz.yt

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.jefz.yt.extractor.YtRepository
import com.jefz.yt.innertube.CookieStore
import com.jefz.yt.player.PlayerScreen
import com.jefz.yt.ui.*
import kotlinx.coroutines.launch
import org.schabi.newpipe.extractor.stream.StreamInfoItem

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        YtRepository.init()
        val store = CookieStore(this)
        setContent { JefzTheme { App(store) } }
    }
}

@Composable
fun App(store: CookieStore) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf(listOf<StreamInfoItem>()) }
    var playing by remember { mutableStateOf<String?>(null) }
    var login by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Box(Modifier.fillMaxSize().background(Water.Bg).systemBarsPadding()) {
        when {
            login -> LoginScreen(store, onDone = { login = false })
            playing != null -> Column {
                PlayerScreen(playing!!, Modifier.fillMaxWidth().aspectRatio(16 / 9f))
                TextButton(onClick = { playing = null }) { Text("Kembali") }
            }
            else -> Column(Modifier.padding(12.dp)) {
                Row {
                    OutlinedTextField(query, { query = it }, Modifier.weight(1f), singleLine = true,
                        label = { Text("Cari") })
                    Button(onClick = { scope.launch { results = runCatching { YtRepository.search(query) }.getOrDefault(emptyList()) } },
                        Modifier.padding(start = 8.dp)) { Text("Go") }
                }
                TextButton(onClick = { login = true }) { Text(if (store.loggedIn) "Akun: tersambung" else "Login Google") }
                LazyColumn {
                    items(results) { v ->
                        GlassPanel(Modifier.fillMaxWidth().padding(vertical = 6.dp).clickable { playing = v.url }) {
                            Row(Modifier.padding(8.dp)) {
                                AsyncImage(v.thumbnails.firstOrNull()?.url, null, Modifier.width(140.dp).aspectRatio(16 / 9f))
                                Text(v.name, Modifier.padding(start = 8.dp), maxLines = 3)
                            }
                        }
                    }
                }
            }
        }
    }
}
