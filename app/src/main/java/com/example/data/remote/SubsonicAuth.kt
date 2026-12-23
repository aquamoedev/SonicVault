package com.example.data.remote

import com.example.data.local.ServerProfileEntity
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom

object SubsonicAuth {
    const val API_VERSION = "1.16.1"
    const val CLIENT_NAME = "SonicVault"
    private const val SALT_CHARS = "abcdefghijklmnopqrstuvwxyz0123456789"
    private val secureRandom = SecureRandom()

    data class AuthParams(
        val queryMap: Map<String, String>
    )

    fun createAuthParams(
        username: String,
        password: String,
        useLegacyAuth: Boolean
    ): AuthParams {
        val base = linkedMapOf(
            "u" to username,
            "v" to API_VERSION,
            "c" to CLIENT_NAME,
            "f" to "json"
        )
        if (useLegacyAuth) {
            val hex = password.toByteArray(Charsets.UTF_8)
                .joinToString("") { "%02x".format(it) }
            base["p"] = "enc:$hex"
        } else {
            val salt = generateSalt(12)
            val token = md5Hex(password + salt)
            base["s"] = salt
            base["t"] = token
        }
        return AuthParams(base)
    }

    private val coverSessionSalts = java.util.concurrent.ConcurrentHashMap<String, String>()

    fun buildCoverArtUrl(server: ServerProfileEntity, coverArtId: String?, sizePx: Int = 512): String? {
        if (server.isDemo || coverArtId.isNullOrBlank()) return null
        val normalized = normalizeBaseUrl(server.baseUrl) ?: return null
        val params = linkedMapOf(
            "u" to server.username,
            "v" to API_VERSION,
            "c" to CLIENT_NAME,
            "f" to "json"
        )
        if (server.useLegacyAuth) {
            val hex = server.password.toByteArray(Charsets.UTF_8)
                .joinToString("") { "%02x".format(it) }
            params["p"] = "enc:$hex"
        } else {
            val salt = coverSessionSalts.getOrPut(server.id) { generateSalt(12) }
            params["s"] = salt
            params["t"] = md5Hex(server.password + salt)
        }
        val query = buildString {
            params.forEach { (k, v) ->
                if (isNotEmpty()) append('&')
                append(encode(k)).append('=').append(encode(v))
            }
            append("&id=").append(encode(coverArtId))
            append("&size=").append(sizePx)
        }
        return "$normalized/rest/getCoverArt.view?$query"
    }

    fun buildStreamUrl(
        server: ServerProfileEntity,
        trackId: String,
        maxBitRateKbps: Int = 0
    ): String? {
        if (server.isDemo) return null
        val normalized = normalizeBaseUrl(server.baseUrl) ?: return null
        val params = createAuthParams(server.username, server.password, server.useLegacyAuth).queryMap
        val query = buildString {
            params.forEach { (k, v) ->
                if (isNotEmpty()) append('&')
                append(encode(k)).append('=').append(encode(v))
            }
            append("&id=").append(encode(trackId))
            if (maxBitRateKbps > 0) {
                append("&maxBitRate=").append(maxBitRateKbps)
            }
        }
        return "$normalized/rest/stream.view?$query"
    }

    fun buildDownloadUrl(server: ServerProfileEntity, trackId: String): String? {
        if (server.isDemo) return null
        val normalized = normalizeBaseUrl(server.baseUrl) ?: return null
        val params = createAuthParams(server.username, server.password, server.useLegacyAuth).queryMap
        val query = buildString {
            params.forEach { (k, v) ->
                if (isNotEmpty()) append('&')
                append(encode(k)).append('=').append(encode(v))
            }
            append("&id=").append(encode(trackId))
        }
        return "$normalized/rest/download.view?$query"
    }

    /**
     * Validates that the supplied server URL uses http or https and has a valid host.
     * Returns normalized URL without trailing slash, or null if invalid.
     */
    fun normalizeBaseUrl(rawUrl: String): String? {
        val trimmed = rawUrl.trim().removeSuffix("/")
        if (trimmed.isEmpty()) return null
        val parsed = trimmed.toHttpUrlOrNull() ?: return null
        if (parsed.scheme != "http" && parsed.scheme != "https") return null
        if (parsed.host.isBlank()) return null
        return trimmed
    }

    fun isCleartextHttp(rawUrl: String): Boolean {
        return rawUrl.trim().lowercase().startsWith("http://")
    }

    private fun generateSalt(length: Int): String {
        val sb = StringBuilder(length)
        repeat(length) {
            sb.append(SALT_CHARS[secureRandom.nextInt(SALT_CHARS.length)])
        }
        return sb.toString()
    }

    private fun md5Hex(input: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun encode(v: String): String = URLEncoder.encode(v, Charsets.UTF_8.name())
}
