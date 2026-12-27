package com.verroutactile.permission

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

/** Seule autorisation spéciale : afficher une couche par-dessus les autres applications. */
object Permissions {
    fun canOverlay(context: Context) = Settings.canDrawOverlays(context)

    fun overlayIntent(context: Context) =
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
}
