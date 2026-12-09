package com.example.domain.model

import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.UUID

/**
 * Minecraft Java Edition çevrimdışı mod UUID üreteci.
 * Resmi sunucu algoritmasına uygun olarak `"OfflinePlayer:" + username` dizgesinin
 * MD5 özetinden sürüm-3 (name-based) UUID üretir.
 */
object OfflineUuidGenerator {

    private val USERNAME_REGEX = Regex("^[a-zA-Z0-9_]{3,16}$")

    fun isValidUsername(username: String): Boolean {
        return USERNAME_REGEX.matches(username.trim())
    }

    /**
     * `"OfflinePlayer:<name>"` için deterministik MD5 tabanlı UUID üretir.
     */
    fun generate(username: String): String {
        val trimmed = username.trim()
        require(isValidUsername(trimmed)) {
            "Kullanıcı adı 3-16 karakter olmalı ve yalnızca harf, rakam veya '_' içermelidir."
        }

        val inputBytes = "OfflinePlayer:$trimmed".toByteArray(StandardCharsets.UTF_8)
        val md5Bytes = MessageDigest.getInstance("MD5").digest(inputBytes)

        // RFC 4122 Sürüm 3 (MD5) ve IETF varyant bitlerini ayarla
        md5Bytes[6] = ((md5Bytes[6].toInt() and 0x0F) or 0x30).toByte()
        md5Bytes[8] = ((md5Bytes[8].toInt() and 0x3F) or 0x80).toByte()

        var msb = 0L
        var lsb = 0L
        for (i in 0 until 8) {
            msb = (msb shl 8) or (md5Bytes[i].toLong() and 0xFFL)
        }
        for (i in 8 until 16) {
            lsb = (lsb shl 8) or (md5Bytes[i].toLong() and 0xFFL)
        }
        return UUID(msb, lsb).toString()
    }
}
