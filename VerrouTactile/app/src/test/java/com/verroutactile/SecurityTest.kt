package com.verroutactile

import com.verroutactile.data.Lockout
import com.verroutactile.data.PinHasher
import org.junit.Assert.*
import org.junit.Test

class SecurityTest {
    @Test fun formatDuCode() {
        assertTrue(PinHasher.isValidFormat("0427"))
        assertFalse(PinHasher.isValidFormat("427"))
        assertFalse(PinHasher.isValidFormat("12a4"))
    }

    @Test fun codeJamaisEnClairEtVerifiable() {
        val salt = PinHasher.newSalt()
        val hash = PinHasher.hash("0427", salt)
        assertTrue(PinHasher.matches("0427", salt, hash))
        assertFalse(PinHasher.matches("0428", salt, hash))
        assertFalse(PinHasher.toHex(hash).contains("0427") && hash.size < 32)
        assertArrayEquals(hash, PinHasher.fromHex(PinHasher.toHex(hash)))
    }

    @Test fun blocageApresTroisErreurs() {
        var now = 0L
        val l = Lockout({ now })
        repeat(2) { l.failure() }
        assertFalse(l.isBlocked)
        l.failure()
        assertTrue(l.isBlocked)
        assertEquals(30, l.remainingSeconds())
        now = 30_000
        assertFalse(l.isBlocked)
    }
}
