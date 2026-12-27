package com.verroutactile.ui

import android.Manifest
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.verroutactile.R
import com.verroutactile.data.PinHasher
import com.verroutactile.data.PinStore
import com.verroutactile.data.Settings
import com.verroutactile.lock.LockService
import com.verroutactile.lock.LockState
import com.verroutactile.permission.Permissions

class MainActivity : BaseActivity() {
    private var glow: ObjectAnimator? = null
    private var wasGranted: Boolean? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        setPage(R.layout.activity_main)
        overrideAnimation()

        findViewById<TextView>(R.id.txtTitle).text = SpannableString("Verrou Tactile").apply {
            setSpan(ForegroundColorSpan(Color.parseColor("#12E0F5")), 7, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        click(R.id.btnSettings) { startActivity(Intent(this, SettingsActivity::class.java)) }
        click(R.id.btnHelp) { startActivity(Intent(this, HelpActivity::class.java)) }
        click(R.id.btnPermission) { startActivity(Permissions.overlayIntent(this)) }
        click(R.id.btnSavePin) { onSavePin() }
        click(R.id.btnLock) { onLock() }
        click(R.id.btnStop) { onStopService() }

        glow = ObjectAnimator.ofPropertyValuesHolder(
            findViewById<View>(R.id.glow),
            PropertyValuesHolder.ofFloat(View.ALPHA, 0.2f, 1f),
            PropertyValuesHolder.ofFloat(View.SCALE_Y, 0.94f, 1.08f)
        ).apply {
            duration = 1400
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
        }

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    private fun overrideAnimation() {
        findViewById<View>(R.id.root).startAnimation(
            android.view.animation.AnimationUtils.loadAnimation(this, R.anim.fade_up)
        )
    }

    private fun click(id: Int, action: () -> Unit) = findViewById<View>(id).setOnClickListener { action() }

    override fun onResume() {
        super.onResume()
        bindLockOptions()
        LockService.onChange = { runOnUiThread { refresh() } }
        refresh()
        glow?.start()
    }

    override fun onPause() {
        LockService.onChange = null
        glow?.cancel()
        super.onPause()
    }

    override fun onPinChanged() {
        findViewById<EditText>(R.id.editPin).apply { setText(""); clearFocus() }
        refresh()
    }

    private fun refresh() {
        val granted = Permissions.canOverlay(this)
        val hasPin = PinStore(this).hasPin()

        val box = findViewById<View>(R.id.boxPermission)
        box.setBackgroundResource(if (granted) R.drawable.bg_status_ok else R.drawable.bg_status_ko)
        val icon = findViewById<ImageView>(R.id.imgPermission)
        icon.setImageResource(if (granted) R.drawable.ic_check else R.drawable.ic_warning)
        if (granted && wasGranted == false) {
            icon.scaleX = 0f
            icon.scaleY = 0f
            icon.animate().scaleX(1f).scaleY(1f).setDuration(500)
                .setInterpolator(android.view.animation.OvershootInterpolator()).start()
        }
        wasGranted = granted
        findViewById<TextView>(R.id.txtPermission).apply {
            text = if (granted) "Autorisation accordée" else "Autorisation manquante"
            setTextColor(getColor(if (granted) R.color.green_text else R.color.red_text))
        }
        findViewById<TextView>(R.id.txtPermissionSub).text =
            if (granted) "Vous pouvez utiliser l’application."
            else "« Afficher par-dessus les autres applis » permet de poser la couche qui bloque les doigts."
        findViewById<View>(R.id.wrapPermission).visibility = if (granted) View.GONE else View.VISIBLE

        findViewById<TextView>(R.id.txtPin).text =
            if (hasPin) "Un code est enregistré. Vous pouvez le changer."
            else "Choisissez un code avant de verrouiller."

        findViewById<TextView>(R.id.txtState).text = when {
            LockService.state == LockState.LOCKED -> "● Écran verrouillé"
            LockService.state == LockState.PENDING -> "● Verrouillage imminent"
            !granted || !hasPin -> "● Configuration à terminer"
            else -> "● Prêt"
        }
    }

    private fun onSavePin() {
        val pin = findViewById<EditText>(R.id.editPin).text.toString()
        when {
            !PinHasher.isValidFormat(pin) -> toast("Le code doit contenir exactement 4 chiffres.")
            PinStore(this).hasPin() -> verifyOldPin { savePin(pin) }
            else -> savePin(pin)
        }
    }

    private fun onLock() {
        if (!Permissions.canOverlay(this)) return toastUnit("Accordez d'abord l'autorisation (étape 1).")
        if (!PinStore(this).hasPin()) return toastUnit("Enregistrez d'abord un code parent (étape 2).")
        LockService.lock(this)
        toast("Verrouillage dans ${Settings(this).delaySeconds} s : lancez la vidéo.")
        moveTaskToBack(true)
    }

    private fun toastUnit(m: String) {
        toast(m)
    }

    private fun onStopService() {
        if (!LockService.running) return toastUnit("Le service est déjà arrêté.")
        MaterialAlertDialogBuilder(this)
            .setTitle("Arrêter le service ?")
            .setMessage("La notification disparaît et tout verrouillage en attente est annulé.")
            .setNegativeButton("Annuler", null)
            .setPositiveButton("Arrêter") { _, _ ->
                LockService.stop(this)
                toast("Service arrêté.")
            }
            .show()
    }
}
