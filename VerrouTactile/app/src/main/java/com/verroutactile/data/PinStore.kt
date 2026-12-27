package com.verroutactile.data

import android.content.Context
import android.os.SystemClock

/** Stockage local du code parent (empreinte + sel), jamais transmis. */
class PinStore(context: Context) {
    private val sp = context.getSharedPreferences("verrou_code", Context.MODE_PRIVATE)

    fun hasPin() = sp.contains("hash") && sp.contains("salt")

    fun setPin(pin: String) {
        require(PinHasher.isValidFormat(pin))
        val salt = PinHasher.newSalt()
        sp.edit()
            .putString("salt", PinHasher.toHex(salt))
            .putString("hash", PinHasher.toHex(PinHasher.hash(pin, salt)))
            .apply()
    }

    fun check(pin: String): Boolean {
        val salt = sp.getString("salt", null) ?: return false
        val hash = sp.getString("hash", null) ?: return false
        return PinHasher.matches(pin, PinHasher.fromHex(salt), PinHasher.fromHex(hash))
    }

    companion object {
        val lockout = Lockout({ SystemClock.elapsedRealtime() })
    }
}
