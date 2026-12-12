package com.verroutactile

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var txtPermission: TextView
    private lateinit var btnPermission: Button
    private lateinit var txtPin: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        txtPermission = findViewById(R.id.txtPermission)
        btnPermission = findViewById(R.id.btnPermission)
        txtPin = findViewById(R.id.txtPin)
        val editPin = findViewById<EditText>(R.id.editPin)
        val group = findViewById<RadioGroup>(R.id.groupDelay)
        val chk = findViewById<CheckBox>(R.id.chkScreenOn)

        // Notifications (Android 13+) : nécessaires pour la notification du service
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }

        btnPermission.setOnClickListener {
            startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            )
        }

        findViewById<Button>(R.id.btnSavePin).setOnClickListener {
            val pin = editPin.text.toString()
            if (pin.length != 4 || !pin.all { it.isDigit() }) {
                toast("Le code doit contenir exactement 4 chiffres.")
            } else {
                Prefs.setPin(this, pin)
                editPin.setText("")
                toast("Code enregistré.")
                refresh()
            }
        }

        when (Prefs.delay(this)) {
            3 -> group.check(R.id.delay3)
            10 -> group.check(R.id.delay10)
            else -> group.check(R.id.delay5)
        }
        group.setOnCheckedChangeListener { _, id ->
            Prefs.setDelay(this, when (id) { R.id.delay3 -> 3; R.id.delay10 -> 10; else -> 5 })
        }

        chk.isChecked = Prefs.keepScreenOn(this)
        chk.setOnCheckedChangeListener { _, v -> Prefs.setKeepScreenOn(this, v) }

        findViewById<Button>(R.id.btnLock).setOnClickListener {
            if (!readyOrExplain()) return@setOnClickListener
            LockService.lock(this)
            toast("Verrouillage dans ${Prefs.delay(this)} s : lancez la vidéo.")
            moveTaskToBack(true)
        }

        findViewById<Button>(R.id.btnStop).setOnClickListener {
            startService(Intent(this, LockService::class.java).setAction(LockService.ACTION_STOP))
            toast("Service arrêté.")
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        if (Settings.canDrawOverlays(this)) {
            txtPermission.text = "✅ Autorisation accordée."
            btnPermission.isEnabled = false
        } else {
            txtPermission.text = "❌ Activez « Afficher par-dessus les autres applis » pour Verrou Tactile."
            btnPermission.isEnabled = true
        }
        txtPin.text = if (Prefs.hasPin(this)) "✅ Un code est enregistré. Vous pouvez le changer."
        else "❌ Aucun code : choisissez-en un avant de verrouiller."
    }

    private fun readyOrExplain(): Boolean {
        if (!Settings.canDrawOverlays(this)) {
            toast("Donnez d'abord l'autorisation (étape 1)."); return false
        }
        if (!Prefs.hasPin(this)) {
            toast("Enregistrez d'abord un code parent (étape 2)."); return false
        }
        return true
    }

    private fun toast(m: String) = Toast.makeText(this, m, Toast.LENGTH_LONG).show()
}
