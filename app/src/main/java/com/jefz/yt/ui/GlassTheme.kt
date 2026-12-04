package com.jefz.yt.ui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

object Water {
    val Deep = Color(0xFF031B2E); val Mid = Color(0xFF0B4A6F); val Foam = Color(0xFF7FE0F5)
    val Bg = Brush.verticalGradient(listOf(Deep, Mid, Color(0xFF062F4A)))
}

@Composable
fun JefzTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = darkColorScheme(primary = Water.Foam, background = Water.Deep, surface = Water.Mid,
        onSurface = Color.White, onBackground = Color.White),
    content = content
)

/** Kaca air: panel semi-transparan + gradien (jalan di Android 7+). */
@Composable
fun GlassPanel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(listOf(Color.White.copy(0.18f), Color.White.copy(0.06f))))
    ) { content() }
}

/** Blur asli hanya Android 12+; di bawahnya diabaikan (pakai thumbnail blur via Coil). */
fun Modifier.blurIfSupported(radius: Int = 24): Modifier =
    if (Build.VERSION.SDK_INT >= 31) this.blur(radius.dp) else this
