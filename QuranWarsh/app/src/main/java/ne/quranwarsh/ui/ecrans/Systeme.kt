package ne.quranwarsh.ui.ecrans

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/** Masque les barres système pendant la lecture en plein écran. */
@Composable
fun PleinEcran(actif: Boolean) {
    val activite = LocalContext.current as? Activity ?: return
    val vue = LocalView.current
    DisposableEffect(actif) {
        val ctrl = WindowCompat.getInsetsController(activite.window, vue)
        if (actif) {
            ctrl.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            ctrl.hide(WindowInsetsCompat.Type.systemBars())
        } else ctrl.show(WindowInsetsCompat.Type.systemBars())
        onDispose { ctrl.show(WindowInsetsCompat.Type.systemBars()) }
    }
}

/** Garde l'écran allumé pendant la lecture (réglable). */
@Composable
fun EcranAllume(actif: Boolean) {
    val vue = LocalView.current
    DisposableEffect(actif) {
        vue.keepScreenOn = actif
        onDispose { vue.keepScreenOn = false }
    }
}
