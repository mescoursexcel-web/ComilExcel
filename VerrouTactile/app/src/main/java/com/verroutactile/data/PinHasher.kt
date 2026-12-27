package com.verroutactile.data

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** Dérivation PBKDF2 avec sel aléatoire : le code n'est jamais enregistré en clair. */
object PinHasher {
    private const val ITERATIONS = 60_000

    fun isValidFormat(pin: String) = pin.length == 4 && pin.all { it in '0'..'9' }

    fun newSalt(): ByteArray = ByteArray(16).also { SecureRandom().nextBytes(it) }

    fun hash(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }

    fun matches(pin: String, salt: ByteArray, expected: ByteArray) =
        MessageDigest.isEqual(hash(pin, salt), expected)

    fun toHex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }
    fun fromHex(s: String) = ByteArray(s.length / 2) { s.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
}
