package com.verroutactile

import android.content.Context
import java.security.MessageDigest

/** Réglages enregistrés sur le téléphone (le code est stocké sous forme de hachage). */
object Prefs {
    private const val FILE = "verrou_prefs"
    private const val KEY_PIN = "pin_hash"
    private const val KEY_DELAY = "delay"
    private const val KEY_SCREEN_ON = "screen_on"

    private fun sp(c: Context) = c.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    private fun hash(pin: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(("verrou-" + pin).toByteArray())
            .joinToString("") { "%02x".format(it) }

    fun hasPin(c: Context) = sp(c).contains(KEY_PIN)
    fun setPin(c: Context, pin: String) = sp(c).edit().putString(KEY_PIN, hash(pin)).apply()
    fun checkPin(c: Context, pin: String) = sp(c).getString(KEY_PIN, null) == hash(pin)

    fun delay(c: Context) = sp(c).getInt(KEY_DELAY, 5)
    fun setDelay(c: Context, s: Int) = sp(c).edit().putInt(KEY_DELAY, s).apply()

    fun keepScreenOn(c: Context) = sp(c).getBoolean(KEY_SCREEN_ON, true)
    fun setKeepScreenOn(c: Context, v: Boolean) = sp(c).edit().putBoolean(KEY_SCREEN_ON, v).apply()
}
