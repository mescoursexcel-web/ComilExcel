package com.verroutactile.data

/** Après 3 codes faux, la saisie est suspendue 30 secondes. */
class Lockout(private val clock: () -> Long, private val maxErrors: Int = 3, private val durationMs: Long = 30_000) {
    private var errors = 0
    private var until = 0L

    fun remainingSeconds(): Long = ((until - clock() + 999) / 1000).coerceAtLeast(0)
    val isBlocked get() = clock() < until

    fun failure() {
        errors++
        if (errors >= maxErrors) {
            errors = 0
            until = clock() + durationMs
        }
    }

    fun success() {
        errors = 0
        until = 0
    }
}
