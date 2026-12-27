package com.verroutactile.notification

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.verroutactile.R
import com.verroutactile.lock.LockService
import com.verroutactile.lock.LockState
import com.verroutactile.ui.MainActivity

object Notifications {
    const val ID = 42
    private const val CHANNEL = "verrou"
    private const val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

    fun createChannel(context: Context) {
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "État du verrouillage", NotificationManager.IMPORTANCE_LOW)
        )
    }

    fun build(context: Context, state: LockState): Notification {
        val open = PendingIntent.getActivity(context, 1, Intent(context, MainActivity::class.java), FLAGS)
        fun action(code: Int, label: String, action: String) = Notification.Action.Builder(
            null, label,
            PendingIntent.getService(context, code, Intent(context, LockService::class.java).setAction(action), FLAGS)
        ).build()

        val b = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_lock)
            .setOngoing(true)
            .setContentIntent(open)
        when (state) {
            LockState.LOCKED -> b.setContentTitle("Écran verrouillé")
                .setContentText("Déverrouillez avec le code parent.")
                .addAction(action(2, "Déverrouiller", LockService.ACTION_KEYPAD))
            LockState.PENDING -> b.setContentTitle("Verrouillage imminent…")
                .setContentText("Lancez la vidéo maintenant.")
                .addAction(action(3, "Annuler", LockService.ACTION_STOP))
            LockState.IDLE -> b.setContentTitle("Verrou Tactile prêt")
                .setContentText("Touchez « Verrouiller » pendant la vidéo.")
                .addAction(action(4, "Verrouiller", LockService.ACTION_LOCK))
                .addAction(action(5, "Arrêter", LockService.ACTION_STOP))
        }
        return b.build()
    }
}
