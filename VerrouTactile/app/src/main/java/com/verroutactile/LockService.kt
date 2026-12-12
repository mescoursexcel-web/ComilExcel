package com.verroutactile

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.service.quicksettings.TileService
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/**
 * Service au premier plan qui pose une couche transparente par-dessus toutes les applis.
 * Cette couche « avale » tous les touchers : la vidéo continue mais ne réagit plus aux doigts.
 * Déverrouillage : appui long (2 s) sur le petit cadenas, puis code parent.
 */
class LockService : Service() {

    companion object {
        const val ACTION_LOCK = "com.verroutactile.LOCK"
        const val ACTION_STOP = "com.verroutactile.STOP"
        private const val CHANNEL = "verrou"
        private const val NOTIF_ID = 42
        private const val LONG_PRESS_MS = 2000L
        private const val KEYPAD_TIMEOUT_MS = 15_000L
        private const val MAX_ERRORS = 3
        private const val LOCKOUT_MS = 30_000L

        @Volatile var isLocked = false
            private set

        fun lock(context: Context) {
            val i = Intent(context, LockService::class.java).setAction(ACTION_LOCK)
            context.startForegroundService(i)
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var wm: WindowManager
    private var overlay: FrameLayout? = null
    private var keypad: LinearLayout? = null
    private var dots: TextView? = null
    private var message: TextView? = null
    private var typed = StringBuilder()
    private var errors = 0
    private var lockedOutUntil = 0L
    private var lockPending = false

    private val doLock = Runnable { lockPending = false; showOverlay() }
    private val hideKeypadRunnable = Runnable { hideKeypad() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Verrou tactile", NotificationManager.IMPORTANCE_LOW)
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> { stopAll(); return START_NOT_STICKY }
            ACTION_LOCK -> {
                goForeground(notification())
                if (!Settings.canDrawOverlays(this)) {
                    Toast.makeText(this, "Autorisation manquante : ouvrez Verrou Tactile.", Toast.LENGTH_LONG).show()
                    stopAll(); return START_NOT_STICKY
                }
                if (!isLocked && !lockPending) {
                    lockPending = true
                    handler.postDelayed(doLock, Prefs.delay(this) * 1000L)
                    updateNotification()
                }
            }
            else -> goForeground(notification())
        }
        return START_NOT_STICKY
    }

    // ---------- Couche bloquante ----------

    @SuppressLint("ClickableViewAccessibility")
    private fun showOverlay() {
        if (overlay != null) return
        val root = FrameLayout(this)
        root.setBackgroundColor(Color.TRANSPARENT)
        // Avale tous les touchers qui ne tombent pas sur le cadenas ou le clavier
        root.setOnTouchListener { _, _ -> true }

        // Petit cadenas discret en haut à droite
        val badge = ImageView(this).apply {
            setImageResource(R.drawable.ic_lock)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(110, 0, 0, 0))
            }
            alpha = 0.45f
        }
        val badgeLp = FrameLayout.LayoutParams(dp(48), dp(48), Gravity.TOP or Gravity.END).apply {
            topMargin = dp(36); rightMargin = dp(16)
        }
        root.addView(badge, badgeLp)

        val showKeypadRunnable = Runnable { showKeypad() }
        badge.setOnTouchListener { v, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    v.alpha = 1f
                    handler.postDelayed(showKeypadRunnable, LONG_PRESS_MS)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.alpha = 0.45f
                    handler.removeCallbacks(showKeypadRunnable)
                }
            }
            true
        }

        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        if (Prefs.keepScreenOn(this)) flags = flags or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT
        )
        if (Build.VERSION.SDK_INT >= 28) {
            lp.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        try {
            wm.addView(root, lp)
        } catch (e: Exception) {
            Toast.makeText(this, "Impossible de verrouiller : ${e.message}", Toast.LENGTH_LONG).show()
            return
        }
        overlay = root
        isLocked = true
        errors = 0
        updateNotification()
        refreshTile()
    }

    private fun removeOverlay() {
        handler.removeCallbacks(hideKeypadRunnable)
        overlay?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        overlay = null; keypad = null; dots = null; message = null
        typed.clear()
        isLocked = false
        refreshTile()
    }

    // ---------- Clavier du code parent ----------

    private fun showKeypad() {
        val root = overlay ?: return
        if (keypad != null) return
        val now = SystemClock.elapsedRealtime()

        // Taille réellement disponible (écran visible, en tenant compte de l'orientation)
        val dm = resources.displayMetrics
        val availW = if (root.width > 0) root.width else dm.widthPixels
        val availH = if (root.height > 0) root.height else dm.heightPixels
        val landscape = availW > availH

        val pad = dp(14)
        val m = dp(5)                      // marge autour de chaque touche
        val infoH = if (landscape) 0 else dp(96)   // titre + points + message (portrait)
        val infoW = if (landscape) dp(150) else 0
        val safety = dp(24)
        // Plus grande touche qui tienne en hauteur (4 rangées) et en largeur (3 colonnes)
        val byH = (availH - 2 * pad - infoH - safety) / 4 - 2 * m
        val byW = (availW - 2 * pad - infoW - safety) / 3 - 2 * m
        val k = minOf(dp(66), byH, byW).coerceAtLeast(dp(36))

        val panel = LinearLayout(this).apply {
            orientation = if (landscape) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(pad, pad, pad, pad)
            background = GradientDrawable().apply {
                cornerRadius = dp(24).toFloat()
                setColor(Color.argb(235, 15, 30, 70))
            }
            isClickable = true // les touchers sur le fond du panneau ne passent pas
        }

        val info = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        info.addView(label("Code parent", 18f, true))
        dots = label("○ ○ ○ ○", 26f, true).also {
            (it.layoutParams as? LinearLayout.LayoutParams)?.topMargin = dp(4)
            info.addView(it)
        }
        message = label("", 13f, false).apply { setTextColor(Color.parseColor("#FCA5A5")) }
        info.addView(message)
        panel.addView(info, LinearLayout.LayoutParams(
            if (landscape) infoW else LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { if (landscape) rightMargin = dp(8) })

        if (now < lockedOutUntil) {
            val s = ((lockedOutUntil - now) / 1000) + 1
            message?.text = "Trop d'essais. Réessayez dans $s s."
        } else {
            val grid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            val keys = listOf(
                listOf("1", "2", "3"), listOf("4", "5", "6"),
                listOf("7", "8", "9"), listOf("✕", "0", "⌫")
            )
            for (row in keys) {
                val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                for (t in row) line.addView(key(t, k, m))
                grid.addView(line, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            }
            panel.addView(grid, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }

        val lp = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER
        )
        root.addView(panel, lp)
        keypad = panel
        typed.clear()
        resetKeypadTimer()
    }

    /** Si le téléphone tourne pendant que le clavier est affiché, on le redessine à la bonne taille. */
    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        if (keypad != null) {
            hideKeypad()
            handler.postDelayed({ showKeypad() }, 350)
        }
    }

    private fun hideKeypad() {
        handler.removeCallbacks(hideKeypadRunnable)
        keypad?.let { overlay?.removeView(it) }
        keypad = null; dots = null; message = null
        typed.clear()
    }

    private fun resetKeypadTimer() {
        handler.removeCallbacks(hideKeypadRunnable)
        handler.postDelayed(hideKeypadRunnable, KEYPAD_TIMEOUT_MS)
    }

    private fun onKey(k: String) {
        resetKeypadTimer()
        when (k) {
            "✕" -> { hideKeypad(); return }
            "⌫" -> if (typed.isNotEmpty()) typed.deleteCharAt(typed.length - 1)
            else -> if (typed.length < 4) typed.append(k)
        }
        message?.text = ""
        dots?.text = (0 until 4).joinToString(" ") { if (it < typed.length) "●" else "○" }

        if (typed.length == 4) {
            if (Prefs.checkPin(this, typed.toString())) {
                removeOverlay()
                updateNotification()
                Toast.makeText(this, "Écran déverrouillé", Toast.LENGTH_SHORT).show()
            } else {
                errors++
                typed.clear()
                dots?.text = "○ ○ ○ ○"
                if (errors >= MAX_ERRORS) {
                    errors = 0
                    lockedOutUntil = SystemClock.elapsedRealtime() + LOCKOUT_MS
                    hideKeypad()
                } else {
                    message?.text = "Code incorrect"
                }
            }
        }
    }

    private fun key(k: String, size: Int, m: Int): TextView = TextView(this).apply {
        text = k
        setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, size * 0.38f)
        setTextColor(Color.WHITE)
        gravity = Gravity.CENTER
        typeface = Typeface.DEFAULT_BOLD
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.argb(60, 255, 255, 255))
        }
        layoutParams = LinearLayout.LayoutParams(size, size).apply { setMargins(m, m, m, m) }
        setOnClickListener { onKey(k) }
    }

    private fun label(t: String, size: Float, bold: Boolean) = TextView(this).apply {
        text = t
        textSize = size
        setTextColor(Color.WHITE)
        gravity = Gravity.CENTER
        if (bold) typeface = Typeface.DEFAULT_BOLD
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        )
    }

    // ---------- Notification ----------

    private fun notification(): Notification {
        val open = PendingIntent.getActivity(
            this, 1, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val b = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_lock)
            .setOngoing(true)
            .setContentIntent(open)
        when {
            isLocked -> b.setContentTitle("Écran verrouillé")
                .setContentText("Appui long sur le cadenas pour déverrouiller.")
            lockPending -> b.setContentTitle("Verrouillage imminent…")
                .setContentText("Lancez la vidéo maintenant.")
            else -> {
                val lockPi = PendingIntent.getActivity(
                    this, 2,
                    Intent(this, LaunchLockActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
                b.setContentTitle("Verrou tactile prêt")
                    .setContentText("Touchez « Verrouiller » pendant la vidéo.")
                    .addAction(Notification.Action.Builder(null, "Verrouiller", lockPi).build())
            }
        }
        return b.build()
    }

    private fun goForeground(n: Notification) {
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, n)
        }
    }

    private fun updateNotification() {
        getSystemService(NotificationManager::class.java).notify(NOTIF_ID, notification())
    }

    private fun refreshTile() {
        try {
            TileService.requestListeningState(this, ComponentName(this, LockTileService::class.java))
        } catch (_: Exception) {}
    }

    private fun stopAll() {
        handler.removeCallbacks(doLock)
        lockPending = false
        removeOverlay()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        removeOverlay()
        super.onDestroy()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
