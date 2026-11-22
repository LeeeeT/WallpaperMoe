package dev.leeeet.wallpapermoe.ui

import android.app.UiModeManager
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import dev.leeeet.wallpapermoe.MoeApp

@Composable
fun MoeTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val context = LocalContext.current
    val update by (context.applicationContext as MoeApp).graph.colorUpdate.collectAsState()
    val theme by remember(context) { systemThemes(context) }.collectAsState(null)
    val contrast = context.getSystemService(UiModeManager::class.java).contrast.toDouble()
    val pending = remember(update, theme, dark, contrast) {
        theme?.let { update?.pendingScheme(it, dark, contrast) }
    }
    val colors = pending ?: if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    MaterialExpressiveTheme(colorScheme = colors, content = content)
}

@Composable
fun StandardMotion(content: @Composable () -> Unit) {
    MaterialTheme(motionScheme = MotionScheme.standard(), content = content)
}
