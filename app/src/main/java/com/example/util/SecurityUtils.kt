package com.example.util

import android.util.Base64
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.UnknownHostException
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.NoSuchAlgorithmException
import java.security.SecureRandom
import java.util.zip.ZipInputStream
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Centralized security helpers for credential hashing, constant-time comparison,
 * SSRF/HTTPS URL validation, bounded stream/ZIP extraction, path confinement,
 * and sensitive token redaction.
 */
object SecurityUtils {

    private const val PBKDF2_PREFIX_SHA256 = "pbkdf2$"
    private const val PBKDF2_PREFIX_SHA1 = "pbkdf2s1$"
    private const val PBKDF2_ITERATIONS = 120_000
    private const val SALT_BYTES = 16
    private const val KEY_BITS = 256
    private const val BUFFER_SIZE = 8192

    private val secureRandom = SecureRandom()

    fun isHashedSecret(stored: String?): Boolean {
        if (stored.isNullOrBlank()) return false
        return stored.startsWith(PBKDF2_PREFIX_SHA256) || stored.startsWith(PBKDF2_PREFIX_SHA1)
    }

    /**
     * Generates a salted PBKDF2 hash for storing passwords and PINs safely.
     */
    fun hashSecret(secret: String): String {
        val salt = ByteArray(SALT_BYTES)
        secureRandom.nextBytes(salt)
        val (algorithm, prefix) = try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            "PBKDF2WithHmacSHA256" to "pbkdf2"
        } catch (_: NoSuchAlgorithmException) {
            "PBKDF2WithHmacSHA1" to "pbkdf2s1"
        }
        val derived = derivePbkdf2(secret.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_BITS, algorithm)
        val saltB64 = encodeBase64(salt)
        val hashB64 = encodeBase64(derived)
        return "$prefix$$PBKDF2_ITERATIONS$$saltB64$$hashB64"
    }

    /**
     * Verifies a user-supplied secret against either a salted PBKDF2 hash or
     * a legacy plaintext value using constant-time byte array comparison.
     */
    fun verifySecret(candidate: String, stored: String?): Boolean {
        if (stored.isNullOrBlank() || candidate.isBlank()) return false
        if (!isHashedSecret(stored)) {
            return constantTimeEquals(candidate, stored)
        }
        val parts = stored.split('$')
        if (parts.size != 4) return false
        val algorithm = when (parts[0]) {
            "pbkdf2" -> "PBKDF2WithHmacSHA256"
            "pbkdf2s1" -> "PBKDF2WithHmacSHA1"
            else -> return false
        }
        val iterations = parts[1].toIntOrNull()?.coerceIn(10_000, 1_000_000) ?: return false
        val salt = decodeBase64(parts[2]) ?: return false
        val expectedHash = decodeBase64(parts[3]) ?: return false
        return try {
            val actualHash = derivePbkdf2(
                candidate.toCharArray(),
                salt,
                iterations,
                expectedHash.size * 8,
                algorithm
            )
            MessageDigest.isEqual(actualHash, expectedHash)
        } catch (_: Exception) {
            false
        }
    }

    fun constantTimeEquals(a: String?, b: String?): Boolean {
        if (a == null || b == null) return false
        val aBytes = a.toByteArray(StandardCharsets.UTF_8)
        val bBytes = b.toByteArray(StandardCharsets.UTF_8)
        return MessageDigest.isEqual(aBytes, bBytes)
    }

    private fun derivePbkdf2(
        chars: CharArray,
        salt: ByteArray,
        iterations: Int,
        keyBits: Int,
        algorithm: String
    ): ByteArray {
        val spec = PBEKeySpec(chars, salt, iterations, keyBits)
        return try {
            SecretKeyFactory.getInstance(algorithm).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun encodeBase64(bytes: ByteArray): String {
        val androidEncoded = try {
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (_: Throwable) {
            null
        }
        return if (!androidEncoded.isNullOrEmpty()) {
            androidEncoded
        } else {
            java.util.Base64.getEncoder().encodeToString(bytes)
        }
    }

    private fun decodeBase64(encoded: String): ByteArray? {
        return try {
            val androidDecoded = try {
                Base64.decode(encoded, Base64.NO_WRAP)
            } catch (_: Throwable) {
                null
            }
            if (androidDecoded != null && androidDecoded.isNotEmpty()) {
                androidDecoded
            } else {
                java.util.Base64.getDecoder().decode(encoded)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun isLoopbackHost(host: String): Boolean {
        val clean = host.trim().removePrefix("[").removeSuffix("]").lowercase()
        return clean == "localhost" ||
            clean == "127.0.0.1" ||
            clean == "::1" ||
            clean == "10.0.2.2" ||
            clean.endsWith(".localhost")
    }

    fun isBlockedPrivateOrMetadataAddress(addr: InetAddress): Boolean {
        if (addr.isAnyLocalAddress ||
            addr.isLoopbackAddress ||
            addr.isLinkLocalAddress ||
            addr.isSiteLocalAddress ||
            addr.isMulticastAddress
        ) {
            return true
        }
        if (addr is Inet4Address) {
            val bytes = addr.address
            val b0 = bytes[0].toInt() and 0xFF
            val b1 = bytes[1].toInt() and 0xFF
            // 0.0.0.0/8, 100.64.0.0/10 (CGNAT), 169.254.0.0/16 (link-local/cloud metadata), 192.0.0.0/24
            if (b0 == 0) return true
            if (b0 == 100 && b1 in 64..127) return true
            if (b0 == 169 && b1 == 254) return true
            if (b0 == 192 && b1 == 0 && (bytes[2].toInt() and 0xFF) == 0) return true
        }
        if (addr is Inet6Address) {
            val bytes = addr.address
            val firstByte = bytes[0].toInt() and 0xFF
            // Unique local IPv6 (fc00::/7)
            if ((firstByte and 0xFE) == 0xFC) return true
        }
        return false
    }

    private fun hasInternalHostname(host: String): Boolean {
        val lower = host.trim().lowercase()
        return lower.isBlank() ||
            isLoopbackHost(lower) ||
            lower == "metadata" ||
            lower == "metadata.google.internal" ||
            lower.endsWith(".local") ||
            lower.endsWith(".internal") ||
            lower.endsWith(".localdomain")
    }

    private fun isIpLiteral(host: String): Boolean {
        val clean = host.trim().removePrefix("[").removeSuffix("]")
        val ipv4 = Regex("""^\d{1,3}(\.\d{1,3}){3}$""")
        return ipv4.matches(clean) || clean.contains(':')
    }

    /**
     * Validates a user-configured custom OpenAI-compatible AI endpoint URL.
     * Requires HTTPS and rejects embedded credentials, loopback/private/link-local/cloud metadata targets.
     */
    fun validateCustomAiEndpointUrl(rawUrl: String): Result<String> {
        val clean = rawUrl.trim().removeSuffix("/")
        if (clean.isBlank()) {
            return Result.failure(IllegalArgumentException("Endpoint URL cannot be empty."))
        }
        if (clean.startsWith("http://", ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("Custom endpoint must use HTTPS to protect your API key in transit."))
        }
        val normalized = if (clean.startsWith("https://", ignoreCase = true)) clean else "https://$clean"
        val parsed = normalized.toHttpUrlOrNull()
            ?: return Result.failure(IllegalArgumentException("Invalid custom endpoint URL."))
        if (!parsed.isHttps) {
            return Result.failure(IllegalArgumentException("Custom endpoint must use HTTPS."))
        }
        if (parsed.username.isNotEmpty() || parsed.password.isNotEmpty()) {
            return Result.failure(IllegalArgumentException("Endpoint URL must not contain embedded credentials."))
        }
        val host = parsed.host
        if (hasInternalHostname(host)) {
            return Result.failure(IllegalArgumentException("Internal or loopback hosts are not allowed for custom AI endpoints."))
        }
        if (isIpLiteral(host)) {
            return try {
                val addr = InetAddress.getByName(host)
                if (isBlockedPrivateOrMetadataAddress(addr)) {
                    Result.failure(IllegalArgumentException("Private or metadata IP addresses are not allowed for custom AI endpoints."))
                } else {
                    Result.success(normalized)
                }
            } catch (_: Exception) {
                Result.failure(IllegalArgumentException("Invalid IP host in custom endpoint URL."))
            }
        }
        try {
            val resolved = InetAddress.getAllByName(host)
            if (resolved.any { isBlockedPrivateOrMetadataAddress(it) }) {
                return Result.failure(IllegalArgumentException("Custom endpoint resolves to a restricted internal network address."))
            }
        } catch (_: UnknownHostException) {
            // Allow valid public domain syntax if offline DNS lookup is unavailable during configuration/unit tests
        } catch (_: Exception) {
            // Ignore transient resolver error on public domain; network stack validates at connection time
        }
        return Result.success(normalized)
    }

    /**
     * Validates and normalizes a Supabase project URL.
     * Enforces HTTPS for all remote hosts while allowing loopback HTTP solely for local testing.
     */
    fun validateSupabaseEndpointUrl(rawUrl: String): Result<String> {
        var trimmed = rawUrl.trim()
        if (trimmed.isBlank()) {
            return Result.failure(IllegalArgumentException("Supabase Project URL cannot be empty."))
        }
        if (!trimmed.startsWith("http://", ignoreCase = true) &&
            !trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed = "https://$trimmed"
        }
        val normalized = trimmed
            .removeSuffix("/")
            .removeSuffix("/rest/v1")
            .removeSuffix("/auth/v1")
            .removeSuffix("/")

        val parsed = normalized.toHttpUrlOrNull()
            ?: return Result.failure(IllegalArgumentException("Invalid Supabase URL. Expected format: https://your-project.supabase.co"))
        if (parsed.username.isNotEmpty() || parsed.password.isNotEmpty()) {
            return Result.failure(IllegalArgumentException("Supabase URL must not contain embedded credentials."))
        }
        val host = parsed.host
        val isLoopback = isLoopbackHost(host)
        if (!parsed.isHttps && !isLoopback) {
            return Result.failure(IllegalArgumentException("Supabase URL must use HTTPS for secure encrypted connections."))
        }
        if (!isLoopback) {
            if (hasInternalHostname(host)) {
                return Result.failure(IllegalArgumentException("Internal or metadata hosts are not allowed for Supabase URL."))
            }
            if (isIpLiteral(host)) {
                val blocked = try {
                    isBlockedPrivateOrMetadataAddress(InetAddress.getByName(host))
                } catch (_: Exception) {
                    true
                }
                if (blocked) {
                    return Result.failure(IllegalArgumentException("Private or metadata IP addresses are not allowed for Supabase URL."))
                }
            }
        }
        return Result.success(normalized)
    }

    /**
     * Reads at most [maxBytes] from [inputStream] to prevent OOM DoS from oversized files.
     */
    fun readStreamBounded(inputStream: InputStream, maxBytes: Long): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(BUFFER_SIZE)
        var total = 0L
        while (true) {
            val read = inputStream.read(buffer)
            if (read == -1) break
            total += read
            if (total > maxBytes) {
                throw IllegalArgumentException("File exceeds maximum allowed size of ${maxBytes / (1024 * 1024)} MB.")
            }
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    /**
     * Reads a single ZIP entry with strict decompressed byte ceiling to prevent ZIP bombs.
     */
    fun readZipEntryBounded(zipStream: ZipInputStream, maxEntryBytes: Long): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(BUFFER_SIZE)
        var total = 0L
        while (true) {
            val read = zipStream.read(buffer)
            if (read == -1) break
            total += read
            if (total > maxEntryBytes) {
                throw IllegalArgumentException("Archive entry exceeds safe decompressed size limit.")
            }
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    /**
     * Sanitizes a dynamic string before using it as part of a filename.
     */
    fun sanitizeFileNameComponent(raw: String, fallback: String = "item", maxLength: Int = 64): String {
        val cleaned = raw
            .replace(Regex("[^a-zA-Z0-9_-]"), "_")
            .replace(Regex("_+"), "_")
            .trim('_')
            .take(maxLength)
        return cleaned.ifBlank { fallback }
    }

    /**
     * Resolves [fileName] inside [baseDir] and verifies canonical path confinement.
     */
    fun resolveConfinedFile(baseDir: File, fileName: String): File {
        val cleanName = fileName.trim().substringAfterLast('/').substringAfterLast('\\')
        require(cleanName.isNotBlank() && cleanName != "." && cleanName != "..") {
            "Invalid target filename."
        }
        val baseCanonical = baseDir.canonicalFile
        val target = File(baseCanonical, cleanName).canonicalFile
        val basePath = baseCanonical.path.let { if (it.endsWith(File.separator)) it else it + File.separator }
        require(target.path.startsWith(basePath)) {
            "Resolved path escapes target directory."
        }
        return target
    }

    /**
     * Removes API keys, bearer tokens, and query secret parameters from error messages before display/logging.
     */
    fun redactSecrets(message: String?, explicitSecrets: List<String> = emptyList()): String {
        var result = message?.trim().orEmpty()
        if (result.isEmpty()) return ""
        explicitSecrets.forEach { secret ->
            val trimmed = secret.trim()
            if (trimmed.length >= 4) {
                result = result.replace(trimmed, "[REDACTED]")
            }
        }
        result = result.replace(Regex("(?i)([?&]key=)[^&\\s\"']+"), "$1[REDACTED]")
        result = result.replace(Regex("(?i)(Bearer\\s+)[A-Za-z0-9._\\-+/=]+"), "$1[REDACTED]")
        result = result.replace(Regex("\\bAIza[0-9A-Za-z_\\-]{20,}\\b"), "[REDACTED_API_KEY]")
        result = result.replace(Regex("\\bsk-[A-Za-z0-9_\\-]{16,}\\b"), "[REDACTED_API_KEY]")
        result = result.replace(Regex("\\bcc_[A-Za-z0-9_\\-]{12,}\\b"), "[REDACTED_API_KEY]")
        return result
    }
}
