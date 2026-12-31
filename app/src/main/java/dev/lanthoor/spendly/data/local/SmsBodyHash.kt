package dev.lanthoor.spendly.data.local

import dev.lanthoor.spendly.domain.sms.SmsFingerprintFactory
import java.security.MessageDigest

/** What is kept of a message's text to know it again. */
object SmsBodyHash {
    fun of(body: String): String = MessageDigest.getInstance("SHA-256")
        .digest(SmsFingerprintFactory.normalizeBody(body).toByteArray())
        .joinToString("") { "%02x".format(it) }
}
