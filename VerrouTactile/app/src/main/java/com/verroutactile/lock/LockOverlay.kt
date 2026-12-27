package com.verroutactile.lock

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.verroutactile.R
import com.verroutactile.data.PinStore
import com.verroutactile.data.Settings

/**
 * Couche transparente qui absorbe les touchers : la vidéo continue (image et son).
 * Déverrouillage : appui long de 2 s sur le cadenas, puis code parent.
 */
class LockOverlay(private val context: Context, private val onUnlocked: () -> Unit) {
    private val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private val pins = PinStore(context)
    private var root: FrameLayout? = null
    private var keypad: LinearLayout? = null
    private var dots: TextView? = null
    private var message: TextView? = null
    private val typed = StringBuilder()
    private val openKeypad = Runnable { showKeypad() }
    private val closeKeypad = Runnable { hideKeypad() }

    @SuppressLint("ClickableViewAccessibility")
    fun show(): Boolean {
        if (root != null) return true
        val frame = FrameLayout(context)
        frame.setOnTouchListener { _, _ -> true }

        val badge = ImageView(context).apply {
            setImageResource(R.drawable.ic_lock)
            contentDescription = "Déverrouiller"
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(150, 6, 24, 122))
                setStroke(dp(2), Color.argb(200, 18, 224, 245))
            }
            alpha = 0.5f
        }
        badge.setOnTouchListener { v, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    v.alpha = 1f
                    v.animate().scaleX(1.35f).scaleY(1.35f).setDuration(2000).start()
                    handler.postDelayed(openKeypad, 2000)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.alpha = 0.5f
                    v.animate().scaleX(1f).scaleY(1f).setDuration(150).start()
                    handler.removeCallbacks(openKeypad)
                }
            }
            true
        }
        frame.addView(badge, FrameLayout.LayoutParams(dp(48), dp(48), Gravity.TOP or Gravity.END).apply {
            topMargin = dp(36); rightMargin = dp(16)
        })

        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        if (Settings(context).keepScreenOn) flags = flags or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, flags, PixelFormat.TRANSLUCENT
        )
        if (Build.VERSION.SDK_INT >= 28) {
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        try {
            wm.addView(frame, lp)
        } catch (e: Exception) {
            Toast.makeText(context, "Impossible de verrouiller : ${e.message}", Toast.LENGTH_LONG).show()
            return false
        }
        root = frame
        flash(frame)
        return true
    }

    /** Confirmation animée, puis disparition. */
    private fun flash(frame: FrameLayout) {
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(28), dp(20), dp(28), dp(20))
            background = panelBackground()
            alpha = 0f
            scaleX = 0.7f
            scaleY = 0.7f
        }
        card.addView(ImageView(context).apply { setImageResource(R.drawable.logo_shield) })
        card.addView(label("Écran verrouillé", 18f, true))
        frame.addView(card, center())
        card.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(250).withEndAction {
            card.animate().alpha(0f).setStartDelay(1100).setDuration(350)
                .withEndAction { frame.removeView(card) }.start()
        }.start()
    }

    fun remove() {
        handler.removeCallbacksAndMessages(null)
        root?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        root = null; keypad = null; dots = null; message = null
        typed.clear()
    }

    fun dump(out: java.io.PrintWriter) {
        fun visit(v: android.view.View) {
            val name = v.contentDescription
            if (name != null) {
                val p = IntArray(2)
                v.getLocationOnScreen(p)
                out.println("bouton=$name;${p[0]};${p[1]};${v.width};${v.height}")
            }
            if (v is android.view.ViewGroup) for (i in 0 until v.childCount) visit(v.getChildAt(i))
        }
        root?.let(::visit)
    }

    fun onRotate() {
        if (keypad != null) {
            hideKeypad()
            handler.postDelayed(openKeypad, 350)
        }
    }

    fun showKeypad() {
        val frame = root ?: return
        if (keypad != null) return

        val dm = context.resources.displayMetrics
        val availW = if (frame.width > 0) frame.width else dm.widthPixels
        val availH = if (frame.height > 0) frame.height else dm.heightPixels
        val landscape = availW > availH
        val pad = dp(14)
        val m = dp(5)
        val infoH = if (landscape) 0 else dp(150)
        val infoW = if (landscape) dp(180) else 0
        val byH = (availH - 2 * pad - infoH - dp(24)) / 4 - 2 * m
        val byW = (availW - 2 * pad - infoW - dp(24)) / 3 - 2 * m
        val k = minOf(dp(66), byH, byW).coerceAtLeast(dp(36))

        val panel = LinearLayout(context).apply {
            orientation = if (landscape) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(pad, pad, pad, pad)
            background = panelBackground()
            isClickable = true
        }
        val info = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        info.addView(label("Code parent", 18f, true))
        dots = label("○ ○ ○ ○", 26f, true).also { info.addView(it) }
        message = label("", 13f, false).apply { setTextColor(Color.parseColor("#FFB4B8")) }.also { info.addView(it) }
        info.addView(label("Code oublié ? Redémarrez\nle téléphone.", 12f, false).apply { alpha = 0.7f })
        panel.addView(info, LinearLayout.LayoutParams(if (landscape) infoW else wrap, wrap))

        val grid = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        for (row in listOf("123", "456", "789", "✕0⌫")) {
            val line = LinearLayout(context)
            for (c in row) line.addView(key(c.toString(), k, m))
            grid.addView(line, LinearLayout.LayoutParams(wrap, wrap))
        }
        panel.addView(grid, LinearLayout.LayoutParams(wrap, wrap))

        frame.addView(panel, center())
        panel.alpha = 0f
        panel.scaleX = 0.9f
        panel.scaleY = 0.9f
        panel.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(180).start()
        keypad = panel
        typed.clear()
        showBlockedMessage()
        keepOpen()
    }

    private fun hideKeypad() {
        handler.removeCallbacks(closeKeypad)
        keypad?.let { root?.removeView(it) }
        keypad = null; dots = null; message = null
        typed.clear()
    }

    private fun keepOpen() {
        handler.removeCallbacks(closeKeypad)
        handler.postDelayed(closeKeypad, 15_000)
    }

    private fun showBlockedMessage() {
        if (PinStore.lockout.isBlocked) {
            message?.text = "Trop d'essais. Attendez ${PinStore.lockout.remainingSeconds()} s."
        }
    }

    private fun onKey(k: String) {
        keepOpen()
        if (k == "✕") return hideKeypad()
        if (PinStore.lockout.isBlocked) return showBlockedMessage()
        if (k == "⌫") {
            if (typed.isNotEmpty()) typed.deleteCharAt(typed.length - 1)
        } else if (typed.length < 4) typed.append(k)
        message?.text = ""
        drawDots()
        if (typed.length < 4) return

        if (pins.check(typed.toString())) {
            PinStore.lockout.success()
            unlock()
        } else {
            PinStore.lockout.failure()
            typed.clear()
            drawDots()
            message?.text = "Code incorrect"
            showBlockedMessage()
            keypad?.let { p ->
                p.translationX = dp(14).toFloat()
                p.animate().translationX(0f).setDuration(300)
                    .setInterpolator(android.view.animation.CycleInterpolator(2f)).start()
            }
        }
    }

    private fun drawDots() {
        dots?.text = (0 until 4).joinToString(" ") { if (it < typed.length) "●" else "○" }
    }

    private fun unlock() {
        val frame = root ?: return
        root = null; keypad = null; dots = null; message = null
        typed.clear()
        handler.removeCallbacksAndMessages(null)
        frame.animate().alpha(0f).setDuration(250).withEndAction {
            try { wm.removeView(frame) } catch (_: Exception) {}
        }.start()
        Toast.makeText(context, "Écran déverrouillé", Toast.LENGTH_SHORT).show()
        onUnlocked()
    }

    private fun key(k: String, size: Int, m: Int) = TextView(context).apply {
        text = k
        contentDescription = when (k) { "✕" -> "Fermer"; "⌫" -> "Effacer"; else -> "Touche $k" }
        setTextSize(TypedValue.COMPLEX_UNIT_PX, size * 0.38f)
        setTextColor(Color.WHITE)
        gravity = Gravity.CENTER
        typeface = Typeface.DEFAULT_BOLD
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.argb(55, 255, 255, 255))
        }
        layoutParams = LinearLayout.LayoutParams(size, size).apply { setMargins(m, m, m, m) }
        setOnClickListener { onKey(k) }
    }

    private fun panelBackground() = GradientDrawable(
        GradientDrawable.Orientation.TL_BR,
        intArrayOf(Color.argb(242, 6, 24, 122), Color.argb(242, 74, 31, 214))
    ).apply { cornerRadius = dp(26).toFloat() }

    private val wrap = LinearLayout.LayoutParams.WRAP_CONTENT

    private fun center() = FrameLayout.LayoutParams(wrap, wrap, Gravity.CENTER)

    private fun label(t: String, size: Float, bold: Boolean) = TextView(context).apply {
        text = t
        textSize = size
        setTextColor(Color.WHITE)
        gravity = Gravity.CENTER
        if (bold) typeface = Typeface.DEFAULT_BOLD
        layoutParams = LinearLayout.LayoutParams(wrap, wrap)
    }

    private fun dp(v: Int) = (v * context.resources.displayMetrics.density).toInt()
}
