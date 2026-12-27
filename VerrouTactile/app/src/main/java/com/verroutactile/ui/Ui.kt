package com.verroutactile.ui

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.view.View
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.RadioGroup
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.verroutactile.R
import com.verroutactile.data.PinHasher
import com.verroutactile.data.PinStore
import com.verroutactile.data.Settings

/** Base commune : bords de l'écran, réglages du verrouillage, gestion du code. */
abstract class BaseActivity : AppCompatActivity() {
    private lateinit var deviceCredential: ActivityResultLauncher<android.content.Intent>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        deviceCredential = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            if (it.resultCode == Activity.RESULT_OK) askNewPin()
        }
    }

    protected fun setPage(layout: Int) {
        setContentView(layout)
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = false
        val header = findViewById<View>(R.id.header)
        val top = header.paddingTop
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.root)) { v, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout() or
                    WindowInsetsCompat.Type.ime()
            )
            header.updatePadding(top = top + bars.top)
            v.updatePadding(left = bars.left, right = bars.right, bottom = bars.bottom)
            insets
        }
        findViewById<View>(R.id.btnBack)?.setOnClickListener { finish() }
    }

    protected fun bindLockOptions() {
        val settings = Settings(this)
        val group = findViewById<RadioGroup>(R.id.groupDelay)
        group.setOnCheckedChangeListener(null)
        group.check(when (settings.delaySeconds) { 3 -> R.id.delay3; 10 -> R.id.delay10; else -> R.id.delay5 })
        group.setOnCheckedChangeListener { _, id ->
            settings.delaySeconds = when (id) { R.id.delay3 -> 3; R.id.delay10 -> 10; else -> 5 }
        }
        val chk = findViewById<CheckBox>(R.id.chkScreenOn)
        chk.setOnCheckedChangeListener(null)
        chk.isChecked = settings.keepScreenOn
        chk.setOnCheckedChangeListener { _, v -> settings.keepScreenOn = v }
    }

    protected open fun onPinChanged() {}

    private fun pinField() = EditText(this).apply {
        inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        filters = arrayOf(InputFilter.LengthFilter(4))
        hint = "4 chiffres"
    }

    private fun dialogWith(title: String, field: EditText, onOk: (String) -> Unit) =
        MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setView(FrameLayout(this).apply {
                val p = (24 * resources.displayMetrics.density).toInt()
                setPadding(p, 0, p, 0)
                addView(field)
            })
            .setNegativeButton("Annuler", null)
            .setPositiveButton("Valider") { _, _ -> onOk(field.text.toString()) }

    /** Exige l'ancien code avant d'exécuter l'action. */
    protected fun verifyOldPin(then: () -> Unit) {
        if (PinStore.lockout.isBlocked) {
            toast("Trop d'essais. Attendez ${PinStore.lockout.remainingSeconds()} s.")
            return
        }
        dialogWith("Ancien code", pinField()) { old ->
            if (PinStore(this).check(old)) {
                PinStore.lockout.success()
                then()
            } else {
                PinStore.lockout.failure()
                toast("Code incorrect")
            }
        }.setNeutralButton("Code oublié ?") { _, _ -> recoverPin() }.show()
    }

    protected fun savePin(pin: String) {
        PinStore(this).setPin(pin)
        toast("✅ Code enregistré")
        onPinChanged()
    }

    protected fun askNewPin() {
        dialogWith("Nouveau code", pinField()) {
            if (PinHasher.isValidFormat(it)) savePin(it) else toast("Le code doit contenir 4 chiffres.")
        }.show()
    }

    /** Récupération : le verrou d'écran du téléphone prouve que c'est le propriétaire. */
    @Suppress("DEPRECATION")
    protected fun recoverPin() {
        val keyguard = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        val intent = if (keyguard.isDeviceSecure) {
            keyguard.createConfirmDeviceCredentialIntent("Code parent oublié", "Confirmez le verrouillage du téléphone")
        } else null
        if (intent != null) {
            deviceCredential.launch(intent)
        } else {
            MaterialAlertDialogBuilder(this)
                .setTitle("Code oublié")
                .setMessage("Ce téléphone n'a pas de verrouillage d'écran. Ouvrez Paramètres Android › Applications › Verrou Tactile › Stockage › Effacer les données, puis choisissez un nouveau code.")
                .setPositiveButton("Compris", null)
                .show()
        }
    }

    protected fun toast(m: String) = Toast.makeText(this, m, Toast.LENGTH_SHORT).show()
}
