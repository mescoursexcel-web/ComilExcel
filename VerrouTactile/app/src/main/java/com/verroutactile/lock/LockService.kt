package com.verroutactile.lock

import android.app.NotificationManager
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.service.quicksettings.TileService
import android.widget.Toast
import com.verroutactile.data.Settings
import com.verroutactile.notification.Notifications
import com.verroutactile.permission.Permissions

enum class LockState { IDLE, PENDING, LOCKED }

/** Service au premier plan : délai, couche bloquante, notification. */
class LockService : Service() {

    companion object {
        const val ACTION_LOCK = "com.verroutactile.LOCK"
        const val ACTION_STOP = "com.verroutactile.STOP"
        const val ACTION_KEYPAD = "com.verroutactile.KEYPAD"

        @Volatile var state = LockState.IDLE
            private set
        var running = false
            private set
        var onChange: (() -> Unit)? = null

        fun lock(context: Context) {
            context.startForegroundService(Intent(context, LockService::class.java).setAction(ACTION_LOCK))
        }

        fun stop(context: Context) {
            if (running) context.startService(Intent(context, LockService::class.java).setAction(ACTION_STOP))
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var overlay: LockOverlay
    private val doLock = Runnable {
        if (overlay.show()) setState(LockState.LOCKED) else setState(LockState.IDLE)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        overlay = LockOverlay(this) { setState(LockState.IDLE) }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        running = true
        goForeground()
        when (intent?.action) {
            ACTION_STOP -> shutdown()
            ACTION_KEYPAD -> overlay.showKeypad()
            ACTION_LOCK -> {
                if (!Permissions.canOverlay(this)) {
                    Toast.makeText(this, "Autorisation manquante : ouvrez Verrou Tactile.", Toast.LENGTH_LONG).show()
                    shutdown()
                } else if (state == LockState.IDLE) {
                    handler.postDelayed(doLock, Settings(this).delaySeconds * 1000L)
                    setState(LockState.PENDING)
                }
            }
        }
        return START_NOT_STICKY
    }

    /** Diagnostic (adb shell dumpsys activity service) : état et position des boutons. */
    override fun dump(fd: java.io.FileDescriptor?, writer: java.io.PrintWriter, args: Array<out String>?) {
        writer.println("etat=$state")
        overlay.dump(writer)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        overlay.onRotate()
    }

    private fun goForeground() {
        val n = Notifications.build(this, state)
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(Notifications.ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(Notifications.ID, n)
        }
    }

    private fun setState(s: LockState) {
        state = s
        if (running) {
            getSystemService(NotificationManager::class.java).notify(Notifications.ID, Notifications.build(this, s))
        }
        try {
            TileService.requestListeningState(this, ComponentName(this, LockTileService::class.java))
        } catch (_: Exception) {
        }
        onChange?.invoke()
    }

    private fun shutdown() {
        handler.removeCallbacks(doLock)
        overlay.remove()
        running = false
        setState(LockState.IDLE)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        overlay.remove()
        running = false
        state = LockState.IDLE
        onChange?.invoke()
        super.onDestroy()
    }
}
