/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.data

import java.security.MessageDigest
import java.security.SecureRandom
import java.time.LocalDate
import java.time.Period
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

internal const val PARENT_PIN_LENGTH = 6
private const val PIN_ITERATIONS = 120_000
private const val PIN_BITS = 256
private const val SALT_BYTES = 16
private const val ADULT_AGE = 18
private const val PIN_RECORD_PARTS = 3

/** An initial adult self-declaration, not identity verification or proof of statutory parental consent. */
internal fun isAdultBirthdate(birthdate: LocalDate, today: LocalDate = LocalDate.now()): Boolean =
    !birthdate.isAfter(today) && Period.between(birthdate, today).years in ADULT_AGE..MAX_PLAYER_AGE

internal fun isValidParentPin(pin: String): Boolean = pin.length == PARENT_PIN_LENGTH && pin.all { it in '0'..'9' }

internal object ParentPin {
    fun create(pin: String): String {
        require(isValidParentPin(pin))
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val encoder = Base64.getEncoder()
        return "1:" + encoder.encodeToString(salt) + ":" + encoder.encodeToString(derive(pin = pin, salt = salt))
    }

    fun matches(pin: String, record: String): Boolean {
        val parts = record.split(':')
        return if (!isValidParentPin(pin) || parts.size != PIN_RECORD_PARTS || parts[0] != "1") {
            false
        } else {
            try {
                val decoder = Base64.getDecoder()
                val salt = decoder.decode(parts[1])
                val expected = decoder.decode(parts[2])
                salt.size == SALT_BYTES &&
                    expected.size == PIN_BITS / Byte.SIZE_BITS &&
                    MessageDigest.isEqual(expected, derive(pin = pin, salt = salt))
            } catch (_: IllegalArgumentException) {
                false
            }
        }
    }

    private fun derive(pin: String, salt: ByteArray): ByteArray {
        val specification = PBEKeySpec(pin.toCharArray(), salt, PIN_ITERATIONS, PIN_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(specification).encoded
        } finally {
            specification.clearPassword()
        }
    }
}
