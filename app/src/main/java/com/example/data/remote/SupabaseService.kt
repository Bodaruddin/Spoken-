package com.example.data.remote

import android.util.Log
import com.example.BuildConfig
import com.example.data.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.Inet4Address
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

sealed class SupabaseConnectionState {
    object Disconnected : SupabaseConnectionState()
    object Connecting : SupabaseConnectionState()
    data class Connected(val url: String, val message: String) : SupabaseConnectionState()
    data class Error(val message: String) : SupabaseConnectionState()
}

sealed class RemoteAccountLookup<out T> {
    data class Found<T>(val account: T, val createdAtMillis: Long = 0L) : RemoteAccountLookup<T>()
    object NotFound : RemoteAccountLookup<Nothing>()
    data class Error(val message: String) : RemoteAccountLookup<Nothing>()
}

data class SupabaseBatchSyncResult(
    val totalCount: Int,
    val savedCount: Int,
    val failedIds: Set<String> = emptySet(),
    val errorSummary: String? = null,
    val warning: String? = null
) {
    val allSucceeded: Boolean get() = totalCount == 0 || (savedCount == totalCount && failedIds.isEmpty())
}

data class AiRuntimeConfig(
    val providerType: String,
    val activeModel: String,
    val customModelName: String
)

class SupabaseService {

    @Volatile
    internal var preferDoh: Boolean = false

    @Volatile
    var lastSyncError: String? = null

    @Volatile
    var lastStudentLookupSawEmptyTable: Boolean = false

    @Volatile var lastExamsFetchComplete: Boolean = false
    @Volatile var lastChallengesFetchComplete: Boolean = false
    @Volatile var lastChallengesFallbackSucceeded: Boolean = false
    @Volatile var lastChallengesPrimarySucceeded: Boolean = false
    @Volatile var lastChallengesFallbackMaxCreatedAt: String? = null
    @Volatile var lastVocabFetchComplete: Boolean = false
    @Volatile var lastAssignmentsFetchComplete: Boolean = false
    @Volatile var lastDrillsFetchComplete: Boolean = false
    @Volatile var lastPromptsFetchComplete: Boolean = false
    @Volatile var lastExamSubmissionsFetchComplete: Boolean = false

    private fun recordError(context: String, code: Int, body: String) {
        val snippet = body.take(220).replace("\n", " ").trim()
        val msg = "$context (HTTP $code)${if (snippet.isNotBlank()) ": $snippet" else ""}"
        lastSyncError = msg
        Log.w("SupabaseService", msg)
    }

    private fun recordException(context: String, e: Exception) {
        val msg = "$context: ${e.javaClass.simpleName}: ${e.message ?: "unknown error"}"
        lastSyncError = msg
        Log.w("SupabaseService", msg)
    }

    private data class CachedDnsEntry(
        val addresses: List<InetAddress>,
        val expiresAtMillis: Long
    )

    private val dnsCache = ConcurrentHashMap<String, CachedDnsEntry>()

    private val dohClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()

    private val resilientDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            val cleanHost = hostname.trim()
            if (isLocalHost(cleanHost)) {
                return Dns.SYSTEM.lookup(cleanHost)
            }

            val now = System.currentTimeMillis()
            val cached = dnsCache[cleanHost]
            if (cached != null && cached.expiresAtMillis > now && cached.addresses.isNotEmpty()) {
                return cached.addresses
            }

            if (preferDoh) {
                val dohAddrs = resolveViaDoh(cleanHost)
                if (dohAddrs.isNotEmpty()) {
                    dnsCache[cleanHost] = CachedDnsEntry(dohAddrs, now + 5 * 60_000L)
                    return dohAddrs
                }
            }

            val systemAddrs = try {
                filterAndSortAddresses(cleanHost, Dns.SYSTEM.lookup(cleanHost))
            } catch (_: Exception) {
                emptyList()
            }

            if (systemAddrs.isNotEmpty()) {
                dnsCache[cleanHost] = CachedDnsEntry(systemAddrs, now + 5 * 60_000L)
                return systemAddrs
            }

            // System DNS failed or returned sinkhole/invalid address -> fallback to DoH (1.1.1.1 / 8.8.8.8)
            val dohFallback = resolveViaDoh(cleanHost)
            if (dohFallback.isNotEmpty()) {
                preferDoh = true
                dnsCache[cleanHost] = CachedDnsEntry(dohFallback, now + 5 * 60_000L)
                return dohFallback
            }

            throw UnknownHostException("Unable to resolve host '$cleanHost' via System DNS or DoH")
        }
    }

    private val client = OkHttpClient.Builder()
        .dns(resilientDns)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val request = chain.request()
            try {
                chain.proceed(request)
            } catch (e: IOException) {
                val host = request.url.host
                if (!isLocalHost(host) && !preferDoh) {
                    preferDoh = true
                    dnsCache.remove(host)
                    chain.proceed(request)
                } else {
                    throw e
                }
            }
        }
        .build()

    // Configurable endpoint & key (loaded from BuildConfig Secrets or Admin runtime configuration)
    var supabaseUrl: String = try {
        val field = BuildConfig::class.java.getField("SUPABASE_URL")
        (field.get(null) as? String)?.trim()?.takeIf { it.isNotBlank() && !it.contains("your-project") } ?: ""
    } catch (_: Exception) { "" }

    var supabaseAnonKey: String = try {
        val field = BuildConfig::class.java.getField("SUPABASE_ANON_KEY")
        (field.get(null) as? String)?.trim()?.takeIf { it.isNotBlank() && !it.contains("your-supabase") } ?: ""
    } catch (_: Exception) { "" }

    fun isConfigured(): Boolean {
        val cleanUrl = supabaseUrl.trim()
        val cleanKey = supabaseAnonKey.trim()
        return cleanUrl.isNotBlank() &&
            cleanKey.isNotBlank() &&
            !cleanUrl.contains("your-project", ignoreCase = true) &&
            !cleanUrl.contains("your-supabase", ignoreCase = true) &&
            !cleanKey.contains("your-supabase", ignoreCase = true) &&
            !cleanKey.contains("your-anon-key", ignoreCase = true)
    }

    /**
     * Lightweight ~40-byte table change probe using PostgREST `Prefer: count=exact` and `limit=1`.
     * Returns "<totalCount>|<newestKey>" or null if unavailable (caller fails open safely).
     */
    suspend fun fetchTableSignature(
        tablePathWithFilter: String,
        keyColumn: String = "id",
        orderParam: String? = "id.desc"
    ): String? = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext null
        val sep = if (tablePathWithFilter.contains("?")) "&" else "?"
        val baseUrl = cleanRestBaseUrl()
        val candidates = buildList {
            if (!orderParam.isNullOrBlank()) {
                add("$baseUrl/rest/v1/$tablePathWithFilter${sep}select=$keyColumn&order=$orderParam&limit=1")
            }
            add("$baseUrl/rest/v1/$tablePathWithFilter${sep}select=$keyColumn&limit=1")
        }
        for (url in candidates) {
            try {
                val req = Request.Builder()
                    .url(url)
                    .addHeader("apikey", supabaseAnonKey)
                    .addHeader("Authorization", "Bearer $supabaseAnonKey")
                    .addHeader("Prefer", "count=exact")
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val contentRange = resp.header("Content-Range").orEmpty()
                        val totalCount = contentRange.substringAfter("/", "").trim().takeIf {
                            it.isNotEmpty() && it != "*"
                        } ?: "?"
                        val body = resp.body?.string().orEmpty().ifBlank { "[]" }
                        val arr = JSONArray(body)
                        val topVal = if (arr.length() > 0) {
                            val obj = arr.optJSONObject(0)
                            obj?.optString(keyColumn.substringBefore(",").trim(), "").orEmpty()
                        } else {
                            ""
                        }
                        val secondaryVal = if (arr.length() > 0 && keyColumn.contains(",")) {
                            val secondCol = keyColumn.substringAfter(",").trim()
                            arr.optJSONObject(0)?.optString(secondCol, "").orEmpty()
                        } else {
                            ""
                        }
                        if (totalCount != "?" || arr.length() == 0) {
                            return@withContext "$totalCount|$topVal|$secondaryVal"
                        }
                    } else if (resp.code != 400) {
                        return@withContext null
                    }
                }
            } catch (_: Exception) {
                return@withContext null
            }
        }
        null
    }

    internal fun normalizeSupabaseUrl(raw: String): String {
        return com.example.util.SecurityUtils.validateSupabaseEndpointUrl(raw).getOrDefault("")
    }

    private fun cleanRestBaseUrl(): String {
        val trimmed = supabaseUrl.trim()
        if (trimmed.isBlank()) return ""
        return normalizeSupabaseUrl(trimmed).ifBlank {
            trimmed
                .removeSuffix("/")
                .removeSuffix("/rest/v1")
                .removeSuffix("/auth/v1")
                .removeSuffix("/")
        }
    }

    private fun isLocalHost(host: String): Boolean {
        return host.equals("localhost", ignoreCase = true) ||
            host == "127.0.0.1" ||
            host == "::1" ||
            host == "10.0.2.2"
    }

    private fun filterAndSortAddresses(host: String, raw: List<InetAddress>): List<InetAddress> {
        val valid = raw.filter { addr ->
            isLocalHost(host) || (
                !addr.isAnyLocalAddress &&
                    !addr.isLoopbackAddress &&
                    !addr.isLinkLocalAddress &&
                    !addr.isSiteLocalAddress &&
                    !addr.isMulticastAddress
                )
        }
        // Prefer IPv4 first to avoid slow/broken IPv6 stalls on dual-stack mobile networks
        return valid.sortedBy { if (it is Inet4Address) 0 else 1 }
    }

    private fun resolveViaDoh(hostname: String): List<InetAddress> {
        val encodedHost = try {
            java.net.URLEncoder.encode(hostname, "UTF-8")
        } catch (_: Exception) {
            hostname
        }
        val endpoints = listOf(
            "https://1.1.1.1/dns-query?name=$encodedHost&type=A",
            "https://8.8.8.8/resolve?name=$encodedHost&type=A"
        )
        for (dohUrl in endpoints) {
            try {
                val req = Request.Builder()
                    .url(dohUrl)
                    .addHeader("Accept", "application/dns-json")
                    .get()
                    .build()
                dohClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val body = resp.body?.string().orEmpty()
                        val parsed = parseDohIps(body, hostname)
                        if (parsed.isNotEmpty()) return parsed
                    }
                }
            } catch (e: Exception) {
                Log.w("SupabaseService", "DoH lookup failed at $dohUrl: ${e.message}")
            }
        }
        return emptyList()
    }

    internal fun parseDohIps(jsonBody: String, hostname: String): List<InetAddress> {
        if (jsonBody.isBlank()) return emptyList()
        return try {
            val obj = JSONObject(jsonBody)
            val answers = obj.optJSONArray("Answer") ?: return emptyList()
            val results = mutableListOf<InetAddress>()
            val ipv4Regex = Regex("""^\d{1,3}(\.\d{1,3}){3}$""")
            for (i in 0 until answers.length()) {
                val entry = answers.optJSONObject(i) ?: continue
                val type = entry.optInt("type", 0)
                val ipStr = entry.optString("data", "").trim()
                if (type == 1 && ipv4Regex.matches(ipStr)) {
                    try {
                        val addr = InetAddress.getByAddress(hostname, InetAddress.getByName(ipStr).address)
                        if (!addr.isAnyLocalAddress && !addr.isLoopbackAddress && !addr.isSiteLocalAddress) {
                            results.add(addr)
                        }
                    } catch (_: Exception) {}
                }
            }
            results
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun testConnection(url: String = supabaseUrl, key: String = supabaseAnonKey): SupabaseConnectionState = withContext(Dispatchers.IO) {
        val cleanKey = stripInvisibleChars(key).trim()
        val sanitizedUrl = stripInvisibleChars(url).trim()
        if (sanitizedUrl.isBlank() || cleanKey.isBlank()) {
            return@withContext SupabaseConnectionState.Error("Please provide both Supabase URL and Anon Key.")
        }
        val cleanUrl = com.example.util.SecurityUtils.validateSupabaseEndpointUrl(sanitizedUrl).getOrElse { err ->
            return@withContext SupabaseConnectionState.Error(err.message ?: "Invalid Supabase URL.")
        }
        val parsedHttpUrl = cleanUrl.toHttpUrlOrNull()
        if (parsedHttpUrl == null || parsedHttpUrl.host.isBlank()) {
            return@withContext SupabaseConnectionState.Error("Invalid Supabase URL. Expected format: https://your-project.supabase.co")
        }

        try {
            var connected = false
            var statusCode = 0
            var lastErrorDetail: String? = null
            var lastException: Exception? = null

            val probeUrls = listOf(
                "$cleanUrl/auth/v1/health",
                "$cleanUrl/rest/v1/students?select=id&limit=1",
                "$cleanUrl/rest/v1/"
            )

            for (probeUrl in probeUrls) {
                if (connected) break
                try {
                    val req = Request.Builder()
                        .url(probeUrl)
                        .addHeader("apikey", cleanKey)
                        .addHeader("Authorization", "Bearer $cleanKey")
                        .get()
                        .build()

                    client.newCall(req).execute().use { response ->
                        statusCode = response.code
                        if (response.isSuccessful || response.code == 200 || response.code == 206) {
                            connected = true
                        } else {
                            val snippet = response.body?.string()?.take(180)?.trim().orEmpty()
                            lastErrorDetail = snippet.ifBlank { response.message }
                        }
                    }
                } catch (e: Exception) {
                    lastException = e
                    Log.w("SupabaseService", "Probe failed ($probeUrl): ${e.javaClass.simpleName}: ${e.message}")
                }
            }

            if (connected) {
                supabaseUrl = cleanUrl
                supabaseAnonKey = cleanKey
                val via = if (preferDoh) " via Secure DoH" else ""
                SupabaseConnectionState.Connected(cleanUrl, "Connected successfully$via (HTTP $statusCode)")
            } else if (statusCode == 0) {
                val reason = lastException?.let {
                    "${it.javaClass.simpleName}: ${it.localizedMessage ?: "No response"}"
                } ?: "No response from server"
                SupabaseConnectionState.Error(
                    "Unable to reach Supabase server ($reason). Check your internet connection or Private DNS."
                )
            } else if (statusCode == 401 || statusCode == 403) {
                SupabaseConnectionState.Error(
                    "Authentication rejected (HTTP $statusCode). Check your Supabase Anon / Publishable key."
                )
            } else if (statusCode == 404) {
                SupabaseConnectionState.Error(
                    "Supabase endpoint returned HTTP 404. Verify your Project URL and run the SQL Schema Blueprint."
                )
            } else {
                val detailSuffix = lastErrorDetail?.takeIf { it.isNotBlank() }?.let { " — $it" } ?: ""
                SupabaseConnectionState.Error("Supabase returned HTTP $statusCode$detailSuffix")
            }
        } catch (e: Exception) {
            SupabaseConnectionState.Error("Network error connecting to Supabase: ${e.javaClass.simpleName}: ${e.localizedMessage}")
        }
    }

    private fun encodeQueryParam(value: String): String {
        return try {
            java.net.URLEncoder.encode(value, "UTF-8").replace("+", "%20")
        } catch (_: Exception) {
            value
        }
    }

    /**
     * Escapes PostgREST ilike wildcard characters so email/ID lookups only match literal values.
     */
    private fun escapeIlikeLiteral(value: String): String {
        return value
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_")
            .replace("*", "\\*")
    }

    private fun buildPostgrestInFilter(values: List<String>): String {
        val joined = values.joinToString(",") { raw ->
            val escaped = raw.replace("\\", "\\\\").replace("\"", "\\\"")
            "\"$escaped\""
        }
        return encodeQueryParam("($joined)")
    }

    internal fun currentIsoUtcTimestamp(): String {
        val sdf = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US)
        sdf.timeZone = java.util.TimeZone.getTimeZone("UTC")
        return sdf.format(java.util.Date())
    }

    // Helper to safely delete old records from speaking_evaluations sync channel before inserting
    private fun cleanSyncRows(studentId: String, targetPhrase: String): Boolean {
        return try {
            val baseUrl = cleanRestBaseUrl()
            val encodedStudent = encodeQueryParam(studentId)
            val encodedPhrase = encodeQueryParam(targetPhrase)
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/speaking_evaluations?student_id=eq.$encodedStudent&target_phrase=eq.$encodedPhrase")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .delete()
                .build()
            client.newCall(req).execute().use { it.isSuccessful }
        } catch (e: Exception) {
            Log.w("SupabaseService", "cleanSyncRows failed for $studentId/$targetPhrase: ${e.message}")
            false
        }
    }

    private fun cleanSyncRowsBatch(studentId: String, targetPhrases: List<String>): Boolean {
        if (targetPhrases.isEmpty()) return true
        return try {
            val baseUrl = cleanRestBaseUrl()
            val encodedStudent = encodeQueryParam(studentId)
            val inFilter = buildPostgrestInFilter(targetPhrases)
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/speaking_evaluations?student_id=eq.$encodedStudent&target_phrase=in.$inFilter")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .delete()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    Log.w("SupabaseService", "cleanSyncRowsBatch HTTP ${resp.code}: ${resp.body?.string()?.take(180)}")
                }
                resp.isSuccessful
            }
        } catch (e: Exception) {
            Log.w("SupabaseService", "cleanSyncRowsBatch failed for $studentId: ${e.message}")
            false
        }
    }

    // =========================================================================
    // STUDENTS & TEACHERS SYNC
    // =========================================================================

    private fun parseStudentJson(
        obj: JSONObject,
        progressByKey: Map<String, Pair<Int, Int>>,
        fallbackIndex: Int = 0
    ): StudentManagementInfo {
        val id = obj.optString("id", "").trim().ifBlank { "std_${System.currentTimeMillis()}_$fallbackIndex" }
        val name = obj.optString("name", "").trim().ifBlank { "Student" }
        val email = obj.optString("email", "").trim().lowercase()
        val batch = obj.optString("batch", "").trim().ifBlank { AcademicClasses.DEFAULT_CLASS }
        val pin = if (obj.isNull("security_pin")) "" else obj.optString("security_pin", "").trim()
        val isActive = if (obj.has("is_active") && !obj.isNull("is_active")) obj.optBoolean("is_active", true) else true
        val rowXp = if (obj.has("xp_points") && !obj.isNull("xp_points")) obj.optInt("xp_points", 0) else 100
        val progress = progressByKey[id.lowercase()] ?: progressByKey[email]
        val xp = progress?.first?.takeIf { it > 0 || rowXp == 0 } ?: rowXp
        val speakingScore = progress?.second?.takeIf { it in 0..100 } ?: if (xp == 0) 0 else 75
        val joined = obj.optString("created_at", "Nov 2026").take(10)

        return StudentManagementInfo(
            id = id,
            name = name,
            email = email,
            avatarEmoji = "🎓",
            batch = batch,
            level = LearningLevel.INTERMEDIATE,
            isActive = isActive,
            speakingScore = speakingScore,
            pronunciationScore = speakingScore,
            fluencyScore = speakingScore,
            grammarScore = speakingScore,
            vocabularyScore = speakingScore,
            listeningScore = speakingScore,
            streakDays = if (xp == 0) 0 else 1,
            xpPoints = xp,
            joinedDate = joined,
            teacherNotes = "Synced from Supabase database",
            securityPin = pin
        )
    }

    private fun parseTeacherJson(obj: JSONObject, fallbackIndex: Int = 0): User {
        val id = obj.optString("id", "").trim().ifBlank { "tch_${System.currentTimeMillis()}_$fallbackIndex" }
        val name = obj.optString("name", "").trim().ifBlank { "Faculty Instructor" }
        val email = obj.optString("email", "").trim().lowercase()
        val dept = obj.optString("department", "").trim().ifBlank { "Spoken English Dept" }
        val pin = if (obj.isNull("security_pin")) "" else obj.optString("security_pin", "").trim()
        val isActive = if (obj.has("is_active") && !obj.isNull("is_active")) obj.optBoolean("is_active", true) else true
        val joined = obj.optString("created_at", "Nov 2026").take(10)

        return User(
            id = id,
            name = name,
            email = email,
            role = Role.TEACHER,
            avatarEmoji = "👨‍🏫",
            batch = dept,
            isActive = isActive,
            joinedDate = joined,
            securityPin = pin
        )
    }

    private fun fetchStudentProgressFor(studentId: String, email: String): Map<String, Pair<Int, Int>> {
        val keys = listOf(studentId.trim(), email.trim().lowercase()).filter { it.isNotBlank() }.distinct()
        if (keys.isEmpty()) return emptyMap()
        val map = mutableMapOf<String, Pair<Int, Int>>()
        try {
            val inFilter = buildPostgrestInFilter(keys)
            val req = Request.Builder()
                .url("$supabaseUrl/rest/v1/student_progress?student_id=in.$inFilter&select=*&limit=5")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val arr = JSONArray(resp.body?.string().orEmpty().ifBlank { "[]" })
                    for (i in 0 until arr.length()) {
                        val p = arr.optJSONObject(i) ?: continue
                        val key = p.optString("student_id", "").trim().lowercase()
                        if (key.isNotBlank()) {
                            val xp = if (p.has("xp_points") && !p.isNull("xp_points")) p.optInt("xp_points", 0) else 0
                            val spk = if (p.has("speaking_score") && !p.isNull("speaking_score")) p.optInt("speaking_score", 0) else 0
                            map[key] = xp to spk
                        }
                    }
                }
            }
        } catch (_: Exception) {}
        return map
    }

    /**
     * Performs a direct targeted student lookup by email or ID without waiting for full-table sync.
     * Falls back to an exact trimmed case-insensitive match if targeted filters return empty.
     */
    suspend fun fetchStudentByIdentifier(identifier: String): RemoteAccountLookup<StudentManagementInfo> = withContext(Dispatchers.IO) {
        lastStudentLookupSawEmptyTable = false
        val rawId = stripInvisibleChars(identifier).trim()
        val cleanId = normalizeIdentifier(identifier)
        if (cleanId.isBlank()) return@withContext RemoteAccountLookup.NotFound
        if (!isConfigured()) return@withContext RemoteAccountLookup.Error("Cloud database is not configured.")
        val baseUrl = cleanRestBaseUrl()
        val anonKey = supabaseAnonKey.trim()

        val queries = buildList {
            // Query case-insensitively first so mixed-case duplicate rows are all evaluated together
            add("email=ilike.${encodeQueryParam(escapeIlikeLiteral(cleanId))}")
            add("email=eq.${encodeQueryParam(cleanId)}")
            add("id=eq.${encodeQueryParam(rawId)}")
            if (rawId != cleanId) {
                add("id=eq.${encodeQueryParam(cleanId)}")
            }
        }.distinct()

        fun pickBestMatch(arr: JSONArray, requireIdentifierMatch: Boolean): Pair<JSONObject, Long>? {
            var bestObj: JSONObject? = null
            var bestExactMatch = false
            var bestHasPin = false
            var bestCreatedAt = -1L
            for (i in 0 until arr.length()) {
                val candidate = arr.optJSONObject(i) ?: continue
                val rowEmail = normalizeIdentifier(candidate.optString("email", ""))
                val rowId = normalizeIdentifier(candidate.optString("id", ""))
                val matches = rowEmail == cleanId || rowId == cleanId
                if (requireIdentifierMatch && !matches) continue
                val exactMatch = matches
                val hasPin = !candidate.isNull("security_pin") && candidate.optString("security_pin", "").trim().isNotBlank()
                val candCreated = parseIsoTimestampMillis(candidate.optString("created_at", ""))
                val isBetter = bestObj == null ||
                    (exactMatch && !bestExactMatch) ||
                    (exactMatch == bestExactMatch && hasPin && !bestHasPin) ||
                    (exactMatch == bestExactMatch && hasPin == bestHasPin && candCreated > bestCreatedAt)
                if (isBetter) {
                    bestObj = candidate
                    bestExactMatch = exactMatch
                    bestHasPin = hasPin
                    bestCreatedAt = candCreated
                }
            }
            return bestObj?.let { it to bestCreatedAt.coerceAtLeast(0L) }
        }

        var lastError: String? = null
        var anySuccess = false

        for (query in queries) {
            try {
                val req = Request.Builder()
                    .url("$baseUrl/rest/v1/students?$query&select=*&limit=50")
                    .addHeader("apikey", anonKey)
                    .addHeader("Authorization", "Bearer $anonKey")
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (resp.isSuccessful) {
                        anySuccess = true
                        val arr = JSONArray(body.ifBlank { "[]" })
                        val best = pickBestMatch(arr, requireIdentifierMatch = false)
                        if (best != null) {
                            val (bestObj, bestCreatedAt) = best
                            val rowId = stripInvisibleChars(bestObj.optString("id", "")).trim()
                            val rowEmail = normalizeIdentifier(bestObj.optString("email", ""))
                            val progress = fetchStudentProgressFor(rowId, rowEmail)
                            return@withContext RemoteAccountLookup.Found(
                                account = parseStudentJson(bestObj, progress),
                                createdAtMillis = bestCreatedAt
                            )
                        }
                    } else {
                        val errMsg = "fetchStudentByIdentifier (HTTP ${resp.code}): ${body.take(180)}"
                        lastError = errMsg
                        recordError("fetchStudentByIdentifier", resp.code, body)
                    }
                }
            } catch (e: Exception) {
                lastError = e.message ?: e.javaClass.simpleName
                recordException("fetchStudentByIdentifier", e)
            }
        }

        // Paginated normalized fallback scan in case a row has leading/trailing whitespace, hidden chars, or >1000 rows
        if (anySuccess) {
            val pageSize = 1000
            var totalRowsSeen = 0
            var scanFailed = false
            var bestFallback: JSONObject? = null
            var bestHasPin = false
            var bestCreatedAt = -1L

            for (page in 0 until 10) {
                val offset = page * pageSize
                try {
                    val req = Request.Builder()
                        .url("$baseUrl/rest/v1/students?select=*&limit=$pageSize&offset=$offset")
                        .addHeader("apikey", anonKey)
                        .addHeader("Authorization", "Bearer $anonKey")
                        .get()
                        .build()
                    var fetchedCount = 0
                    client.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) {
                            val arr = JSONArray(resp.body?.string().orEmpty().ifBlank { "[]" })
                            fetchedCount = arr.length()
                            totalRowsSeen += fetchedCount
                            val candidate = pickBestMatch(arr, requireIdentifierMatch = true)
                            if (candidate != null) {
                                val (candObj, candCreated) = candidate
                                val candHasPin = !candObj.isNull("security_pin") && candObj.optString("security_pin", "").trim().isNotBlank()
                                if (bestFallback == null ||
                                    (candHasPin && !bestHasPin) ||
                                    (candHasPin == bestHasPin && candCreated > bestCreatedAt)
                                ) {
                                    bestFallback = candObj
                                    bestHasPin = candHasPin
                                    bestCreatedAt = candCreated
                                }
                            }
                        } else {
                            scanFailed = true
                            lastError = "fetchStudentByIdentifier(fallback HTTP ${resp.code}): ${resp.body?.string().orEmpty().take(180)}"
                            recordError("fetchStudentByIdentifier(fallback)", resp.code, lastError.orEmpty())
                        }
                    }
                    if (scanFailed || fetchedCount < pageSize) break
                } catch (e: Exception) {
                    scanFailed = true
                    lastError = e.message ?: e.javaClass.simpleName
                    recordException("fetchStudentByIdentifier(fallback)", e)
                    break
                }
            }

            if (bestFallback != null) {
                val rowObj = bestFallback!!
                val rowId = stripInvisibleChars(rowObj.optString("id", "")).trim()
                val rowEmail = normalizeIdentifier(rowObj.optString("email", ""))
                val progress = fetchStudentProgressFor(rowId, rowEmail)
                return@withContext RemoteAccountLookup.Found(
                    account = parseStudentJson(rowObj, progress),
                    createdAtMillis = bestCreatedAt.coerceAtLeast(0L)
                )
            }
            if (scanFailed && totalRowsSeen == 0) {
                return@withContext RemoteAccountLookup.Error(lastError ?: "Unable to scan student accounts from the server.")
            }
            if (!scanFailed && totalRowsSeen == 0) {
                lastStudentLookupSawEmptyTable = true
            }
            RemoteAccountLookup.NotFound
        } else {
            RemoteAccountLookup.Error(lastError ?: "Unable to verify student account with the server.")
        }
    }

    /**
     * Performs a direct targeted teacher lookup by email or ID without waiting for full-table sync.
     */
    suspend fun fetchTeacherByIdentifier(identifier: String): RemoteAccountLookup<User> = withContext(Dispatchers.IO) {
        val rawId = stripInvisibleChars(identifier).trim()
        val cleanId = normalizeIdentifier(identifier)
        if (cleanId.isBlank()) return@withContext RemoteAccountLookup.NotFound
        if (!isConfigured()) return@withContext RemoteAccountLookup.Error("Cloud database is not configured.")
        val baseUrl = cleanRestBaseUrl()
        val anonKey = supabaseAnonKey.trim()

        val queries = buildList {
            add("email=ilike.${encodeQueryParam(escapeIlikeLiteral(cleanId))}")
            add("email=eq.${encodeQueryParam(cleanId)}")
            add("id=eq.${encodeQueryParam(rawId)}")
            if (rawId != cleanId) {
                add("id=eq.${encodeQueryParam(cleanId)}")
            }
        }.distinct()

        fun pickBestMatch(arr: JSONArray, requireIdentifierMatch: Boolean): Pair<JSONObject, Long>? {
            var bestObj: JSONObject? = null
            var bestExactMatch = false
            var bestHasPin = false
            var bestCreatedAt = -1L
            for (i in 0 until arr.length()) {
                val candidate = arr.optJSONObject(i) ?: continue
                val rowEmail = normalizeIdentifier(candidate.optString("email", ""))
                val rowId = normalizeIdentifier(candidate.optString("id", ""))
                val matches = rowEmail == cleanId || rowId == cleanId
                if (requireIdentifierMatch && !matches) continue
                val hasPin = !candidate.isNull("security_pin") && candidate.optString("security_pin", "").trim().isNotBlank()
                val candCreated = parseIsoTimestampMillis(candidate.optString("created_at", ""))
                val isBetter = bestObj == null ||
                    (matches && !bestExactMatch) ||
                    (matches == bestExactMatch && hasPin && !bestHasPin) ||
                    (matches == bestExactMatch && hasPin == bestHasPin && candCreated > bestCreatedAt)
                if (isBetter) {
                    bestObj = candidate
                    bestExactMatch = matches
                    bestHasPin = hasPin
                    bestCreatedAt = candCreated
                }
            }
            return bestObj?.let { it to bestCreatedAt.coerceAtLeast(0L) }
        }

        var lastError: String? = null
        var anySuccess = false

        for (query in queries) {
            try {
                val req = Request.Builder()
                    .url("$baseUrl/rest/v1/teachers?$query&select=*&limit=50")
                    .addHeader("apikey", anonKey)
                    .addHeader("Authorization", "Bearer $anonKey")
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (resp.isSuccessful) {
                        anySuccess = true
                        val arr = JSONArray(body.ifBlank { "[]" })
                        val best = pickBestMatch(arr, requireIdentifierMatch = false)
                        if (best != null) {
                            return@withContext RemoteAccountLookup.Found(
                                account = parseTeacherJson(best.first),
                                createdAtMillis = best.second
                            )
                        }
                    } else {
                        val errMsg = "fetchTeacherByIdentifier (HTTP ${resp.code}): ${body.take(180)}"
                        lastError = errMsg
                        recordError("fetchTeacherByIdentifier", resp.code, body)
                    }
                }
            } catch (e: Exception) {
                lastError = e.message ?: e.javaClass.simpleName
                recordException("fetchTeacherByIdentifier", e)
            }
        }

        if (anySuccess) {
            val pageSize = 1000
            var totalRowsSeen = 0
            var scanFailed = false
            var bestFallback: JSONObject? = null
            var bestHasPin = false
            var bestCreatedAt = -1L

            for (page in 0 until 10) {
                val offset = page * pageSize
                try {
                    val req = Request.Builder()
                        .url("$baseUrl/rest/v1/teachers?select=*&limit=$pageSize&offset=$offset")
                        .addHeader("apikey", anonKey)
                        .addHeader("Authorization", "Bearer $anonKey")
                        .get()
                        .build()
                    var fetchedCount = 0
                    client.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) {
                            val arr = JSONArray(resp.body?.string().orEmpty().ifBlank { "[]" })
                            fetchedCount = arr.length()
                            totalRowsSeen += fetchedCount
                            val candidate = pickBestMatch(arr, requireIdentifierMatch = true)
                            if (candidate != null) {
                                val (candObj, candCreated) = candidate
                                val candHasPin = !candObj.isNull("security_pin") && candObj.optString("security_pin", "").trim().isNotBlank()
                                if (bestFallback == null ||
                                    (candHasPin && !bestHasPin) ||
                                    (candHasPin == bestHasPin && candCreated > bestCreatedAt)
                                ) {
                                    bestFallback = candObj
                                    bestHasPin = candHasPin
                                    bestCreatedAt = candCreated
                                }
                            }
                        } else {
                            scanFailed = true
                            lastError = "fetchTeacherByIdentifier(fallback HTTP ${resp.code}): ${resp.body?.string().orEmpty().take(180)}"
                            recordError("fetchTeacherByIdentifier(fallback)", resp.code, lastError.orEmpty())
                        }
                    }
                    if (scanFailed || fetchedCount < pageSize) break
                } catch (e: Exception) {
                    scanFailed = true
                    lastError = e.message ?: e.javaClass.simpleName
                    recordException("fetchTeacherByIdentifier(fallback)", e)
                    break
                }
            }

            if (bestFallback != null) {
                return@withContext RemoteAccountLookup.Found(
                    account = parseTeacherJson(bestFallback!!),
                    createdAtMillis = bestCreatedAt.coerceAtLeast(0L)
                )
            }
            if (scanFailed && totalRowsSeen == 0) {
                return@withContext RemoteAccountLookup.Error(lastError ?: "Unable to scan faculty accounts from the server.")
            }
            RemoteAccountLookup.NotFound
        } else {
            RemoteAccountLookup.Error(lastError ?: "Unable to verify faculty account with the server.")
        }
    }

    suspend fun fetchStudents(includePrivateFields: Boolean = true): List<StudentManagementInfo> = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext emptyList()
        val list = mutableListOf<StudentManagementInfo>()
        try {
            // Narrow select on student_progress (staff only — students use students.xp_points to stay low-egress)
            val progressByKey = mutableMapOf<String, Pair<Int, Int>>()
            if (includePrivateFields) {
                try {
                    val progReq = Request.Builder()
                        .url("$supabaseUrl/rest/v1/student_progress?select=student_id,xp_points,speaking_score&limit=500")
                        .addHeader("apikey", supabaseAnonKey)
                        .addHeader("Authorization", "Bearer $supabaseAnonKey")
                        .get()
                        .build()
                    client.newCall(progReq).execute().use { progResp ->
                        if (progResp.isSuccessful) {
                            val progArr = JSONArray(progResp.body?.string().orEmpty().ifBlank { "[]" })
                            for (i in 0 until progArr.length()) {
                                val p = progArr.optJSONObject(i) ?: continue
                                val key = p.optString("student_id", "").trim().lowercase()
                                if (key.isNotBlank()) {
                                    val xp = if (p.has("xp_points") && !p.isNull("xp_points")) p.optInt("xp_points", 0) else 0
                                    val spk = if (p.has("speaking_score") && !p.isNull("speaking_score")) p.optInt("speaking_score", 0) else 0
                                    progressByKey[key] = xp to spk
                                }
                            }
                        }
                    }
                } catch (_: Exception) {}
            }

            val studentSelect = if (includePrivateFields) {
                "id,name,email,batch,security_pin,is_active,xp_points,created_at"
            } else {
                "id,name,batch,is_active,xp_points,created_at"
            }
            val request = Request.Builder()
                .url("$supabaseUrl/rest/v1/students?select=$studentSelect&limit=500")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body?.string().orEmpty().ifBlank { "[]" }
                    val jsonArray = JSONArray(body)
                    for (i in 0 until jsonArray.length()) {
                        val obj = jsonArray.getJSONObject(i)
                        list.add(parseStudentJson(obj, progressByKey, fallbackIndex = i))
                    }
                } else {
                    recordError("fetchStudents", response.code, response.body?.string().orEmpty())
                }
            }
        } catch (e: Exception) {
            recordException("fetchStudents", e)
        }
        list
    }

    suspend fun fetchTeachers(includePrivateFields: Boolean = true): List<User> = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext emptyList()
        val list = mutableListOf<User>()
        try {
            val teacherSelect = if (includePrivateFields) {
                "id,name,email,department,security_pin,is_active,created_at"
            } else {
                "id,name,department,is_active,created_at"
            }
            val request = Request.Builder()
                .url("$supabaseUrl/rest/v1/teachers?select=$teacherSelect&limit=200")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body?.string().orEmpty().ifBlank { "[]" }
                    val jsonArray = JSONArray(body)
                    for (i in 0 until jsonArray.length()) {
                        val obj = jsonArray.getJSONObject(i)
                        list.add(parseTeacherJson(obj, fallbackIndex = i))
                    }
                } else {
                    recordError("fetchTeachers", response.code, response.body?.string().orEmpty())
                }
            }
        } catch (e: Exception) {
            recordException("fetchTeachers", e)
        }
        list
    }

    suspend fun saveStudentAccount(
        id: String,
        name: String,
        email: String,
        batch: String,
        securityPin: String,
        xpPoints: Int = 100,
        coins: Int = 50,
        isActive: Boolean = true,
        allowOverwriteExistingEmail: Boolean = true
    ): Boolean = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext false

        val cleanId = stripInvisibleChars(id).trim()
        val cleanName = name.trim()
        val cleanEmail = normalizeIdentifier(email)
        val cleanBatch = batch.trim()
        val cleanPin = pinOrTrim(securityPin)
        val baseUrl = cleanRestBaseUrl()
        val anonKey = supabaseAnonKey.trim()

        val nowIso = currentIsoUtcTimestamp()
        val fullPayload = JSONObject().apply {
            put("id", cleanId)
            put("name", cleanName)
            put("email", cleanEmail)
            put("batch", cleanBatch)
            put("security_pin", cleanPin)
            put("role", "STUDENT")
            put("xp_points", xpPoints)
            put("coins", coins)
            put("is_active", isActive)
            if (allowOverwriteExistingEmail) {
                put("created_at", nowIso)
            }
        }
        val corePayload = JSONObject().apply {
            put("id", cleanId)
            put("name", cleanName)
            put("email", cleanEmail)
            put("batch", cleanBatch)
            put("security_pin", cleanPin)
        }

        fun postPayload(payload: JSONObject): Pair<Int, String> {
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/students?on_conflict=id")
                .addHeader("apikey", anonKey)
                .addHeader("Authorization", "Bearer $anonKey")
                .addHeader("Prefer", "resolution=merge-duplicates,return=representation")
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()
            return client.newCall(req).execute().use { resp ->
                resp.code to resp.body?.string().orEmpty()
            }
        }

        fun confirmRowExistsById(): Boolean {
            return try {
                val req = Request.Builder()
                    .url("$baseUrl/rest/v1/students?id=eq.${encodeQueryParam(cleanId)}&select=id&limit=1")
                    .addHeader("apikey", anonKey)
                    .addHeader("Authorization", "Bearer $anonKey")
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use false
                    val body = resp.body?.string().orEmpty().trim()
                    body.startsWith("[") && body != "[]"
                }
            } catch (_: Exception) {
                false
            }
        }

        fun patchByQuery(query: String, payload: JSONObject): Boolean {
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/students?$query")
                .addHeader("apikey", anonKey)
                .addHeader("Authorization", "Bearer $anonKey")
                .addHeader("Prefer", "return=representation")
                .patch(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()
            return client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    recordError("saveStudentAccount(patch)", resp.code, resp.body?.string().orEmpty())
                    false
                } else {
                    val body = resp.body?.string().orEmpty().trim()
                    body.startsWith("[") && body != "[]"
                }
            }
        }

        fun patchByEmail(payload: JSONObject): Boolean {
            if (cleanEmail.isBlank()) return false
            return patchByQuery("email=eq.${encodeQueryParam(cleanEmail)}", payload) ||
                patchByQuery("email=ilike.${encodeQueryParam(escapeIlikeLiteral(cleanEmail))}", payload)
        }

        var lastException: IOException? = null
        repeat(2) { attempt ->
            try {
                var (code, body) = postPayload(fullPayload)
                var saved = code in 200..299
                if (!saved && code == 400) {
                    recordError("saveStudentAccount(full)", code, body)
                    val retry = postPayload(corePayload)
                    code = retry.first
                    body = retry.second
                    saved = code in 200..299
                }
                if (saved) {
                    val trimmedBody = body.trim()
                    if (trimmedBody.isEmpty() || trimmedBody == "[]") {
                        saved = confirmRowExistsById()
                    }
                }
                if (!saved && code == 409 && allowOverwriteExistingEmail) {
                    saved = patchByEmail(fullPayload) || patchByEmail(corePayload)
                }
                if (!saved) {
                    recordError("saveStudentAccount", code, body)
                } else {
                    syncStudentProgress(cleanId, xp = xpPoints, coins = coins, speakingScore = if (xpPoints == 0) 0 else 75, completedStages = 0)
                    if (cleanEmail.isNotBlank()) {
                        syncStudentProgress(cleanEmail, xp = xpPoints, coins = coins, speakingScore = if (xpPoints == 0) 0 else 75, completedStages = 0)
                    }
                }
                return@withContext saved
            } catch (e: IOException) {
                lastException = e
                recordException("saveStudentAccount", e)
                if (attempt == 0) {
                    kotlinx.coroutines.delay(350L)
                }
            } catch (e: Exception) {
                recordException("saveStudentAccount", e)
                return@withContext false
            }
        }
        if (lastException != null) {
            recordException("saveStudentAccount", lastException)
        }
        false
    }

    suspend fun updateStudentAccount(
        student: StudentManagementInfo,
        resetProgress: Boolean = false
    ): Boolean = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext false
        try {
            val cleanId = student.id.trim()
            val cleanEmail = student.email.trim().lowercase()
            val cleanPin = student.securityPin.trim()
            val fullPayload = JSONObject().apply {
                put("id", cleanId)
                put("name", student.name.trim())
                put("email", cleanEmail)
                put("batch", student.batch.trim())
                if (cleanPin.isNotBlank()) put("security_pin", cleanPin)
                put("role", "STUDENT")
                put("xp_points", if (resetProgress) 0 else student.xpPoints)
                if (resetProgress) {
                    put("coins", 0)
                }
                put("is_active", student.isActive)
            }
            val corePayload = JSONObject().apply {
                put("id", cleanId)
                put("name", student.name.trim())
                put("email", cleanEmail)
                put("batch", student.batch.trim())
                if (cleanPin.isNotBlank()) put("security_pin", cleanPin)
            }

            fun patchByQuery(query: String, payload: JSONObject): Boolean {
                val req = Request.Builder()
                    .url("$supabaseUrl/rest/v1/students?$query")
                    .addHeader("apikey", supabaseAnonKey)
                    .addHeader("Authorization", "Bearer $supabaseAnonKey")
                    .addHeader("Prefer", "return=representation")
                    .patch(payload.toString().toRequestBody("application/json".toMediaType()))
                    .build()
                return client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        recordError("updateStudentAccount(patch)", resp.code, resp.body?.string().orEmpty())
                        false
                    } else {
                        val body = resp.body?.string().orEmpty().trim()
                        body.startsWith("[") && body != "[]"
                    }
                }
            }

            fun postPayload(payload: JSONObject): Pair<Int, String> {
                val req = Request.Builder()
                    .url("$supabaseUrl/rest/v1/students?on_conflict=id")
                    .addHeader("apikey", supabaseAnonKey)
                    .addHeader("Authorization", "Bearer $supabaseAnonKey")
                    .addHeader("Prefer", "resolution=merge-duplicates")
                    .post(payload.toString().toRequestBody("application/json".toMediaType()))
                    .build()
                return client.newCall(req).execute().use { resp ->
                    resp.code to resp.body?.string().orEmpty()
                }
            }

            val encId = encodeQueryParam(cleanId)
            var saved = patchByQuery("id=eq.$encId", fullPayload) ||
                patchByQuery("id=eq.$encId", corePayload) ||
                (cleanEmail.isNotBlank() && (
                    patchByQuery("email=eq.${encodeQueryParam(cleanEmail)}", fullPayload) ||
                        patchByQuery("email=eq.${encodeQueryParam(cleanEmail)}", corePayload) ||
                        patchByQuery("email=ilike.${encodeQueryParam(escapeIlikeLiteral(cleanEmail))}", fullPayload) ||
                        patchByQuery("email=ilike.${encodeQueryParam(escapeIlikeLiteral(cleanEmail))}", corePayload)
                    ))

            if (!saved && cleanPin.isNotBlank()) {
                var (code, body) = postPayload(fullPayload)
                saved = code in 200..299
                if (!saved && code == 400) {
                    recordError("updateStudentAccount(full)", code, body)
                    val retry = postPayload(corePayload)
                    code = retry.first
                    body = retry.second
                    saved = code in 200..299
                }
                if (!saved) {
                    recordError("updateStudentAccount", code, body)
                }
            }

            if (resetProgress && saved) {
                syncStudentProgress(cleanId, xp = 0, coins = 0, speakingScore = 0, completedStages = 0)
                if (cleanEmail.isNotBlank()) {
                    syncStudentProgress(cleanEmail, xp = 0, coins = 0, speakingScore = 0, completedStages = 0)
                }
            }
            saved
        } catch (e: Exception) {
            recordException("updateStudentAccount", e)
            false
        }
    }

    suspend fun saveTeacherAccount(
        id: String,
        name: String,
        email: String,
        department: String,
        securityPin: String,
        isActive: Boolean = true
    ): Boolean = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext false

        try {
            val cleanEmail = email.trim().lowercase()
            val fullPayload = JSONObject().apply {
                put("id", id)
                put("name", name.trim())
                put("email", cleanEmail)
                put("department", department.trim())
                put("security_pin", securityPin)
                put("role", "TEACHER")
                put("is_active", isActive)
            }
            val corePayload = JSONObject().apply {
                put("id", id)
                put("name", name.trim())
                put("email", cleanEmail)
                put("department", department.trim())
                put("security_pin", securityPin)
            }

            fun postPayload(payload: JSONObject): Pair<Int, String> {
                val req = Request.Builder()
                    .url("$supabaseUrl/rest/v1/teachers")
                    .addHeader("apikey", supabaseAnonKey)
                    .addHeader("Authorization", "Bearer $supabaseAnonKey")
                    .addHeader("Prefer", "resolution=merge-duplicates")
                    .post(payload.toString().toRequestBody("application/json".toMediaType()))
                    .build()
                return client.newCall(req).execute().use { resp ->
                    resp.code to resp.body?.string().orEmpty()
                }
            }

            fun patchByEmail(payload: JSONObject): Boolean {
                if (cleanEmail.isBlank()) return false
                val req = Request.Builder()
                    .url("$supabaseUrl/rest/v1/teachers?email=eq.${encodeQueryParam(cleanEmail)}")
                    .addHeader("apikey", supabaseAnonKey)
                    .addHeader("Authorization", "Bearer $supabaseAnonKey")
                    .addHeader("Prefer", "return=representation")
                    .patch(payload.toString().toRequestBody("application/json".toMediaType()))
                    .build()
                return client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        recordError("saveTeacherAccount(patchEmail)", resp.code, resp.body?.string().orEmpty())
                        false
                    } else {
                        val body = resp.body?.string().orEmpty().trim()
                        body.startsWith("[") && body != "[]"
                    }
                }
            }

            var (code, body) = postPayload(fullPayload)
            var saved = code in 200..299
            if (!saved && code == 400) {
                recordError("saveTeacherAccount(full)", code, body)
                val retry = postPayload(corePayload)
                code = retry.first
                body = retry.second
                saved = code in 200..299
            }
            if (!saved && code == 409) {
                saved = patchByEmail(fullPayload) || patchByEmail(corePayload)
            }
            if (!saved) {
                recordError("saveTeacherAccount", code, body)
            }
            saved
        } catch (e: Exception) {
            recordException("saveTeacherAccount", e)
            false
        }
    }

    suspend fun deleteStudentAccount(id: String, email: String = ""): Boolean = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext false
        var deletedAny = false
        val cleanId = id.trim()
        val cleanEmail = email.trim().lowercase()

        if (cleanId.isNotBlank()) {
            try {
                val encodedId = encodeQueryParam(cleanId)
                val req = Request.Builder()
                    .url("$supabaseUrl/rest/v1/students?id=eq.$encodedId")
                    .addHeader("apikey", supabaseAnonKey)
                    .addHeader("Authorization", "Bearer $supabaseAnonKey")
                    .delete()
                    .build()
                client.newCall(req).execute().use { if (it.isSuccessful) deletedAny = true }
            } catch (_: Exception) {}

            try {
                val encodedId = encodeQueryParam(cleanId)
                val progReq = Request.Builder()
                    .url("$supabaseUrl/rest/v1/student_progress?student_id=eq.$encodedId")
                    .addHeader("apikey", supabaseAnonKey)
                    .addHeader("Authorization", "Bearer $supabaseAnonKey")
                    .delete()
                    .build()
                client.newCall(progReq).execute().use { if (it.isSuccessful) deletedAny = true }
            } catch (_: Exception) {}
        }

        if (cleanEmail.isNotBlank()) {
            try {
                val encodedEmail = encodeQueryParam(cleanEmail)
                val req = Request.Builder()
                    .url("$supabaseUrl/rest/v1/students?email=eq.$encodedEmail")
                    .addHeader("apikey", supabaseAnonKey)
                    .addHeader("Authorization", "Bearer $supabaseAnonKey")
                    .delete()
                    .build()
                client.newCall(req).execute().use { if (it.isSuccessful) deletedAny = true }
            } catch (_: Exception) {}

            try {
                val encodedEmail = encodeQueryParam(cleanEmail)
                val progReq = Request.Builder()
                    .url("$supabaseUrl/rest/v1/student_progress?student_id=eq.$encodedEmail")
                    .addHeader("apikey", supabaseAnonKey)
                    .addHeader("Authorization", "Bearer $supabaseAnonKey")
                    .delete()
                    .build()
                client.newCall(progReq).execute().use { if (it.isSuccessful) deletedAny = true }
            } catch (_: Exception) {}
        }

        if (cleanId.isNotBlank()) {
            try {
                deleteStudentExamSubmissions(studentId = cleanId, studentName = "")
            } catch (_: Exception) {}
        }

        deletedAny
    }

    suspend fun deleteTeacherAccount(id: String, email: String = ""): Boolean = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext false
        var deletedAny = false
        val cleanId = id.trim()
        val cleanEmail = email.trim().lowercase()

        if (cleanId.isNotBlank()) {
            try {
                val encodedId = encodeQueryParam(cleanId)
                val request = Request.Builder()
                    .url("$supabaseUrl/rest/v1/teachers?id=eq.$encodedId")
                    .addHeader("apikey", supabaseAnonKey)
                    .addHeader("Authorization", "Bearer $supabaseAnonKey")
                    .delete()
                    .build()
                client.newCall(request).execute().use { if (it.isSuccessful) deletedAny = true }
            } catch (_: Exception) {}
        }

        if (cleanEmail.isNotBlank()) {
            try {
                val encodedEmail = encodeQueryParam(cleanEmail)
                val request = Request.Builder()
                    .url("$supabaseUrl/rest/v1/teachers?email=eq.$encodedEmail")
                    .addHeader("apikey", supabaseAnonKey)
                    .addHeader("Authorization", "Bearer $supabaseAnonKey")
                    .delete()
                    .build()
                client.newCall(request).execute().use { if (it.isSuccessful) deletedAny = true }
            } catch (_: Exception) {}
        }

        deletedAny
    }

    // =========================================================================
    // CLOUD-PERSISTED DELETION TOMBSTONES (Survives App Reinstall & RLS Limits)
    // =========================================================================

    suspend fun saveDeletedEntityTombstones(keys: Collection<String>): Boolean = withContext(Dispatchers.IO) {
        val cleanKeys = keys.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (!isConfigured() || cleanKeys.isEmpty()) return@withContext false

        var allOk = true
        cleanKeys.chunked(40).forEach { chunk ->
            try {
                cleanSyncRowsBatch("DELETED_ENTITY_SYNC", chunk)
                val payload = JSONArray()
                chunk.forEach { key ->
                    payload.put(
                        JSONObject().apply {
                            put("student_id", "DELETED_ENTITY_SYNC")
                            put("target_phrase", key)
                            put("spoken_text", "DELETED")
                            put("feedback", "{\"deleted\":true}")
                            put("pronunciation_score", 0)
                            put("fluency_score", 0)
                            put("grammar_score", 0)
                            put("vocabulary_score", 0)
                            put("overall_score", 0)
                        }
                    )
                }
                val req = Request.Builder()
                    .url("$supabaseUrl/rest/v1/speaking_evaluations")
                    .addHeader("apikey", supabaseAnonKey)
                    .addHeader("Authorization", "Bearer $supabaseAnonKey")
                    .post(payload.toString().toRequestBody("application/json".toMediaType()))
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        allOk = false
                        Log.w("SupabaseService", "saveDeletedEntityTombstones HTTP ${resp.code}")
                    }
                }
            } catch (e: Exception) {
                allOk = false
                Log.w("SupabaseService", "saveDeletedEntityTombstones failed: ${e.message}")
            }
        }
        allOk
    }

    suspend fun fetchDeletedEntityTombstones(prefixFilter: String? = null): Set<String> = withContext(Dispatchers.IO) {
        fetchDeletedTombstoneTimestamps(prefixFilter).keys
    }

    suspend fun fetchDeletedTombstoneTimestamps(prefixFilter: String? = null): Map<String, Long> = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext emptyMap()
        val result = mutableMapOf<String, Long>()
        try {
            val prefixQuery = if (!prefixFilter.isNullOrBlank()) {
                "&target_phrase=like.${encodeQueryParam("${prefixFilter.trim()}*")}"
            } else {
                ""
            }
            val limit = if (!prefixFilter.isNullOrBlank()) 200 else 500
            val req = Request.Builder()
                .url("$supabaseUrl/rest/v1/speaking_evaluations?student_id=eq.DELETED_ENTITY_SYNC$prefixQuery&select=target_phrase,created_at&order=created_at.desc&limit=$limit")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string() ?: ""
                    val arr = JSONArray(body.ifBlank { "[]" })
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val key = obj.optString("target_phrase", "").trim()
                        val ts = parseIsoTimestampMillis(obj.optString("created_at", ""))
                        if (key.isNotBlank()) {
                            val existing = result[key]
                            if (existing == null || ts > existing) {
                                result[key] = ts
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.w("SupabaseService", "fetchDeletedTombstoneTimestamps failed: ${e.message}")
        }
        result
    }

    suspend fun fetchMatchingDeletedTombstones(keys: Collection<String>): Set<String> = withContext(Dispatchers.IO) {
        fetchMatchingDeletedTombstoneTimestamps(keys).keys
    }

    suspend fun fetchMatchingDeletedTombstoneTimestamps(keys: Collection<String>): Map<String, Long> = withContext(Dispatchers.IO) {
        val cleanKeys = keys.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (!isConfigured() || cleanKeys.isEmpty()) return@withContext emptyMap()
        val result = mutableMapOf<String, Long>()
        try {
            val inFilter = buildPostgrestInFilter(cleanKeys)
            val req = Request.Builder()
                .url("$supabaseUrl/rest/v1/speaking_evaluations?student_id=eq.DELETED_ENTITY_SYNC&target_phrase=in.$inFilter&select=target_phrase,created_at&limit=50")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty().ifBlank { "[]" }
                    val arr = JSONArray(body)
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val key = obj.optString("target_phrase", "").trim()
                        val ts = parseIsoTimestampMillis(obj.optString("created_at", ""))
                        if (key.isNotBlank()) {
                            val existing = result[key]
                            if (existing == null || ts > existing) {
                                result[key] = ts
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.w("SupabaseService", "fetchMatchingDeletedTombstoneTimestamps failed: ${e.message}")
        }
        result
    }

    suspend fun removeDeletedEntityTombstones(keys: Collection<String>): Boolean = withContext(Dispatchers.IO) {
        val cleanKeys = keys.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (!isConfigured() || cleanKeys.isEmpty()) return@withContext false
        var ok = true
        cleanKeys.chunked(40).forEach { chunk ->
            if (!cleanSyncRowsBatch("DELETED_ENTITY_SYNC", chunk)) {
                ok = false
            }
        }
        ok
    }

    // =========================================================================
    // ACADEMIC CLASSES SYNC (Zero-migration via speaking_evaluations)
    // =========================================================================

    suspend fun saveAcademicClass(className: String): Boolean = withContext(Dispatchers.IO) {
        val clean = className.trim()
        if (!isConfigured() || clean.isBlank() || clean.equals("All Classes", ignoreCase = true)) {
            return@withContext false
        }
        val key = com.example.util.DeletedEntityKeys.academicClass(clean)
        try {
            cleanSyncRowsBatch("ACADEMIC_CLASS_SYNC", listOf(key))
            val payload = JSONArray().put(
                JSONObject().apply {
                    put("student_id", "ACADEMIC_CLASS_SYNC")
                    put("target_phrase", key)
                    put("spoken_text", clean)
                    put("feedback", JSONObject().put("name", clean).toString())
                    put("pronunciation_score", 0)
                    put("fluency_score", 0)
                    put("grammar_score", 0)
                    put("vocabulary_score", 0)
                    put("overall_score", 0)
                }
            )
            val req = Request.Builder()
                .url("$supabaseUrl/rest/v1/speaking_evaluations")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    Log.w("SupabaseService", "saveAcademicClass HTTP ${resp.code}: ${resp.body?.string()?.take(180)}")
                }
                resp.isSuccessful
            }
        } catch (e: Exception) {
            Log.w("SupabaseService", "saveAcademicClass failed: ${e.message}")
            false
        }
    }

    suspend fun deleteAcademicClass(className: String): Boolean = withContext(Dispatchers.IO) {
        val clean = className.trim()
        if (!isConfigured() || clean.isBlank()) return@withContext false
        cleanSyncRowsBatch("ACADEMIC_CLASS_SYNC", listOf(com.example.util.DeletedEntityKeys.academicClass(clean)))
    }

    suspend fun fetchAcademicClasses(): List<String> = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext emptyList()
        fun parseRows(body: String): List<String> {
            val result = mutableListOf<String>()
            val seenLower = mutableSetOf<String>()
            val arr = JSONArray(body.ifBlank { "[]" })
            for (i in 0 until arr.length()) {
                val row = arr.optJSONObject(i) ?: continue
                val fromFeedback = try {
                    val fb = row.optString("feedback", "")
                    if (fb.isNotBlank()) JSONObject(fb).optString("name", "").trim() else ""
                } catch (_: Exception) {
                    ""
                }
                val name = fromFeedback.ifBlank { row.optString("spoken_text", "").trim() }
                if (name.isNotBlank() && !name.equals("All Classes", ignoreCase = true)) {
                    val norm = name.lowercase(java.util.Locale.US)
                    if (seenLower.add(norm)) {
                        result.add(name)
                    }
                }
            }
            return com.example.data.model.AcademicClasses.sortClasses(result)
        }
        try {
            val orderedReq = Request.Builder()
                .url("$supabaseUrl/rest/v1/speaking_evaluations?student_id=eq.ACADEMIC_CLASS_SYNC&select=target_phrase,spoken_text,feedback&order=created_at.asc&limit=500")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .get()
                .build()
            client.newCall(orderedReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    return@withContext parseRows(resp.body?.string().orEmpty())
                }
            }
            val fallbackReq = Request.Builder()
                .url("$supabaseUrl/rest/v1/speaking_evaluations?student_id=eq.ACADEMIC_CLASS_SYNC&select=target_phrase,spoken_text,feedback&limit=500")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .get()
                .build()
            client.newCall(fallbackReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    return@withContext parseRows(resp.body?.string().orEmpty())
                }
            }
        } catch (e: Exception) {
            Log.w("SupabaseService", "fetchAcademicClasses failed: ${e.message}")
        }
        emptyList()
    }

    suspend fun syncStudentProgress(
        studentId: String,
        xp: Int,
        coins: Int,
        speakingScore: Int,
        completedStages: Int
    ): Boolean = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext false

        try {
            val jsonPayload = JSONObject().apply {
                put("student_id", studentId)
                put("xp_points", xp)
                put("coins", coins)
                put("speaking_score", speakingScore)
                put("completed_stages", completedStages)
                put("last_active", "now()")
            }.toString()

            val request = Request.Builder()
                .url("$supabaseUrl/rest/v1/student_progress?on_conflict=student_id")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .addHeader("Prefer", "resolution=merge-duplicates,return=minimal")
                .post(jsonPayload.toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                response.isSuccessful
            }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun patchStudentXp(
        studentId: String,
        studentEmail: String = "",
        xpPoints: Int,
        coins: Int? = null
    ): Boolean = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext false
        val cleanId = studentId.trim()
        val cleanEmail = studentEmail.trim().lowercase()
        if (cleanId.isBlank() && cleanEmail.isBlank()) return@withContext false
        val baseUrl = cleanRestBaseUrl()
        val safeXp = xpPoints.coerceAtLeast(0)
        val xpAndCoinsPayload = JSONObject().apply {
            put("xp_points", safeXp)
            if (coins != null) put("coins", coins.coerceAtLeast(0))
        }.toString()
        val xpOnlyPayload = JSONObject().apply {
            put("xp_points", safeXp)
        }.toString()

        fun patchByQuery(query: String, payload: String): Boolean {
            return try {
                val req = Request.Builder()
                    .url("$baseUrl/rest/v1/students?$query")
                    .addHeader("apikey", supabaseAnonKey)
                    .addHeader("Authorization", "Bearer $supabaseAnonKey")
                    .addHeader("Prefer", "return=representation")
                    .patch(payload.toRequestBody("application/json".toMediaType()))
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        recordError("patchStudentXp($query)", resp.code, resp.body?.string().orEmpty())
                        false
                    } else {
                        val body = resp.body?.string().orEmpty().trim()
                        body.startsWith("[") && body != "[]"
                    }
                }
            } catch (e: Exception) {
                recordException("patchStudentXp($query)", e)
                false
            }
        }

        // Patch ALL matching id and email rows so duplicate rows never retain stale pre-spend XP
        val queries = buildList {
            if (cleanId.isNotBlank()) add("id=eq.${encodeQueryParam(cleanId)}")
            if (cleanEmail.isNotBlank()) {
                add("email=eq.${encodeQueryParam(cleanEmail)}")
                add("email=ilike.${encodeQueryParam(escapeIlikeLiteral(cleanEmail))}")
            }
        }
        var anyPatched = false
        for (q in queries) {
            val ok = if (coins != null) {
                patchByQuery(q, xpAndCoinsPayload) || patchByQuery(q, xpOnlyPayload)
            } else {
                patchByQuery(q, xpOnlyPayload)
            }
            if (ok) anyPatched = true
        }
        anyPatched
    }

    suspend fun patchStudentProgressXp(
        studentId: String,
        studentEmail: String = "",
        xpPoints: Int,
        coins: Int? = null
    ): Boolean = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext false
        val cleanId = studentId.trim()
        val cleanEmail = studentEmail.trim().lowercase()
        if (cleanId.isBlank() && cleanEmail.isBlank()) return@withContext false
        val baseUrl = cleanRestBaseUrl()
        val safeXp = xpPoints.coerceAtLeast(0)

        fun patchRow(key: String, includeExtras: Boolean): Boolean {
            return try {
                val encKey = encodeQueryParam(key)
                val payload = JSONObject().apply {
                    put("xp_points", safeXp)
                    if (includeExtras) {
                        if (coins != null) put("coins", coins.coerceAtLeast(0))
                        put("last_active", "now()")
                    }
                }.toString()
                val req = Request.Builder()
                    .url("$baseUrl/rest/v1/student_progress?student_id=eq.$encKey")
                    .addHeader("apikey", supabaseAnonKey)
                    .addHeader("Authorization", "Bearer $supabaseAnonKey")
                    .addHeader("Prefer", "return=representation")
                    .patch(payload.toRequestBody("application/json".toMediaType()))
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        recordError("patchStudentProgressXp(patch)", resp.code, resp.body?.string().orEmpty())
                        false
                    } else {
                        val body = resp.body?.string().orEmpty().trim()
                        body.startsWith("[") && body != "[]"
                    }
                }
            } catch (e: Exception) {
                recordException("patchStudentProgressXp(patch)", e)
                false
            }
        }

        fun upsertRow(key: String, includeExtras: Boolean): Boolean {
            return try {
                val payload = JSONObject().apply {
                    put("student_id", key)
                    put("xp_points", safeXp)
                    if (includeExtras) {
                        if (coins != null) put("coins", coins.coerceAtLeast(0))
                        put("last_active", "now()")
                    }
                }.toString()
                val req = Request.Builder()
                    .url("$baseUrl/rest/v1/student_progress?on_conflict=student_id")
                    .addHeader("apikey", supabaseAnonKey)
                    .addHeader("Authorization", "Bearer $supabaseAnonKey")
                    .addHeader("Prefer", "resolution=merge-duplicates,return=minimal")
                    .post(payload.toRequestBody("application/json".toMediaType()))
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        recordError("patchStudentProgressXp(upsert)", resp.code, resp.body?.string().orEmpty())
                        false
                    } else {
                        true
                    }
                }
            } catch (e: Exception) {
                recordException("patchStudentProgressXp(upsert)", e)
                false
            }
        }

        var anySaved = false
        val keys = listOf(cleanId, cleanEmail).filter { it.isNotBlank() }.distinctBy { it.lowercase() }
        for (key in keys) {
            val patched = patchRow(key, includeExtras = true) || patchRow(key, includeExtras = false)
            if (patched) {
                anySaved = true
            }
        }
        // If no existing row was matched (or primary ID row is missing), ensure primary row exists
        val primaryKey = cleanId.ifBlank { cleanEmail }
        if (!anySaved && primaryKey.isNotBlank()) {
            anySaved = upsertRow(primaryKey, includeExtras = true) || upsertRow(primaryKey, includeExtras = false)
        }
        anySaved
    }

    suspend fun fetchStudentXp(
        studentId: String,
        studentEmail: String = ""
    ): Int? = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext null
        val cleanId = studentId.trim()
        val cleanEmail = studentEmail.trim().lowercase()
        if (cleanId.isBlank() && cleanEmail.isBlank()) return@withContext null
        val baseUrl = cleanRestBaseUrl()
        var bestXp: Int? = null

        fun recordXp(xp: Int) {
            bestXp = if (bestXp == null) xp else maxOf(bestXp!!, xp)
        }

        fun querySingleXp(url: String) {
            try {
                val req = Request.Builder()
                    .url(url)
                    .addHeader("apikey", supabaseAnonKey)
                    .addHeader("Authorization", "Bearer $supabaseAnonKey")
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val arr = JSONArray(resp.body?.string().orEmpty().ifBlank { "[]" })
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            if (obj.has("xp_points") && !obj.isNull("xp_points")) {
                                recordXp(obj.optInt("xp_points", 0))
                            }
                        }
                    }
                }
            } catch (_: Exception) {}
        }

        val safeId = cleanId.replace(Regex("[,()]"), "")
        val safeEmail = cleanEmail.replace(Regex("[,()]"), "")
        when {
            safeId.isNotBlank() && safeEmail.isNotBlank() && !safeId.equals(safeEmail, ignoreCase = true) -> {
                val encId = encodeQueryParam(safeId)
                val encEmail = encodeQueryParam(safeEmail)
                // Consolidate into max 2 HTTP calls instead of 4 (cuts XP-check egress in half)
                querySingleXp("$baseUrl/rest/v1/students?or=(id.eq.$encId,email.eq.$encEmail)&select=xp_points&limit=2")
                querySingleXp("$baseUrl/rest/v1/student_progress?or=(student_id.eq.$encId,student_id.eq.$encEmail)&select=xp_points&limit=2")
            }
            safeId.isNotBlank() -> {
                val encId = encodeQueryParam(safeId)
                querySingleXp("$baseUrl/rest/v1/students?id=eq.$encId&select=xp_points&limit=1")
                querySingleXp("$baseUrl/rest/v1/student_progress?student_id=eq.$encId&select=xp_points&limit=1")
            }
            safeEmail.isNotBlank() -> {
                val encEmail = encodeQueryParam(safeEmail)
                querySingleXp("$baseUrl/rest/v1/students?email=eq.$encEmail&select=xp_points&limit=1")
                querySingleXp("$baseUrl/rest/v1/student_progress?student_id=eq.$encEmail&select=xp_points&limit=1")
            }
        }
        bestXp
    }

    // =========================================================================
    // ACADEMIC ASSIGNMENTS SYNC (WITH DUAL-CHANNEL FOR RLS RESILIENCE)
    // =========================================================================

    suspend fun fetchAssignments(): List<Assignment> = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext emptyList()
        val list = mutableListOf<Assignment>()
        val seenIds = mutableSetOf<String>()

        // 1. Primary assignments table
        var primarySucceeded = false
        try {
            val request = Request.Builder()
                .url("$supabaseUrl/rest/v1/assignments?select=id,title,teacher_name,batch,due_date,instructions,max_points&limit=300")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    primarySucceeded = true
                    val body = response.body?.string() ?: ""
                    val jsonArray = JSONArray(body)
                    for (i in 0 until jsonArray.length()) {
                        val obj = jsonArray.getJSONObject(i)
                        val id = obj.optString("id", "")
                        if (id.isNotBlank()) {
                            list.add(
                                Assignment(
                                    id = id,
                                    title = obj.optString("title", "Assignment"),
                                    teacherName = obj.optString("teacher_name", "Faculty Instructor"),
                                    batch = obj.optString("batch", AcademicClasses.DEFAULT_CLASS),
                                    dueDate = obj.optString("due_date", "In 3 Days"),
                                    instructions = obj.optString("instructions", ""),
                                    topicType = "Speaking & Academic",
                                    maxPoints = obj.optInt("max_points", 100),
                                    submissionsCount = 0,
                                    totalAssigned = 25
                                )
                            )
                            seenIds.add(id)
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("SupabaseService", "Error fetching primary assignments: ${e.message}")
        }

        // 2. Fallback channel ONLY if primary table failed or returned empty (avoids 2x egress)
        if (!primarySucceeded || list.isEmpty()) {
            var fallbackSucceeded = false
            try {
                val fbReq = Request.Builder()
                    .url("$supabaseUrl/rest/v1/speaking_evaluations?student_id=eq.ASSIGNMENT_SYNC&select=target_phrase,spoken_text,feedback&limit=300")
                    .addHeader("apikey", supabaseAnonKey)
                    .addHeader("Authorization", "Bearer $supabaseAnonKey")
                    .get()
                    .build()

                client.newCall(fbReq).execute().use { response ->
                    if (response.isSuccessful) {
                        fallbackSucceeded = true
                        val body = response.body?.string() ?: ""
                        val jsonArray = JSONArray(body)
                        for (i in 0 until jsonArray.length()) {
                            val row = jsonArray.getJSONObject(i)
                            val targetId = row.optString("target_phrase", "")
                            val feedback = row.optString("feedback", "")
                            if (targetId.isNotBlank() && targetId !in seenIds) {
                                val obj = try { JSONObject(feedback) } catch (_: Exception) { JSONObject() }
                                list.add(
                                    Assignment(
                                        id = targetId,
                                        title = obj.optString("title", row.optString("spoken_text", "Assignment")),
                                        teacherName = obj.optString("teacher_name", "Faculty Instructor"),
                                        batch = obj.optString("batch", AcademicClasses.DEFAULT_CLASS),
                                        dueDate = obj.optString("due_date", "In 3 Days"),
                                        instructions = obj.optString("instructions", ""),
                                        topicType = "Speaking & Academic",
                                        maxPoints = obj.optInt("max_points", 100),
                                        submissionsCount = 0,
                                        totalAssigned = 25
                                    )
                                )
                                seenIds.add(targetId)
                            }
                        }
                    }
                }
            } catch (_: Exception) {}
            lastAssignmentsFetchComplete = primarySucceeded || fallbackSucceeded
        } else {
            lastAssignmentsFetchComplete = true
        }

        list
    }

    suspend fun saveAssignment(assignment: Assignment): Boolean = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext false
        var savedInPrimary = false

        val jsonPayload = JSONObject().apply {
            put("id", assignment.id)
            put("title", assignment.title.trim())
            put("teacher_name", assignment.teacherName.trim())
            put("batch", assignment.batch.trim())
            put("due_date", assignment.dueDate.trim())
            put("instructions", assignment.instructions.trim())
            put("max_points", assignment.maxPoints)
        }.toString()

        // 1. Try primary assignments table
        try {
            val request = Request.Builder()
                .url("$supabaseUrl/rest/v1/assignments")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .addHeader("Prefer", "resolution=merge-duplicates")
                .post(jsonPayload.toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                savedInPrimary = response.isSuccessful
            }
        } catch (e: Exception) {
            Log.e("SupabaseService", "Primary assignments insert failed: ${e.message}")
        }

        // 2. Always synchronize with the accessible channel (ensures saving even when RLS blocks assignments)
        try {
            cleanSyncRows("ASSIGNMENT_SYNC", assignment.id)

            val evalObj = JSONObject().apply {
                put("student_id", "ASSIGNMENT_SYNC")
                put("target_phrase", assignment.id)
                put("spoken_text", assignment.title)
                put("feedback", jsonPayload)
                put("pronunciation_score", 100)
                put("fluency_score", 100)
                put("grammar_score", 100)
                put("vocabulary_score", 100)
                put("overall_score", assignment.maxPoints)
            }

            val fallbackReq = Request.Builder()
                .url("$supabaseUrl/rest/v1/speaking_evaluations")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .post(evalObj.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(fallbackReq).execute().use { response ->
                if (response.isSuccessful) return@withContext true
            }
        } catch (_: Exception) {}

        savedInPrimary
    }

    suspend fun deleteAssignment(assignmentId: String): Boolean = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext false
        var success = false

        try {
            val encodedId = encodeQueryParam(assignmentId)
            val req = Request.Builder()
                .url("$supabaseUrl/rest/v1/assignments?id=eq.$encodedId")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .delete()
                .build()
            client.newCall(req).execute().use { if (it.isSuccessful) success = true }
        } catch (_: Exception) {}

        try {
            cleanSyncRows("ASSIGNMENT_SYNC", assignmentId)
            success = true
        } catch (_: Exception) {}

        success
    }

    // =========================================================================
    // VOCABULARY WORDS SYNC (ENGLISH & ASSAMESE)
    // =========================================================================

    private fun toVocabularyWordJson(word: VocabularyWord): JSONObject {
        return JSONObject().apply {
            put("id", word.id)
            put("word", word.word)
            put("phonetic", word.phonetic)
            put("part_of_speech", word.partOfSpeech)
            put("meaning", word.meaning)
            put("example_sentence", word.exampleSentence)
            put("category", word.category)
            put("is_favorite", word.isFavorite)
            put("is_mastered", word.isMastered)
            put("assamese_meaning", word.assameseMeaning)
            put("assamese_transliteration", word.assameseTransliteration)
            put("syllables", word.syllables)
            put("coaching_tip", word.coachingTip)
            put("added_by_teacher", word.addedByTeacher)
        }
    }

    private fun toVocabSyncChannelJson(word: VocabularyWord): JSONObject {
        val obj = toVocabularyWordJson(word)
        return JSONObject().apply {
            put("student_id", "VOCABULARY_SYNC")
            put("target_phrase", word.id)
            put("spoken_text", word.word)
            put("feedback", obj.toString())
            put("pronunciation_score", 100)
            put("fluency_score", 100)
            put("grammar_score", 100)
            put("vocabulary_score", 100)
            put("overall_score", 100)
        }
    }

    suspend fun fetchVocabularyWords(): List<VocabularyWord> = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext emptyList()
        val list = mutableListOf<VocabularyWord>()
        val seenIds = mutableSetOf<String>()
        val seenWords = mutableSetOf<String>()
        val pageSize = 1000
        val maxPages = 5

        // 1. Primary vocabulary_words table (paginated to support >1000 uploaded words)
        var primarySucceeded = false
        try {
            for (page in 0 until maxPages) {
                val start = page * pageSize
                val end = start + pageSize - 1
                val request = Request.Builder()
                    .url("$supabaseUrl/rest/v1/vocabulary_words?select=id,word,phonetic,part_of_speech,meaning,example_sentence,category,is_favorite,is_mastered,assamese_meaning,assamese_transliteration,syllables,coaching_tip,added_by_teacher&order=id.asc")
                    .addHeader("apikey", supabaseAnonKey)
                    .addHeader("Authorization", "Bearer $supabaseAnonKey")
                    .addHeader("Range-Unit", "items")
                    .addHeader("Range", "$start-$end")
                    .get()
                    .build()

                var pageCount = 0
                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        primarySucceeded = true
                        val body = response.body?.string() ?: ""
                        if (body.trim().startsWith("[")) {
                            val jsonArray = JSONArray(body)
                            pageCount = jsonArray.length()
                            for (i in 0 until jsonArray.length()) {
                                val obj = jsonArray.getJSONObject(i)
                                val id = obj.optString("id", "")
                                val w = obj.optString("word", "").trim()
                                if (id.isNotBlank() && w.isNotBlank() && id !in seenIds && w.lowercase() !in seenWords) {
                                    list.add(
                                        VocabularyWord(
                                            id = id,
                                            word = w,
                                            phonetic = obj.optString("phonetic", ""),
                                            partOfSpeech = obj.optString("part_of_speech", "noun"),
                                            meaning = obj.optString("meaning", ""),
                                            exampleSentence = obj.optString("example_sentence", ""),
                                            category = obj.optString("category", "General"),
                                            isFavorite = obj.optBoolean("is_favorite", false),
                                            isMastered = obj.optBoolean("is_mastered", false),
                                            assameseMeaning = obj.optString("assamese_meaning", ""),
                                            assameseTransliteration = obj.optString("assamese_transliteration", ""),
                                            syllables = obj.optString("syllables", ""),
                                            coachingTip = obj.optString("coaching_tip", ""),
                                            addedByTeacher = obj.optString("added_by_teacher", "Faculty Instructor")
                                        )
                                    )
                                    seenIds.add(id)
                                    seenWords.add(w.lowercase())
                                }
                            }
                        }
                    } else if (response.code == 416) {
                        primarySucceeded = true
                        pageCount = 0
                    }
                }
                if (pageCount < pageSize) break
            }
        } catch (e: Exception) {
            Log.e("SupabaseService", "Primary vocabulary_words fetch notice: ${e.message}")
        }

        // 2. Fallback channel ONLY if primary failed or returned empty (prevents 2x huge vocab egress!)
        if (primarySucceeded && list.isNotEmpty()) {
            lastVocabFetchComplete = true
            return@withContext list
        }
        var fallbackSucceeded = false
        try {
            for (page in 0 until maxPages) {
                val start = page * pageSize
                val end = start + pageSize - 1
                val fbReq = Request.Builder()
                    .url("$supabaseUrl/rest/v1/speaking_evaluations?student_id=eq.VOCABULARY_SYNC&select=target_phrase,feedback")
                    .addHeader("apikey", supabaseAnonKey)
                    .addHeader("Authorization", "Bearer $supabaseAnonKey")
                    .addHeader("Range-Unit", "items")
                    .addHeader("Range", "$start-$end")
                    .get()
                    .build()

                var pageCount = 0
                client.newCall(fbReq).execute().use { response ->
                    if (response.isSuccessful) {
                        fallbackSucceeded = true
                        val body = response.body?.string() ?: ""
                        if (body.trim().startsWith("[")) {
                            val jsonArray = JSONArray(body)
                            pageCount = jsonArray.length()
                            for (i in 0 until jsonArray.length()) {
                                val row = jsonArray.getJSONObject(i)
                                val targetId = row.optString("target_phrase", "")
                                val feedback = row.optString("feedback", "")
                                if (feedback.isNotBlank()) {
                                    try {
                                        val obj = JSONObject(feedback)
                                        val id = obj.optString("id", targetId)
                                        val w = obj.optString("word", row.optString("spoken_text", "")).trim()
                                        if (id.isNotBlank() && w.isNotBlank() && id !in seenIds && w.lowercase() !in seenWords) {
                                            list.add(
                                                VocabularyWord(
                                                    id = id,
                                                    word = w,
                                                    phonetic = obj.optString("phonetic", ""),
                                                    partOfSpeech = obj.optString("part_of_speech", "noun"),
                                                    meaning = obj.optString("meaning", ""),
                                                    exampleSentence = obj.optString("example_sentence", ""),
                                                    category = obj.optString("category", "General"),
                                                    isFavorite = obj.optBoolean("is_favorite", false),
                                                    isMastered = obj.optBoolean("is_mastered", false),
                                                    assameseMeaning = obj.optString("assamese_meaning", ""),
                                                    assameseTransliteration = obj.optString("assamese_transliteration", ""),
                                                    syllables = obj.optString("syllables", ""),
                                                    coachingTip = obj.optString("coaching_tip", ""),
                                                    addedByTeacher = obj.optString("added_by_teacher", "Faculty Instructor")
                                                )
                                            )
                                            seenIds.add(id)
                                            seenWords.add(w.lowercase())
                                        }
                                    } catch (_: Exception) {}
                                }
                            }
                        }
                    } else if (response.code == 416) {
                        pageCount = 0
                    }
                }
                if (pageCount < pageSize) break
            }
        } catch (_: Exception) {}

        lastVocabFetchComplete = primarySucceeded || fallbackSucceeded
        list
    }

    suspend fun saveVocabularyWordsBatch(
        words: List<VocabularyWord>,
        chunkSize: Int = 40
    ): SupabaseBatchSyncResult = withContext(Dispatchers.IO) {
        if (words.isEmpty()) {
            return@withContext SupabaseBatchSyncResult(totalCount = 0, savedCount = 0)
        }
        val deduplicated = LinkedHashMap<String, VocabularyWord>()
        words.forEach { w ->
            if (w.id.isNotBlank() && w.word.isNotBlank()) {
                deduplicated[w.id] = w
            }
        }
        val uniqueItems = deduplicated.values.toList()
        if (!isConfigured()) {
            return@withContext SupabaseBatchSyncResult(
                totalCount = uniqueItems.size,
                savedCount = 0,
                failedIds = uniqueItems.map { it.id }.toSet(),
                errorSummary = "Supabase database is not configured."
            )
        }

        val savedIds = mutableSetOf<String>()
        val failedIds = mutableSetOf<String>()
        var lastError: String? = null
        val safeChunkSize = chunkSize.coerceIn(1, 50)

        uniqueItems.chunked(safeChunkSize).forEach { chunk ->
            var chunkPrimarySaved = false
            var chunkFallbackSaved = false

            // 1. Batch upsert into primary vocabulary_words table
            val primaryArr = JSONArray().apply {
                chunk.forEach { put(toVocabularyWordJson(it)) }
            }
            for (attempt in 0..1) {
                try {
                    val postReq = Request.Builder()
                        .url("$supabaseUrl/rest/v1/vocabulary_words")
                        .addHeader("apikey", supabaseAnonKey)
                        .addHeader("Authorization", "Bearer $supabaseAnonKey")
                        .addHeader("Prefer", "resolution=merge-duplicates,return=minimal")
                        .post(primaryArr.toString().toRequestBody("application/json".toMediaType()))
                        .build()

                    var retryable = false
                    client.newCall(postReq).execute().use { resp ->
                        if (resp.isSuccessful) {
                            chunkPrimarySaved = true
                        } else {
                            val snippet = resp.body?.string()?.take(180)?.trim().orEmpty()
                            lastError = "vocabulary_words batch HTTP ${resp.code}" + if (snippet.isNotBlank()) " ($snippet)" else ""
                            Log.w("SupabaseService", "saveVocabularyWordsBatch primary failed: $lastError")
                            retryable = resp.code == 429 || resp.code >= 500
                        }
                    }
                    if (chunkPrimarySaved || !retryable || attempt == 1) break
                } catch (e: Exception) {
                    lastError = e.message ?: e.javaClass.simpleName
                    Log.w("SupabaseService", "saveVocabularyWordsBatch primary exception: $lastError")
                    if (attempt == 1) break
                }
                try { Thread.sleep(250L) } catch (_: InterruptedException) {}
            }

            // 2. Also batch sync into speaking_evaluations (VOCABULARY_SYNC channel)
            val chunkIds = chunk.map { it.id }
            val fallbackArr = JSONArray().apply {
                chunk.forEach { put(toVocabSyncChannelJson(it)) }
            }
            for (attempt in 0..1) {
                try {
                    cleanSyncRowsBatch("VOCABULARY_SYNC", chunkIds)
                    val fallbackReq = Request.Builder()
                        .url("$supabaseUrl/rest/v1/speaking_evaluations")
                        .addHeader("apikey", supabaseAnonKey)
                        .addHeader("Authorization", "Bearer $supabaseAnonKey")
                        .post(fallbackArr.toString().toRequestBody("application/json".toMediaType()))
                        .build()

                    var retryable = false
                    client.newCall(fallbackReq).execute().use { resp ->
                        if (resp.isSuccessful) {
                            chunkFallbackSaved = true
                        } else {
                            val snippet = resp.body?.string()?.take(180)?.trim().orEmpty()
                            lastError = "VOCABULARY_SYNC batch HTTP ${resp.code}" + if (snippet.isNotBlank()) " ($snippet)" else ""
                            Log.w("SupabaseService", "saveVocabularyWordsBatch fallback failed: $lastError")
                            retryable = resp.code == 429 || resp.code >= 500
                        }
                    }
                    if (chunkFallbackSaved || !retryable || attempt == 1) break
                } catch (e: Exception) {
                    lastError = e.message ?: e.javaClass.simpleName
                    Log.w("SupabaseService", "saveVocabularyWordsBatch fallback exception: $lastError")
                    if (attempt == 1) break
                }
                try { Thread.sleep(250L) } catch (_: InterruptedException) {}
            }

            if (chunkPrimarySaved || chunkFallbackSaved) {
                chunkIds.forEach { savedIds.add(it) }
            } else {
                // Fall back to single-row upserts so 1 problematic row doesn't drop the whole batch
                chunk.forEach { item ->
                    if (saveVocabularyWord(item)) {
                        savedIds.add(item.id)
                    } else {
                        failedIds.add(item.id)
                    }
                }
            }
        }

        SupabaseBatchSyncResult(
            totalCount = uniqueItems.size,
            savedCount = savedIds.size,
            failedIds = failedIds,
            errorSummary = if (failedIds.isEmpty()) null else lastError
        )
    }

    suspend fun saveVocabularyWord(word: VocabularyWord): Boolean = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext false
        var savedInPrimary = false

        val obj = toVocabularyWordJson(word)

        // 1. Try primary vocabulary_words table
        val encodedWordId = try { java.net.URLEncoder.encode(word.id, "UTF-8") } catch (_: Exception) { word.id }
        try {
            val patchReq = Request.Builder()
                .url("$supabaseUrl/rest/v1/vocabulary_words?id=eq.$encodedWordId")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .addHeader("Prefer", "return=representation")
                .patch(obj.toString().toRequestBody("application/json".toMediaType()))
                .build()

            var patched = false
            client.newCall(patchReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string() ?: ""
                    if (body.trim().startsWith("[") && body.trim() != "[]") {
                        patched = true
                        savedInPrimary = true
                    }
                }
            }

            if (!patched) {
                val request = Request.Builder()
                    .url("$supabaseUrl/rest/v1/vocabulary_words")
                    .addHeader("apikey", supabaseAnonKey)
                    .addHeader("Authorization", "Bearer $supabaseAnonKey")
                    .addHeader("Prefer", "resolution=merge-duplicates")
                    .post(obj.toString().toRequestBody("application/json".toMediaType()))
                    .build()

                client.newCall(request).execute().use { response ->
                    savedInPrimary = response.isSuccessful
                }
            }
        } catch (_: Exception) {}

        // 2. Always sync to speaking_evaluations (universal persistent channel in Supabase)
        try {
            val patchPayload = JSONObject().apply {
                put("spoken_text", word.word)
                put("feedback", obj.toString())
                put("overall_score", 100)
            }

            val patchReq = Request.Builder()
                .url("$supabaseUrl/rest/v1/speaking_evaluations?student_id=eq.VOCABULARY_SYNC&target_phrase=eq.$encodedWordId")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .addHeader("Prefer", "return=representation")
                .patch(patchPayload.toString().toRequestBody("application/json".toMediaType()))
                .build()

            var patched = false
            client.newCall(patchReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string() ?: ""
                    if (body.trim().startsWith("[") && body.trim() != "[]") {
                        patched = true
                    }
                }
            }

            if (!patched) {
                cleanSyncRows("VOCABULARY_SYNC", word.id)

                val evalObj = toVocabSyncChannelJson(word)

                val fallbackReq = Request.Builder()
                    .url("$supabaseUrl/rest/v1/speaking_evaluations")
                    .addHeader("apikey", supabaseAnonKey)
                    .addHeader("Authorization", "Bearer $supabaseAnonKey")
                    .post(evalObj.toString().toRequestBody("application/json".toMediaType()))
                    .build()

                client.newCall(fallbackReq).execute().use { response ->
                    if (response.isSuccessful) return@withContext true
                }
            } else {
                return@withContext true
            }
        } catch (_: Exception) {}

        savedInPrimary
    }

    suspend fun deleteVocabularyWord(wordId: String): Boolean = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext false
        var success = false
        val encodedWordId = try { java.net.URLEncoder.encode(wordId, "UTF-8") } catch (_: Exception) { wordId }

        // 1. Delete from primary
        try {
            val request = Request.Builder()
                .url("$supabaseUrl/rest/v1/vocabulary_words?id=eq.$encodedWordId")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .delete()
                .build()

            client.newCall(request).execute().use {
                if (it.isSuccessful) success = true
            }
        } catch (_: Exception) {}

        // 2. Delete from sync channel
        try {
            cleanSyncRows("VOCABULARY_SYNC", wordId)
            success = true
        } catch (_: Exception) {}

        success
    }

    // =========================================================================
    // GAME CHALLENGES SYNC (SENTENCE BUILDER, WORD MATCH, MISSING LETTERS, ETC.)
    // =========================================================================

    private fun toPrimaryGameChallengeJson(challenge: SupabaseGameChallenge): JSONObject {
        val optArr = JSONArray()
        challenge.options.forEach { optArr.put(it) }
        return JSONObject().apply {
            put("id", challenge.id)
            put("type", challenge.type)
            put("title_or_word", challenge.titleOrWord)
            put("hint_or_meaning", challenge.hintOrMeaning)
            put("category", challenge.category.ifBlank { "General" })
            put("options", optArr)
            put("correct_index", challenge.correctIndex)
            put("extra_data", challenge.extraData)
            put("created_by", challenge.createdBy.ifBlank { "Faculty" })
        }
    }

    private fun toSyncChannelGameChallengeJson(challenge: SupabaseGameChallenge): JSONObject {
        val optArr = JSONArray()
        challenge.options.forEach { optArr.put(it) }
        val jsonPayload = JSONObject().apply {
            put("id", challenge.id)
            put("type", challenge.type)
            put("titleOrWord", challenge.titleOrWord)
            put("title_or_word", challenge.titleOrWord)
            put("hintOrMeaning", challenge.hintOrMeaning)
            put("hint_or_meaning", challenge.hintOrMeaning)
            put("category", challenge.category.ifBlank { "General" })
            put("options", optArr)
            put("correctIndex", challenge.correctIndex)
            put("correct_index", challenge.correctIndex)
            put("extraData", challenge.extraData)
            put("extra_data", challenge.extraData)
            put("createdBy", challenge.createdBy.ifBlank { "Faculty" })
            put("created_by", challenge.createdBy.ifBlank { "Faculty" })
        }
        return JSONObject().apply {
            put("student_id", "CHALLENGE_SYNC")
            put("target_phrase", challenge.id)
            put("spoken_text", challenge.type)
            put("feedback", jsonPayload.toString())
            put("pronunciation_score", 100)
            put("fluency_score", 100)
            put("grammar_score", 100)
            put("vocabulary_score", 100)
            put("overall_score", challenge.correctIndex)
        }
    }

    suspend fun fetchGameChallenges(
        fetchPrimary: Boolean = true,
        fetchFallbackFull: Boolean = false,
        fallbackSinceIso: String? = null
    ): List<SupabaseGameChallenge> = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            lastChallengesFetchComplete = false
            lastChallengesPrimarySucceeded = false
            lastChallengesFallbackSucceeded = false
            return@withContext emptyList()
        }
        val baseUrl = cleanRestBaseUrl()
        val byId = LinkedHashMap<String, SupabaseGameChallenge>()
        val pageSize = 1000
        var primarySucceeded = false
        var fallbackSucceeded = false
        var maxFallbackCreatedAt: String? = null
        var maxFallbackMillis = 0L

        // 1. Fetch from dedicated game_challenges table with pagination when requested
        if (fetchPrimary) {
            try {
                var offset = 0
                var useOrder = true
                while (true) {
                    val orderParam = if (useOrder) "&order=id.asc" else ""
                    val request = Request.Builder()
                        .url("$baseUrl/rest/v1/game_challenges?select=id,type,title_or_word,hint_or_meaning,category,options,correct_index,extra_data,created_by$orderParam&limit=$pageSize&offset=$offset")
                        .addHeader("apikey", supabaseAnonKey)
                        .addHeader("Authorization", "Bearer $supabaseAnonKey")
                        .get()
                        .build()

                    var fetchedPageCount = 0
                    var shouldRetryWithoutOrder = false
                    client.newCall(request).execute().use { response ->
                        if (response.isSuccessful) {
                            primarySucceeded = true
                            val body = response.body?.string() ?: "[]"
                            val jsonArray = JSONArray(body)
                            fetchedPageCount = jsonArray.length()
                            for (i in 0 until jsonArray.length()) {
                                val obj = jsonArray.getJSONObject(i)
                                val id = obj.optString("id", "").trim()
                                if (id.isNotBlank()) {
                                    val optArray = obj.optJSONArray("options")
                                    val options = mutableListOf<String>()
                                    if (optArray != null) {
                                        for (j in 0 until optArray.length()) options.add(optArray.getString(j))
                                    }
                                    byId[id] = SupabaseGameChallenge(
                                        id = id,
                                        type = obj.optString("type", "SENTENCE_BUILDER"),
                                        titleOrWord = obj.optString("title_or_word", obj.optString("titleOrWord", "")),
                                        hintOrMeaning = obj.optString("hint_or_meaning", obj.optString("hintOrMeaning", "")),
                                        category = obj.optString("category", "General"),
                                        options = options,
                                        correctIndex = if (obj.has("correct_index")) obj.optInt("correct_index", 0) else obj.optInt("correctIndex", 0),
                                        extraData = obj.optString("extra_data", obj.optString("extraData", "")),
                                        createdBy = obj.optString("created_by", obj.optString("createdBy", "Faculty"))
                                    )
                                }
                            }
                        } else if (response.code == 400 && useOrder && offset == 0) {
                            shouldRetryWithoutOrder = true
                        } else {
                            Log.w("SupabaseService", "fetchGameChallenges primary HTTP ${response.code}")
                        }
                    }
                    if (shouldRetryWithoutOrder) {
                        useOrder = false
                        continue
                    }
                    if (fetchedPageCount < pageSize) break
                    offset += pageSize
                }
            } catch (e: Exception) {
                Log.w("SupabaseService", "fetchGameChallenges primary error: ${e.message}")
            }
        }

        // 2. Fetch CHALLENGE_SYNC fallback/mirror channel when primary failed/empty OR caller requested delta/full sync.
        // Rows are ordered ascending by created_at so the newest edit/entry overwrites older duplicates or stale primary rows.
        val needFallback = !fetchPrimary ||
            !primarySucceeded ||
            byId.isEmpty() ||
            fetchFallbackFull ||
            !fallbackSinceIso.isNullOrBlank()

        if (needFallback) {
            val useDeltaInitially = !fetchFallbackFull &&
                primarySucceeded &&
                byId.isNotEmpty() &&
                !fallbackSinceIso.isNullOrBlank()
            val canUseDeltaOnly = !fetchPrimary && !fetchFallbackFull && !fallbackSinceIso.isNullOrBlank()
            var activeSinceIso: String? = if (useDeltaInitially || canUseDeltaOnly) fallbackSinceIso else null
            var includeCreatedAt = true
            var orderMode = 0 // 0 = created_at.asc, 1 = id.asc, 2 = none

            try {
                var offset = 0
                while (true) {
                    val selectCols = if (includeCreatedAt) {
                        "target_phrase,spoken_text,feedback,overall_score,created_at"
                    } else {
                        "target_phrase,spoken_text,feedback,overall_score"
                    }
                    val sinceFilter = if (includeCreatedAt && !activeSinceIso.isNullOrBlank()) {
                        "&created_at=gt.${encodeQueryParam(activeSinceIso)}"
                    } else {
                        ""
                    }
                    val orderParam = when (orderMode) {
                        0 -> if (includeCreatedAt) "&order=created_at.asc" else "&order=id.asc"
                        1 -> "&order=id.asc"
                        else -> ""
                    }
                    val fallbackReq = Request.Builder()
                        .url("$baseUrl/rest/v1/speaking_evaluations?student_id=eq.CHALLENGE_SYNC&select=$selectCols$sinceFilter$orderParam&limit=$pageSize&offset=$offset")
                        .addHeader("apikey", supabaseAnonKey)
                        .addHeader("Authorization", "Bearer $supabaseAnonKey")
                        .get()
                        .build()

                    var fetchedPageCount = 0
                    var retryRequest = false
                    client.newCall(fallbackReq).execute().use { response ->
                        if (response.isSuccessful) {
                            fallbackSucceeded = true
                            val body = response.body?.string() ?: "[]"
                            val jsonArray = JSONArray(body)
                            fetchedPageCount = jsonArray.length()
                            for (i in 0 until jsonArray.length()) {
                                val row = jsonArray.getJSONObject(i)
                                val rowCreatedAt = row.optString("created_at", "").trim()
                                if (rowCreatedAt.isNotBlank()) {
                                    val rowMillis = parseIsoTimestampMillis(rowCreatedAt)
                                    if (rowMillis > 0L) {
                                        if (rowMillis >= maxFallbackMillis) {
                                            maxFallbackMillis = rowMillis
                                            maxFallbackCreatedAt = rowCreatedAt
                                        }
                                    } else if (maxFallbackCreatedAt == null || rowCreatedAt > maxFallbackCreatedAt!!) {
                                        maxFallbackCreatedAt = rowCreatedAt
                                    }
                                }
                                val feedback = row.optString("feedback", "")
                                val targetId = row.optString("target_phrase", "").trim()
                                if (feedback.isNotBlank()) {
                                    try {
                                        val obj = JSONObject(feedback)
                                        val id = obj.optString("id", targetId).trim()
                                        if (id.isNotBlank()) {
                                            val optArr = obj.optJSONArray("options")
                                            val options = mutableListOf<String>()
                                            if (optArr != null) {
                                                for (j in 0 until optArr.length()) options.add(optArr.getString(j))
                                            }
                                            byId[id] = SupabaseGameChallenge(
                                                id = id,
                                                type = obj.optString("type", row.optString("spoken_text", "SENTENCE_BUILDER")),
                                                titleOrWord = obj.optString("titleOrWord", obj.optString("title_or_word", obj.optString("targetSentence", obj.optString("word", obj.optString("fullWord", ""))))),
                                                hintOrMeaning = obj.optString("hintOrMeaning", obj.optString("hint_or_meaning", obj.optString("hint", obj.optString("meaning", obj.optString("definition", ""))))),
                                                category = obj.optString("category", "General"),
                                                options = options,
                                                correctIndex = if (obj.has("correctIndex")) obj.optInt("correctIndex", 0) else if (obj.has("correct_index")) obj.optInt("correct_index", 0) else row.optInt("overall_score", 0),
                                                extraData = obj.optString("extraData", obj.optString("extra_data", obj.optString("assameseTranslation", obj.optString("missingIndices", "")))),
                                                createdBy = obj.optString("createdBy", obj.optString("created_by", "Faculty"))
                                            )
                                        }
                                    } catch (_: Exception) {}
                                }
                            }
                        } else if (response.code == 400 && offset == 0) {
                            if (activeSinceIso != null) {
                                // Retry without created_at filter if format/column rejected
                                activeSinceIso = null
                                orderMode = 1
                                retryRequest = true
                            } else if (includeCreatedAt) {
                                includeCreatedAt = false
                                orderMode = 1
                                retryRequest = true
                            } else if (orderMode < 2) {
                                orderMode = 2
                                retryRequest = true
                            } else {
                                Log.w("SupabaseService", "fetchGameChallenges fallback HTTP ${response.code}")
                            }
                        } else {
                            Log.w("SupabaseService", "fetchGameChallenges fallback HTTP ${response.code}")
                        }
                    }
                    if (retryRequest) continue
                    if (fetchedPageCount < pageSize) break
                    offset += pageSize
                }
            } catch (e: Exception) {
                Log.w("SupabaseService", "fetchGameChallenges fallback error: ${e.message}")
            }
        }

        lastChallengesPrimarySucceeded = primarySucceeded
        lastChallengesFallbackSucceeded = fallbackSucceeded
        lastChallengesFallbackMaxCreatedAt = maxFallbackCreatedAt
        lastChallengesFetchComplete = when {
            !fetchPrimary -> fallbackSucceeded
            fetchFallbackFull -> primarySucceeded || fallbackSucceeded
            else -> primarySucceeded || fallbackSucceeded
        }
        byId.values.toList()
    }

    private data class SingleChallengeSaveOutcome(
        val primarySaved: Boolean,
        val fallbackSaved: Boolean,
        val primaryError: String? = null,
        val fallbackError: String? = null
    ) {
        val anySaved: Boolean get() = primarySaved || fallbackSaved
        val primaryOrFallbackError: String? get() = primaryError ?: fallbackError
    }

    private fun saveSingleGameChallengeInternal(challenge: SupabaseGameChallenge): SingleChallengeSaveOutcome {
        val baseUrl = cleanRestBaseUrl()
        var savedInPrimary = false
        var savedInFallback = false
        var primaryError: String? = null
        var fallbackError: String? = null
        val encodedId = encodeQueryParam(challenge.id)

        // 1. Primary game_challenges upsert (merge-duplicates with on_conflict=id, PATCH fallback if needed)
        val primaryObj = toPrimaryGameChallengeJson(challenge)
        for (attempt in 0..1) {
            try {
                val postUrl = if (attempt == 0) {
                    "$baseUrl/rest/v1/game_challenges?on_conflict=id"
                } else {
                    "$baseUrl/rest/v1/game_challenges"
                }
                val postReq = Request.Builder()
                    .url(postUrl)
                    .addHeader("apikey", supabaseAnonKey)
                    .addHeader("Authorization", "Bearer $supabaseAnonKey")
                    .addHeader("Prefer", "resolution=merge-duplicates,return=minimal")
                    .post(primaryObj.toString().toRequestBody("application/json".toMediaType()))
                    .build()

                var retryable = false
                client.newCall(postReq).execute().use { resp ->
                    if (resp.isSuccessful) {
                        savedInPrimary = true
                        primaryError = null
                    } else {
                        val snippet = resp.body?.string()?.take(180)?.trim().orEmpty()
                        primaryError = "game_challenges HTTP ${resp.code}" + if (snippet.isNotBlank()) " ($snippet)" else ""
                        Log.w("SupabaseService", "saveGameChallenge primary failed [${challenge.id}]: $primaryError")
                        retryable = resp.code == 400 || resp.code == 429 || resp.code >= 500
                    }
                }
                if (savedInPrimary) break

                // Fallback PATCH in case table lacks ON CONFLICT / primary constraint behavior
                if (attempt == 0) {
                    val patchReq = Request.Builder()
                        .url("$baseUrl/rest/v1/game_challenges?id=eq.$encodedId")
                        .addHeader("apikey", supabaseAnonKey)
                        .addHeader("Authorization", "Bearer $supabaseAnonKey")
                        .addHeader("Prefer", "return=representation")
                        .patch(primaryObj.toString().toRequestBody("application/json".toMediaType()))
                        .build()
                    client.newCall(patchReq).execute().use { patchResp ->
                        if (patchResp.isSuccessful) {
                            val body = patchResp.body?.string()?.trim().orEmpty()
                            if (body.startsWith("[") && body != "[]") {
                                savedInPrimary = true
                                primaryError = null
                            }
                        }
                    }
                }
                if (savedInPrimary || !retryable || attempt == 1) break
            } catch (e: Exception) {
                primaryError = e.message ?: e.javaClass.simpleName
                Log.w("SupabaseService", "saveGameChallenge primary exception [${challenge.id}]: $primaryError")
                if (attempt == 1) break
            }
            try { Thread.sleep(200L) } catch (_: InterruptedException) {}
        }

        // 2. Always synchronize with the fallback/mirror channel in speaking_evaluations
        val evalObj = toSyncChannelGameChallengeJson(challenge)
        val patchPayload = JSONObject().apply {
            put("spoken_text", challenge.type)
            put("feedback", evalObj.optString("feedback"))
            put("overall_score", challenge.correctIndex)
            put("created_at", currentIsoUtcTimestamp())
        }
        val patchPayloadNoTs = JSONObject().apply {
            put("spoken_text", challenge.type)
            put("feedback", evalObj.optString("feedback"))
            put("overall_score", challenge.correctIndex)
        }
        for (attempt in 0..1) {
            try {
                val activePatch = if (attempt == 0) patchPayload else patchPayloadNoTs
                val patchReq = Request.Builder()
                    .url("$baseUrl/rest/v1/speaking_evaluations?student_id=eq.CHALLENGE_SYNC&target_phrase=eq.$encodedId")
                    .addHeader("apikey", supabaseAnonKey)
                    .addHeader("Authorization", "Bearer $supabaseAnonKey")
                    .addHeader("Prefer", "return=representation")
                    .patch(activePatch.toString().toRequestBody("application/json".toMediaType()))
                    .build()

                var patched = false
                var retryPatchWithoutTs = false
                client.newCall(patchReq).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val body = resp.body?.string()?.trim().orEmpty()
                        if (body.startsWith("[") && body != "[]") {
                            patched = true
                            savedInFallback = true
                            fallbackError = null
                        }
                    } else if (resp.code == 400 && attempt == 0) {
                        retryPatchWithoutTs = true
                    }
                }
                if (retryPatchWithoutTs) continue

                if (!patched) {
                    cleanSyncRows("CHALLENGE_SYNC", challenge.id)
                    val fallbackReq = Request.Builder()
                        .url("$baseUrl/rest/v1/speaking_evaluations")
                        .addHeader("apikey", supabaseAnonKey)
                        .addHeader("Authorization", "Bearer $supabaseAnonKey")
                        .post(evalObj.toString().toRequestBody("application/json".toMediaType()))
                        .build()

                    var retryable = false
                    client.newCall(fallbackReq).execute().use { response ->
                        if (response.isSuccessful) {
                            savedInFallback = true
                            fallbackError = null
                        } else {
                            val snippet = response.body?.string()?.take(180)?.trim().orEmpty()
                            fallbackError = "CHALLENGE_SYNC HTTP ${response.code}" + if (snippet.isNotBlank()) " ($snippet)" else ""
                            Log.w("SupabaseService", "saveGameChallenge fallback failed [${challenge.id}]: $fallbackError")
                            retryable = response.code == 429 || response.code >= 500
                        }
                    }
                    if (savedInFallback || !retryable || attempt == 1) break
                } else {
                    break
                }
            } catch (e: Exception) {
                fallbackError = e.message ?: e.javaClass.simpleName
                Log.w("SupabaseService", "saveGameChallenge fallback exception [${challenge.id}]: $fallbackError")
                if (attempt == 1) break
            }
            try { Thread.sleep(200L) } catch (_: InterruptedException) {}
        }

        return SingleChallengeSaveOutcome(
            primarySaved = savedInPrimary,
            fallbackSaved = savedInFallback,
            primaryError = primaryError,
            fallbackError = fallbackError
        )
    }

    suspend fun saveGameChallenge(challenge: SupabaseGameChallenge): Boolean = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext false
        saveSingleGameChallengeInternal(challenge).anySaved
    }

    suspend fun saveGameChallengesBatch(
        challenges: List<SupabaseGameChallenge>,
        chunkSize: Int = 40
    ): SupabaseBatchSyncResult = withContext(Dispatchers.IO) {
        if (challenges.isEmpty()) {
            return@withContext SupabaseBatchSyncResult(totalCount = 0, savedCount = 0)
        }
        val deduplicated = LinkedHashMap<String, SupabaseGameChallenge>()
        challenges.forEach { ch ->
            if (ch.id.isNotBlank()) {
                deduplicated[ch.id] = ch
            }
        }
        val uniqueItems = deduplicated.values.toList()
        if (!isConfigured()) {
            return@withContext SupabaseBatchSyncResult(
                totalCount = uniqueItems.size,
                savedCount = 0,
                failedIds = uniqueItems.map { it.id }.toSet(),
                errorSummary = "Supabase database is not configured."
            )
        }

        val baseUrl = cleanRestBaseUrl()
        val savedIds = mutableSetOf<String>()
        val failedIds = mutableSetOf<String>()
        val warnings = mutableListOf<String>()
        var lastError: String? = null
        val safeChunkSize = chunkSize.coerceIn(1, 50)

        uniqueItems.chunked(safeChunkSize).forEach { chunk ->
            var chunkPrimarySaved = false
            var chunkFallbackSaved = false
            var chunkPrimaryError: String? = null
            var chunkFallbackError: String? = null

            // 1. Batch upsert into primary game_challenges table (with on_conflict=id)
            val primaryArr = JSONArray().apply {
                chunk.forEach { put(toPrimaryGameChallengeJson(it)) }
            }
            for (attempt in 0..1) {
                try {
                    val postUrl = if (attempt == 0) {
                        "$baseUrl/rest/v1/game_challenges?on_conflict=id"
                    } else {
                        "$baseUrl/rest/v1/game_challenges"
                    }
                    val postReq = Request.Builder()
                        .url(postUrl)
                        .addHeader("apikey", supabaseAnonKey)
                        .addHeader("Authorization", "Bearer $supabaseAnonKey")
                        .addHeader("Prefer", "resolution=merge-duplicates,return=minimal")
                        .post(primaryArr.toString().toRequestBody("application/json".toMediaType()))
                        .build()

                    var retryable = false
                    client.newCall(postReq).execute().use { resp ->
                        if (resp.isSuccessful) {
                            chunkPrimarySaved = true
                            chunkPrimaryError = null
                        } else {
                            val snippet = resp.body?.string()?.take(180)?.trim().orEmpty()
                            chunkPrimaryError = "game_challenges batch HTTP ${resp.code}" + if (snippet.isNotBlank()) " ($snippet)" else ""
                            lastError = chunkPrimaryError
                            Log.w("SupabaseService", "saveGameChallengesBatch primary failed: $chunkPrimaryError")
                            retryable = resp.code == 400 || resp.code == 429 || resp.code >= 500
                        }
                    }
                    if (chunkPrimarySaved || !retryable || attempt == 1) break
                } catch (e: Exception) {
                    chunkPrimaryError = e.message ?: e.javaClass.simpleName
                    lastError = chunkPrimaryError
                    Log.w("SupabaseService", "saveGameChallengesBatch primary exception: $chunkPrimaryError")
                    if (attempt == 1) break
                }
                try { Thread.sleep(250L) } catch (_: InterruptedException) {}
            }

            // 2. Batch sync into speaking_evaluations (CHALLENGE_SYNC mirror channel).
            // Insert fresh rows with new created_at so student delta probes detect both adds and edits immediately.
            val chunkIds = chunk.map { it.id }
            val fallbackArr = JSONArray().apply {
                chunk.forEach { put(toSyncChannelGameChallengeJson(it)) }
            }
            for (attempt in 0..1) {
                try {
                    cleanSyncRowsBatch("CHALLENGE_SYNC", chunkIds)
                    val fallbackReq = Request.Builder()
                        .url("$baseUrl/rest/v1/speaking_evaluations")
                        .addHeader("apikey", supabaseAnonKey)
                        .addHeader("Authorization", "Bearer $supabaseAnonKey")
                        .post(fallbackArr.toString().toRequestBody("application/json".toMediaType()))
                        .build()

                    var retryable = false
                    client.newCall(fallbackReq).execute().use { resp ->
                        if (resp.isSuccessful) {
                            chunkFallbackSaved = true
                            chunkFallbackError = null
                        } else {
                            val snippet = resp.body?.string()?.take(180)?.trim().orEmpty()
                            chunkFallbackError = "CHALLENGE_SYNC batch HTTP ${resp.code}" + if (snippet.isNotBlank()) " ($snippet)" else ""
                            lastError = chunkFallbackError
                            Log.w("SupabaseService", "saveGameChallengesBatch fallback failed: $chunkFallbackError")
                            retryable = resp.code == 429 || resp.code >= 500
                        }
                    }
                    if (chunkFallbackSaved || !retryable || attempt == 1) break
                } catch (e: Exception) {
                    chunkFallbackError = e.message ?: e.javaClass.simpleName
                    lastError = chunkFallbackError
                    Log.w("SupabaseService", "saveGameChallengesBatch fallback exception: $chunkFallbackError")
                    if (attempt == 1) break
                }
                try { Thread.sleep(250L) } catch (_: InterruptedException) {}
            }

            if (chunkPrimarySaved && chunkFallbackSaved) {
                chunkIds.forEach { savedIds.add(it) }
            } else if (!chunkPrimarySaved && chunkFallbackSaved) {
                chunkIds.forEach { savedIds.add(it) }
                warnings.add("Primary table error (${chunkPrimaryError ?: "failed"}); saved via cloud mirror.")
            } else if (chunkPrimarySaved && !chunkFallbackSaved) {
                chunkIds.forEach { savedIds.add(it) }
                warnings.add("Cloud mirror error (${chunkFallbackError ?: "failed"}); saved in primary table.")
            } else {
                // Fall back to single-row upserts so 1 problematic row doesn't drop the whole batch
                chunk.forEach { item ->
                    val outcome = saveSingleGameChallengeInternal(item)
                    if (outcome.anySaved) {
                        savedIds.add(item.id)
                        if (!outcome.primarySaved && outcome.fallbackSaved) {
                            warnings.add("Primary table error (${outcome.primaryError ?: "failed"}); saved via cloud mirror.")
                        } else if (outcome.primarySaved && !outcome.fallbackSaved) {
                            warnings.add("Cloud mirror error (${outcome.fallbackError ?: "failed"}); saved in primary table.")
                        }
                    } else {
                        failedIds.add(item.id)
                        outcome.primaryOrFallbackError?.let { lastError = it }
                    }
                }
            }
        }

        SupabaseBatchSyncResult(
            totalCount = uniqueItems.size,
            savedCount = savedIds.size,
            failedIds = failedIds,
            errorSummary = if (failedIds.isEmpty()) null else lastError,
            warning = warnings.distinct().take(2).joinToString(" • ").ifBlank { null }
        )
    }

    suspend fun deleteGameChallenge(challengeId: String): Boolean = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext false
        val baseUrl = cleanRestBaseUrl()
        var success = false
        val encodedId = encodeQueryParam(challengeId)

        try {
            val request = Request.Builder()
                .url("$baseUrl/rest/v1/game_challenges?id=eq.$encodedId")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .delete()
                .build()

            client.newCall(request).execute().use {
                if (it.isSuccessful) success = true
            }
        } catch (_: Exception) {}

        if (cleanSyncRows("CHALLENGE_SYNC", challengeId)) {
            success = true
        }

        success
    }

    suspend fun deleteGameChallengesBatch(challengeIds: List<String>): Boolean = withContext(Dispatchers.IO) {
        if (!isConfigured() || challengeIds.isEmpty()) return@withContext false
        val baseUrl = cleanRestBaseUrl()
        var anySuccess = false
        challengeIds.distinct().filter { it.isNotBlank() }.chunked(40).forEach { chunk ->
            val inFilter = buildPostgrestInFilter(chunk)
            var primaryDeleted = false
            try {
                val request = Request.Builder()
                    .url("$baseUrl/rest/v1/game_challenges?id=in.$inFilter")
                    .addHeader("apikey", supabaseAnonKey)
                    .addHeader("Authorization", "Bearer $supabaseAnonKey")
                    .delete()
                    .build()
                client.newCall(request).execute().use {
                    if (it.isSuccessful) {
                        primaryDeleted = true
                        anySuccess = true
                    }
                }
            } catch (_: Exception) {}

            val fallbackDeleted = cleanSyncRowsBatch("CHALLENGE_SYNC", chunk)
            if (fallbackDeleted) anySuccess = true

            if (!primaryDeleted && !fallbackDeleted) {
                chunk.forEach { id ->
                    if (deleteGameChallenge(id)) anySuccess = true
                }
            }
        }
        anySuccess
    }

    // =========================================================================
    // PRONUNCIATION DRILLS SYNC (WORDS & SENTENCES FOR PHONETICS)
    // =========================================================================

    suspend fun fetchPronunciationDrills(): List<PronunciationDrill> = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext emptyList()
        val list = mutableListOf<PronunciationDrill>()
        val seenIds = mutableSetOf<String>()

        // 1. Try dedicated pronunciation_drills table
        var primarySucceeded = false
        try {
            val request = Request.Builder()
                .url("$supabaseUrl/rest/v1/pronunciation_drills?select=id,word_or_sentence,ipa_phonetic,audio_focus,difficulty,tips&limit=500")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    primarySucceeded = true
                    val body = response.body?.string() ?: ""
                    val jsonArray = JSONArray(body)
                    for (i in 0 until jsonArray.length()) {
                        val obj = jsonArray.getJSONObject(i)
                        val id = obj.optString("id", "")
                        if (id.isNotBlank()) {
                            list.add(
                                PronunciationDrill(
                                    id = id,
                                    wordOrSentence = obj.optString("word_or_sentence", ""),
                                    ipaPhonetic = obj.optString("ipa_phonetic", ""),
                                    audioFocus = obj.optString("audio_focus", "Clarity"),
                                    difficulty = obj.optString("difficulty", "Medium"),
                                    tips = obj.optString("tips", "")
                                )
                            )
                            seenIds.add(id)
                        }
                    }
                }
            }
        } catch (_: Exception) {}

        // 2. Fallback channel ONLY if primary failed or returned empty
        if (primarySucceeded && list.isNotEmpty()) {
            lastDrillsFetchComplete = true
            return@withContext list
        }
        var fallbackSucceeded = false
        try {
            val fbReq = Request.Builder()
                .url("$supabaseUrl/rest/v1/speaking_evaluations?student_id=eq.DRILL_SYNC&select=target_phrase,spoken_text,feedback&limit=500")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .get()
                .build()

            client.newCall(fbReq).execute().use { response ->
                if (response.isSuccessful) {
                    fallbackSucceeded = true
                    val body = response.body?.string() ?: ""
                    val jsonArray = JSONArray(body)
                    for (i in 0 until jsonArray.length()) {
                        val row = jsonArray.getJSONObject(i)
                        val targetId = row.optString("target_phrase", "")
                        val feedback = row.optString("feedback", "")
                        if (feedback.isNotBlank()) {
                            try {
                                val obj = JSONObject(feedback)
                                val id = obj.optString("id", targetId)
                                if (id.isNotBlank() && id !in seenIds) {
                                    list.add(
                                        PronunciationDrill(
                                            id = id,
                                            wordOrSentence = obj.optString("wordOrSentence", row.optString("spoken_text", "")),
                                            ipaPhonetic = obj.optString("ipaPhonetic", ""),
                                            audioFocus = obj.optString("audioFocus", "Clarity"),
                                            difficulty = obj.optString("difficulty", "Medium"),
                                            tips = obj.optString("tips", "")
                                        )
                                    )
                                    seenIds.add(id)
                                }
                            } catch (_: Exception) {}
                        }
                    }
                }
            }
        } catch (_: Exception) {}

        lastDrillsFetchComplete = primarySucceeded || fallbackSucceeded
        list
    }

    suspend fun savePronunciationDrill(drill: PronunciationDrill): Boolean = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext false
        var savedInPrimary = false
        var savedInFallback = false
        val encodedDrillId = try { java.net.URLEncoder.encode(drill.id, "UTF-8") } catch (_: Exception) { drill.id }

        val obj = JSONObject().apply {
            put("id", drill.id)
            put("word_or_sentence", drill.wordOrSentence)
            put("ipa_phonetic", drill.ipaPhonetic)
            put("audio_focus", drill.audioFocus)
            put("difficulty", drill.difficulty)
            put("tips", drill.tips)
            put("created_by", "Faculty")
        }

        // 1. Try dedicated table
        try {
            val patchReq = Request.Builder()
                .url("$supabaseUrl/rest/v1/pronunciation_drills?id=eq.$encodedDrillId")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .addHeader("Prefer", "return=representation")
                .patch(obj.toString().toRequestBody("application/json".toMediaType()))
                .build()

            var patched = false
            client.newCall(patchReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string() ?: ""
                    if (body.trim().startsWith("[") && body.trim() != "[]") {
                        patched = true
                        savedInPrimary = true
                    }
                }
            }

            if (!patched) {
                val request = Request.Builder()
                    .url("$supabaseUrl/rest/v1/pronunciation_drills")
                    .addHeader("apikey", supabaseAnonKey)
                    .addHeader("Authorization", "Bearer $supabaseAnonKey")
                    .addHeader("Prefer", "resolution=merge-duplicates")
                    .post(obj.toString().toRequestBody("application/json".toMediaType()))
                    .build()

                client.newCall(request).execute().use { response ->
                    savedInPrimary = response.isSuccessful
                }
            }
        } catch (_: Exception) {}

        // 2. Synchronize with speaking_evaluations
        try {
            val jsonPayload = JSONObject().apply {
                put("id", drill.id)
                put("wordOrSentence", drill.wordOrSentence)
                put("word_or_sentence", drill.wordOrSentence)
                put("ipaPhonetic", drill.ipaPhonetic)
                put("ipa_phonetic", drill.ipaPhonetic)
                put("audioFocus", drill.audioFocus)
                put("audio_focus", drill.audioFocus)
                put("difficulty", drill.difficulty)
                put("tips", drill.tips)
            }

            val patchPayload = JSONObject().apply {
                put("spoken_text", drill.wordOrSentence)
                put("feedback", jsonPayload.toString())
                put("overall_score", 100)
            }

            val patchReq = Request.Builder()
                .url("$supabaseUrl/rest/v1/speaking_evaluations?student_id=eq.DRILL_SYNC&target_phrase=eq.$encodedDrillId")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .addHeader("Prefer", "return=representation")
                .patch(patchPayload.toString().toRequestBody("application/json".toMediaType()))
                .build()

            var patched = false
            client.newCall(patchReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string() ?: ""
                    if (body.trim().startsWith("[") && body.trim() != "[]") {
                        patched = true
                        savedInFallback = true
                    }
                }
            }

            if (!patched) {
                cleanSyncRows("DRILL_SYNC", drill.id)

                val evalObj = JSONObject().apply {
                    put("student_id", "DRILL_SYNC")
                    put("target_phrase", drill.id)
                    put("spoken_text", drill.wordOrSentence)
                    put("feedback", jsonPayload.toString())
                    put("pronunciation_score", 100)
                    put("fluency_score", 100)
                    put("grammar_score", 100)
                    put("vocabulary_score", 100)
                    put("overall_score", 100)
                }

                val fallbackReq = Request.Builder()
                    .url("$supabaseUrl/rest/v1/speaking_evaluations")
                    .addHeader("apikey", supabaseAnonKey)
                    .addHeader("Authorization", "Bearer $supabaseAnonKey")
                    .post(evalObj.toString().toRequestBody("application/json".toMediaType()))
                    .build()

                client.newCall(fallbackReq).execute().use { response ->
                    if (response.isSuccessful) savedInFallback = true
                }
            }
        } catch (_: Exception) {}

        savedInPrimary || savedInFallback
    }

    suspend fun deletePronunciationDrill(drillId: String): Boolean = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext false
        var success = false
        val encodedDrillId = try { java.net.URLEncoder.encode(drillId, "UTF-8") } catch (_: Exception) { drillId }

        try {
            val request = Request.Builder()
                .url("$supabaseUrl/rest/v1/pronunciation_drills?id=eq.$encodedDrillId")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .delete()
                .build()

            client.newCall(request).execute().use {
                if (it.isSuccessful) success = true
            }
        } catch (_: Exception) {}

        try {
            cleanSyncRows("DRILL_SYNC", drillId)
            success = true
        } catch (_: Exception) {}

        success
    }

    // =========================================================================
    // AI SPEAKING PROMPTS SYNC (QUESTIONS & CONVERSATION SENTENCES)
    // =========================================================================

    suspend fun fetchSpeakingPrompts(): List<SpeakingPrompt> = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext emptyList()
        val list = mutableListOf<SpeakingPrompt>()
        val seenIds = mutableSetOf<String>()

        // 1. Try dedicated table
        var primarySucceeded = false
        var primaryHasMetadata = true
        try {
            val request = Request.Builder()
                .url("$supabaseUrl/rest/v1/speaking_prompts?select=*&limit=300")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    primarySucceeded = true
                    val body = response.body?.string() ?: ""
                    val jsonArray = JSONArray(body)
                    for (i in 0 until jsonArray.length()) {
                        val obj = jsonArray.getJSONObject(i)
                        val id = obj.optString("id", "")
                        if (id.isNotBlank()) {
                            if (!obj.has("milestone_turns") && !obj.has("milestoneTurns")) {
                                primaryHasMetadata = false
                            }
                            if (!obj.has("week_number") && !obj.has("weekNumber")) {
                                primaryHasMetadata = false
                            }
                            val kwArr = obj.optJSONArray("keywords")
                            val kwList = mutableListOf<String>()
                            if (kwArr != null) {
                                for (j in 0 until kwArr.length()) kwList.add(kwArr.getString(j))
                            }
                            list.add(
                                SpeakingPrompt(
                                    id = id,
                                    title = obj.optString("title", ""),
                                    category = obj.optString("category", "General"),
                                    question = obj.optString("question", ""),
                                    followUpTip = obj.optString("follow_up_tip", obj.optString("followUpTip", "")),
                                    recommendedKeywords = kwList,
                                    minSpeakingSeconds = if (obj.has("min_seconds")) obj.optInt("min_seconds", 20) else obj.optInt("minSeconds", 20),
                                    emoji = obj.optString("emoji", "💬"),
                                    difficultyLevel = obj.optString("difficulty_level", obj.optString("difficultyLevel", "Intermediate")),
                                    createdBy = obj.optString("created_by", obj.optString("createdBy", "Faculty")),
                                    milestoneTurns = if (obj.has("milestone_turns")) obj.optInt("milestone_turns", 0) else obj.optInt("milestoneTurns", 0),
                                    weekNumber = (if (obj.has("week_number")) obj.optInt("week_number", 1) else obj.optInt("weekNumber", 1)).coerceAtLeast(1)
                                )
                            )
                            seenIds.add(id)
                        }
                    }
                }
            }
        } catch (_: Exception) {}

        // 2. Skip fallback channel when primary succeeded with metadata columns
        if (primarySucceeded && list.isNotEmpty() && primaryHasMetadata) {
            lastPromptsFetchComplete = true
            return@withContext list
        }
        var fallbackSucceeded = false
        try {
            val fbReq = Request.Builder()
                .url("$supabaseUrl/rest/v1/speaking_evaluations?student_id=eq.PROMPT_SYNC&select=target_phrase,feedback&limit=300")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .get()
                .build()

            client.newCall(fbReq).execute().use { response ->
                if (response.isSuccessful) {
                    fallbackSucceeded = true
                    val body = response.body?.string() ?: ""
                    val jsonArray = JSONArray(body)
                    for (i in 0 until jsonArray.length()) {
                        val row = jsonArray.getJSONObject(i)
                        val targetId = row.optString("target_phrase", "")
                        val feedback = row.optString("feedback", "")
                        if (feedback.isNotBlank()) {
                            try {
                                val obj = JSONObject(feedback)
                                val id = obj.optString("id", targetId)
                                if (id.isNotBlank()) {
                                    val syncMilestone = obj.optInt("milestoneTurns", obj.optInt("milestone_turns", 0))
                                    val syncWeek = obj.optInt("weekNumber", obj.optInt("week_number", 1)).coerceAtLeast(1)
                                    if (id !in seenIds) {
                                        val kwArr = obj.optJSONArray("keywords")
                                        val kwList = mutableListOf<String>()
                                        if (kwArr != null) {
                                            for (j in 0 until kwArr.length()) kwList.add(kwArr.getString(j))
                                        }
                                        list.add(
                                            SpeakingPrompt(
                                                id = id,
                                                title = obj.optString("title", row.optString("spoken_text", "")),
                                                category = obj.optString("category", "General"),
                                                question = obj.optString("question", ""),
                                                followUpTip = obj.optString("followUpTip", obj.optString("follow_up_tip", "")),
                                                recommendedKeywords = kwList,
                                                minSpeakingSeconds = if (obj.has("minSeconds")) obj.optInt("minSeconds", 20) else obj.optInt("min_seconds", 20),
                                                emoji = obj.optString("emoji", "💬"),
                                                difficultyLevel = obj.optString("difficultyLevel", obj.optString("difficulty_level", "Intermediate")),
                                                createdBy = obj.optString("createdBy", obj.optString("created_by", "Faculty")),
                                                milestoneTurns = syncMilestone,
                                                weekNumber = syncWeek
                                            )
                                        )
                                        seenIds.add(id)
                                    } else {
                                        val idx = list.indexOfFirst { it.id == id }
                                        if (idx >= 0) {
                                            var updatedItem = list[idx]
                                            if (syncMilestone > 0 && updatedItem.milestoneTurns <= 0) {
                                                updatedItem = updatedItem.copy(milestoneTurns = syncMilestone)
                                            }
                                            if (syncWeek > 1 && updatedItem.weekNumber <= 1) {
                                                updatedItem = updatedItem.copy(weekNumber = syncWeek)
                                            }
                                            list[idx] = updatedItem
                                        }
                                    }
                                }
                            } catch (_: Exception) {}
                        }
                    }
                }
            }
        } catch (_: Exception) {}

        lastPromptsFetchComplete = primarySucceeded || fallbackSucceeded
        list
    }

    suspend fun saveSpeakingPrompt(prompt: SpeakingPrompt): Boolean = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext false
        var savedInPrimary = false
        var savedInFallback = false
        val encodedPromptId = try { java.net.URLEncoder.encode(prompt.id, "UTF-8") } catch (_: Exception) { prompt.id }

        val kwArr = JSONArray()
        prompt.recommendedKeywords.forEach { kwArr.put(it) }

        val obj = JSONObject().apply {
            put("id", prompt.id)
            put("title", prompt.title)
            put("category", prompt.category)
            put("question", prompt.question)
            put("follow_up_tip", prompt.followUpTip)
            put("keywords", kwArr)
            put("min_seconds", prompt.minSpeakingSeconds)
            put("emoji", prompt.emoji)
            put("difficulty_level", prompt.difficultyLevel)
            put("created_by", prompt.createdBy)
        }

        // 1. Try dedicated table
        try {
            val patchReq = Request.Builder()
                .url("$supabaseUrl/rest/v1/speaking_prompts?id=eq.$encodedPromptId")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .addHeader("Prefer", "return=representation")
                .patch(obj.toString().toRequestBody("application/json".toMediaType()))
                .build()

            var patched = false
            client.newCall(patchReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string() ?: ""
                    if (body.trim().startsWith("[") && body.trim() != "[]") {
                        patched = true
                        savedInPrimary = true
                    }
                }
            }

            if (!patched) {
                val request = Request.Builder()
                    .url("$supabaseUrl/rest/v1/speaking_prompts")
                    .addHeader("apikey", supabaseAnonKey)
                    .addHeader("Authorization", "Bearer $supabaseAnonKey")
                    .addHeader("Prefer", "resolution=merge-duplicates")
                    .post(obj.toString().toRequestBody("application/json".toMediaType()))
                    .build()

                client.newCall(request).execute().use { response ->
                    savedInPrimary = response.isSuccessful
                    if (!savedInPrimary) {
                        recordError("saveSpeakingPrompt(primary)", response.code, response.body?.string().orEmpty())
                    }
                }
            }
        } catch (e: Exception) {
            recordException("saveSpeakingPrompt(primary)", e)
        }

        // 2. Synchronize with speaking_evaluations
        try {
            val jsonPayload = JSONObject().apply {
                put("id", prompt.id)
                put("title", prompt.title)
                put("category", prompt.category)
                put("question", prompt.question)
                put("followUpTip", prompt.followUpTip)
                put("follow_up_tip", prompt.followUpTip)
                put("keywords", kwArr)
                put("minSeconds", prompt.minSpeakingSeconds)
                put("min_seconds", prompt.minSpeakingSeconds)
                put("emoji", prompt.emoji)
                put("difficultyLevel", prompt.difficultyLevel)
                put("difficulty_level", prompt.difficultyLevel)
                put("createdBy", prompt.createdBy)
                put("created_by", prompt.createdBy)
                put("milestoneTurns", prompt.milestoneTurns)
                put("milestone_turns", prompt.milestoneTurns)
                put("weekNumber", prompt.weekNumber.coerceAtLeast(1))
                put("week_number", prompt.weekNumber.coerceAtLeast(1))
            }

            val patchPayload = JSONObject().apply {
                put("spoken_text", prompt.title)
                put("feedback", jsonPayload.toString())
                put("overall_score", 100)
            }

            val patchReq = Request.Builder()
                .url("$supabaseUrl/rest/v1/speaking_evaluations?student_id=eq.PROMPT_SYNC&target_phrase=eq.$encodedPromptId")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .addHeader("Prefer", "return=representation")
                .patch(patchPayload.toString().toRequestBody("application/json".toMediaType()))
                .build()

            var patched = false
            client.newCall(patchReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string() ?: ""
                    if (body.trim().startsWith("[") && body.trim() != "[]") {
                        patched = true
                        savedInFallback = true
                    }
                }
            }

            if (!patched) {
                cleanSyncRows("PROMPT_SYNC", prompt.id)

                val evalObj = JSONObject().apply {
                    put("student_id", "PROMPT_SYNC")
                    put("target_phrase", prompt.id)
                    put("spoken_text", prompt.title)
                    put("feedback", jsonPayload.toString())
                    put("pronunciation_score", 100)
                    put("fluency_score", 100)
                    put("grammar_score", 100)
                    put("vocabulary_score", 100)
                    put("overall_score", 100)
                }

                val fallbackReq = Request.Builder()
                    .url("$supabaseUrl/rest/v1/speaking_evaluations")
                    .addHeader("apikey", supabaseAnonKey)
                    .addHeader("Authorization", "Bearer $supabaseAnonKey")
                    .post(evalObj.toString().toRequestBody("application/json".toMediaType()))
                    .build()

                client.newCall(fallbackReq).execute().use { response ->
                    if (response.isSuccessful) savedInFallback = true
                }
            }
        } catch (_: Exception) {}

        savedInPrimary || savedInFallback
    }

    suspend fun fetchSpeakingWeeks(): List<SpeakingWeek> = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext emptyList()
        val list = mutableListOf<SpeakingWeek>()
        try {
            val req = Request.Builder()
                .url("$supabaseUrl/rest/v1/speaking_evaluations?student_id=eq.WEEK_SYNC&select=target_phrase,spoken_text,feedback,overall_score&limit=200")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .get()
                .build()

            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string() ?: ""
                    val arr = JSONArray(body)
                    for (i in 0 until arr.length()) {
                        val row = arr.getJSONObject(i)
                        val feedback = row.optString("feedback", "")
                        if (feedback.isNotBlank()) {
                            try {
                                val obj = JSONObject(feedback)
                                val num = obj.optInt("weekNumber", row.optInt("overall_score", 1)).coerceAtLeast(1)
                                list.add(
                                    SpeakingWeek(
                                        weekNumber = num,
                                        title = obj.optString("title", row.optString("spoken_text", "Week $num")).ifBlank { "Week $num" },
                                        subtitle = obj.optString("subtitle", "Tap any topic to speak with Nova AI Coach"),
                                        sectionLabel = obj.optString("sectionLabel", "SECTION $num").ifBlank { "SECTION $num" },
                                        createdBy = obj.optString("createdBy", "Faculty")
                                    )
                                )
                            } catch (_: Exception) {}
                        }
                    }
                }
            }
        } catch (_: Exception) {}
        list.distinctBy { it.weekNumber }.sortedBy { it.weekNumber }
    }

    suspend fun saveSpeakingWeek(week: SpeakingWeek): Boolean = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext false
        val num = week.weekNumber.coerceAtLeast(1)
        val key = "week_$num"
        val encodedKey = try { java.net.URLEncoder.encode(key, "UTF-8") } catch (_: Exception) { key }
        val jsonPayload = JSONObject().apply {
            put("weekNumber", num)
            put("title", week.title.ifBlank { "Week $num" })
            put("subtitle", week.subtitle.ifBlank { "Tap any topic to speak with Nova AI Coach" })
            put("sectionLabel", week.sectionLabel.ifBlank { "SECTION $num" })
            put("createdBy", week.createdBy.ifBlank { "Faculty" })
        }
        try {
            val patchPayload = JSONObject().apply {
                put("spoken_text", week.title.ifBlank { "Week $num" })
                put("feedback", jsonPayload.toString())
                put("overall_score", num)
            }
            val patchReq = Request.Builder()
                .url("$supabaseUrl/rest/v1/speaking_evaluations?student_id=eq.WEEK_SYNC&target_phrase=eq.$encodedKey")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .addHeader("Prefer", "return=representation")
                .patch(patchPayload.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(patchReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string() ?: ""
                    if (body.trim().startsWith("[") && body.trim() != "[]") {
                        return@withContext true
                    }
                }
            }

            cleanSyncRows("WEEK_SYNC", key)
            val evalObj = JSONObject().apply {
                put("student_id", "WEEK_SYNC")
                put("target_phrase", key)
                put("spoken_text", week.title.ifBlank { "Week $num" })
                put("feedback", jsonPayload.toString())
                put("pronunciation_score", num)
                put("fluency_score", num)
                put("grammar_score", num)
                put("vocabulary_score", num)
                put("overall_score", num)
            }
            val postReq = Request.Builder()
                .url("$supabaseUrl/rest/v1/speaking_evaluations")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .post(evalObj.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(postReq).execute().use { resp ->
                return@withContext resp.isSuccessful
            }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun deleteSpeakingWeek(weekNumber: Int): Boolean = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext false
        val key = "week_${weekNumber.coerceAtLeast(1)}"
        cleanSyncRows("WEEK_SYNC", key)
        true
    }

    suspend fun saveNovaMilestoneTarget(target: Int): Boolean = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext false
        val clean = target.coerceIn(1, 30)
        try {
            val patchPayload = JSONObject().apply {
                put("spoken_text", "Nova Milestone Goal")
                put("feedback", JSONObject().apply { put("milestoneTurns", clean) }.toString())
                put("overall_score", clean)
            }
            val patchReq = Request.Builder()
                .url("$supabaseUrl/rest/v1/speaking_evaluations?student_id=eq.NOVA_CONFIG_SYNC&target_phrase=eq.milestone_turns")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .addHeader("Prefer", "return=representation")
                .patch(patchPayload.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(patchReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string() ?: ""
                    if (body.trim().startsWith("[") && body.trim() != "[]") {
                        return@withContext true
                    }
                }
            }

            cleanSyncRows("NOVA_CONFIG_SYNC", "milestone_turns")
            val evalObj = JSONObject().apply {
                put("student_id", "NOVA_CONFIG_SYNC")
                put("target_phrase", "milestone_turns")
                put("spoken_text", "Nova Milestone Goal")
                put("feedback", JSONObject().apply { put("milestoneTurns", clean) }.toString())
                put("pronunciation_score", clean)
                put("fluency_score", clean)
                put("grammar_score", clean)
                put("vocabulary_score", clean)
                put("overall_score", clean)
            }
            val postReq = Request.Builder()
                .url("$supabaseUrl/rest/v1/speaking_evaluations")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .post(evalObj.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(postReq).execute().use { resp ->
                return@withContext resp.isSuccessful
            }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun fetchNovaMilestoneTarget(): Int? = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext null
        try {
            val req = Request.Builder()
                .url("$supabaseUrl/rest/v1/speaking_evaluations?student_id=eq.NOVA_CONFIG_SYNC&target_phrase=eq.milestone_turns&select=overall_score,feedback&limit=1")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .get()
                .build()

            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string() ?: ""
                    val arr = JSONArray(body)
                    if (arr.length() > 0) {
                        val row = arr.getJSONObject(0)
                        val scoreVal = row.optInt("overall_score", 0)
                        if (scoreVal in 1..30) return@withContext scoreVal
                        val fb = row.optString("feedback", "")
                        if (fb.isNotBlank()) {
                            val obj = JSONObject(fb)
                            val fbVal = obj.optInt("milestoneTurns", 0)
                            if (fbVal in 1..30) return@withContext fbVal
                        }
                    }
                }
            }
        } catch (_: Exception) {}
        null
    }

    suspend fun syncStudentAvatar(studentId: String, avatarId: String): Boolean = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext false
        val cleanStudentId = studentId.trim()
        val cleanAvatarId = avatarId.trim()
        if (cleanStudentId.isBlank() || cleanAvatarId.isBlank()) return@withContext false
        val baseUrl = cleanRestBaseUrl()
        val encodedStudentId = encodeQueryParam(cleanStudentId)
        val payloadJson = JSONObject().apply { put("avatarId", cleanAvatarId) }.toString()
        try {
            val patchPayload = JSONObject().apply {
                put("spoken_text", "Student Avatar")
                put("feedback", payloadJson)
            }
            val patchReq = Request.Builder()
                .url("$baseUrl/rest/v1/speaking_evaluations?student_id=eq.AVATAR_SYNC&target_phrase=eq.$encodedStudentId")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .addHeader("Prefer", "return=representation")
                .patch(patchPayload.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(patchReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string() ?: ""
                    if (body.trim().startsWith("[") && body.trim() != "[]") {
                        return@withContext true
                    }
                }
            }

            cleanSyncRows("AVATAR_SYNC", cleanStudentId)
            val evalObj = JSONObject().apply {
                put("student_id", "AVATAR_SYNC")
                put("target_phrase", cleanStudentId)
                put("spoken_text", "Student Avatar")
                put("feedback", payloadJson)
                put("pronunciation_score", 0)
                put("fluency_score", 0)
                put("grammar_score", 0)
                put("vocabulary_score", 0)
                put("overall_score", 0)
            }
            val postReq = Request.Builder()
                .url("$baseUrl/rest/v1/speaking_evaluations")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .post(evalObj.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(postReq).execute().use { resp ->
                return@withContext resp.isSuccessful
            }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun syncForceLogoutStudent(studentId: String, timestampMillis: Long): Boolean = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext false
        val cleanStudentId = studentId.trim()
        if (cleanStudentId.isBlank()) return@withContext false
        val baseUrl = cleanRestBaseUrl()
        val encodedStudentId = encodeQueryParam(cleanStudentId)
        val tsText = timestampMillis.toString()
        try {
            val patchPayload = JSONObject().apply {
                put("spoken_text", tsText)
                put("feedback", "force_logout")
                put("overall_score", 1)
            }
            val patchReq = Request.Builder()
                .url("$baseUrl/rest/v1/speaking_evaluations?student_id=eq.FORCE_LOGOUT_SYNC&target_phrase=eq.$encodedStudentId")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .addHeader("Prefer", "return=representation")
                .patch(patchPayload.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(patchReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string() ?: ""
                    if (body.trim().startsWith("[") && body.trim() != "[]") {
                        return@withContext true
                    }
                }
            }

            cleanSyncRows("FORCE_LOGOUT_SYNC", cleanStudentId)
            val evalObj = JSONObject().apply {
                put("student_id", "FORCE_LOGOUT_SYNC")
                put("target_phrase", cleanStudentId)
                put("spoken_text", tsText)
                put("feedback", "force_logout")
                put("pronunciation_score", 0)
                put("fluency_score", 0)
                put("grammar_score", 0)
                put("vocabulary_score", 0)
                put("overall_score", 1)
            }
            val postReq = Request.Builder()
                .url("$baseUrl/rest/v1/speaking_evaluations")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .post(evalObj.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(postReq).execute().use { resp ->
                return@withContext resp.isSuccessful
            }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun fetchForceLogoutTimestamp(studentId: String): Long? = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext null
        val cleanStudentId = studentId.trim()
        if (cleanStudentId.isBlank()) return@withContext null
        val baseUrl = cleanRestBaseUrl()
        val encodedStudentId = encodeQueryParam(cleanStudentId)
        try {
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/speaking_evaluations?student_id=eq.FORCE_LOGOUT_SYNC&target_phrase=eq.$encodedStudentId&select=spoken_text,overall_score&limit=1")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .get()
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val body = resp.body?.string() ?: return@withContext null
                val arr = JSONArray(body)
                var maxTs: Long? = null
                for (i in 0 until arr.length()) {
                    val row = arr.optJSONObject(i) ?: continue
                    val ts = row.optString("spoken_text", "").trim().toLongOrNull() ?: continue
                    if (maxTs == null || ts > maxTs) {
                        maxTs = ts
                    }
                }
                return@withContext maxTs
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun syncMaintenanceMode(config: com.example.data.model.MaintenanceModeConfig): Boolean = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext false
        val baseUrl = cleanRestBaseUrl()
        val payloadJson = JSONObject().apply {
            put("enabled", config.enabled)
            put("message", config.message)
            put("subMessage", config.subMessage)
            put("estimatedTime", config.estimatedTime)
            put("updatedBy", config.updatedBy)
            put("updatedAtMillis", config.updatedAtMillis)
        }.toString()
        val scoreFlag = if (config.enabled) 1 else 0
        try {
            val patchPayload = JSONObject().apply {
                put("spoken_text", payloadJson)
                put("feedback", "maintenance_mode")
                put("overall_score", scoreFlag)
            }
            val patchReq = Request.Builder()
                .url("$baseUrl/rest/v1/speaking_evaluations?student_id=eq.MAINTENANCE_MODE_SYNC&target_phrase=eq.GLOBAL")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .addHeader("Prefer", "return=representation")
                .patch(patchPayload.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(patchReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string() ?: ""
                    if (body.trim().startsWith("[") && body.trim() != "[]") {
                        return@withContext true
                    }
                }
            }

            cleanSyncRows("MAINTENANCE_MODE_SYNC", "GLOBAL")
            val evalObj = JSONObject().apply {
                put("student_id", "MAINTENANCE_MODE_SYNC")
                put("target_phrase", "GLOBAL")
                put("spoken_text", payloadJson)
                put("feedback", "maintenance_mode")
                put("pronunciation_score", 0)
                put("fluency_score", 0)
                put("grammar_score", 0)
                put("vocabulary_score", 0)
                put("overall_score", scoreFlag)
            }
            val postReq = Request.Builder()
                .url("$baseUrl/rest/v1/speaking_evaluations")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .post(evalObj.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(postReq).execute().use { resp ->
                return@withContext resp.isSuccessful
            }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun fetchMaintenanceMode(): com.example.data.model.MaintenanceModeConfig? = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext null
        val baseUrl = cleanRestBaseUrl()
        try {
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/speaking_evaluations?student_id=eq.MAINTENANCE_MODE_SYNC&target_phrase=eq.GLOBAL&select=spoken_text,overall_score&limit=1")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .get()
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val body = resp.body?.string() ?: return@withContext null
                val arr = JSONArray(body)
                var latest: com.example.data.model.MaintenanceModeConfig? = null
                for (i in 0 until arr.length()) {
                    val row = arr.optJSONObject(i) ?: continue
                    val raw = row.optString("spoken_text", "").trim()
                    val fallbackEnabled = row.optInt("overall_score", 0) == 1
                    val parsed = if (raw.startsWith("{")) {
                        try {
                            val obj = JSONObject(raw)
                            com.example.data.model.MaintenanceModeConfig(
                                enabled = obj.optBoolean("enabled", fallbackEnabled),
                                message = obj.optString(
                                    "message",
                                    "Our app is currently under maintenance to bring you a better experience."
                                ).ifBlank { "Our app is currently under maintenance to bring you a better experience." },
                                subMessage = obj.optString("subMessage", "Please check back later.")
                                    .ifBlank { "Please check back later." },
                                estimatedTime = obj.optString("estimatedTime", "Soon").ifBlank { "Soon" },
                                updatedBy = obj.optString("updatedBy", ""),
                                updatedAtMillis = obj.optLong("updatedAtMillis", 0L)
                            )
                        } catch (_: Exception) {
                            null
                        }
                    } else null
                    val candidate = parsed ?: com.example.data.model.MaintenanceModeConfig(enabled = fallbackEnabled)
                    if (latest == null || candidate.updatedAtMillis >= latest.updatedAtMillis) {
                        latest = candidate
                    }
                }
                return@withContext latest
            }
        } catch (_: Exception) {
            null
        }
    }

    data class AdminCredentialsRecord(
        val name: String,
        val email: String,
        val passwordHash: String,
        val pinHash: String,
        val updatedAtMillis: Long
    )

    /**
     * Persists administrator profile & salted PBKDF2 password/PIN hashes in Supabase
     * using the existing speaking_evaluations global sync row. Never stores plaintext secrets.
     */
    suspend fun syncAdminCredentials(record: AdminCredentialsRecord): Boolean = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext false
        val safePasswordHash = record.passwordHash.trim().takeIf {
            com.example.util.SecurityUtils.isHashedSecret(it)
        }.orEmpty()
        val safePinHash = record.pinHash.trim().takeIf {
            com.example.util.SecurityUtils.isHashedSecret(it)
        }.orEmpty()
        if (safePasswordHash.isBlank() && safePinHash.isBlank()) return@withContext false

        val baseUrl = cleanRestBaseUrl()
        val payloadJson = JSONObject().apply {
            put("name", record.name.trim())
            put("email", record.email.trim())
            put("passwordHash", safePasswordHash)
            put("pinHash", safePinHash)
            put("updatedAtMillis", record.updatedAtMillis)
        }.toString()

        try {
            val patchPayload = JSONObject().apply {
                put("spoken_text", payloadJson)
                put("feedback", "admin_credentials")
                put("overall_score", 1)
            }
            val patchReq = Request.Builder()
                .url("$baseUrl/rest/v1/speaking_evaluations?student_id=eq.ADMIN_CREDENTIALS_SYNC&target_phrase=eq.GLOBAL")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .addHeader("Prefer", "return=representation")
                .patch(patchPayload.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(patchReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty().trim()
                    if (body.startsWith("[") && body != "[]") {
                        return@withContext true
                    }
                }
            }

            cleanSyncRows("ADMIN_CREDENTIALS_SYNC", "GLOBAL")
            val evalObj = JSONObject().apply {
                put("student_id", "ADMIN_CREDENTIALS_SYNC")
                put("target_phrase", "GLOBAL")
                put("spoken_text", payloadJson)
                put("feedback", "admin_credentials")
                put("pronunciation_score", 0)
                put("fluency_score", 0)
                put("grammar_score", 0)
                put("vocabulary_score", 0)
                put("overall_score", 1)
            }
            val postReq = Request.Builder()
                .url("$baseUrl/rest/v1/speaking_evaluations")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .post(evalObj.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(postReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    recordError("syncAdminCredentials", resp.code, resp.body?.string().orEmpty())
                }
                return@withContext resp.isSuccessful
            }
        } catch (e: Exception) {
            recordException("syncAdminCredentials", e)
            false
        }
    }

    suspend fun fetchAdminCredentials(): AdminCredentialsRecord? = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext null
        val baseUrl = cleanRestBaseUrl()
        try {
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/speaking_evaluations?student_id=eq.ADMIN_CREDENTIALS_SYNC&target_phrase=eq.GLOBAL&select=spoken_text&limit=5")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .get()
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val body = resp.body?.string() ?: return@withContext null
                val arr = JSONArray(body)
                var latest: AdminCredentialsRecord? = null
                for (i in 0 until arr.length()) {
                    val row = arr.optJSONObject(i) ?: continue
                    val raw = row.optString("spoken_text", "").trim()
                    if (!raw.startsWith("{")) continue
                    val parsed = try {
                        val obj = JSONObject(raw)
                        val pwHash = obj.optString("passwordHash", "").trim()
                            .takeIf { com.example.util.SecurityUtils.isHashedSecret(it) }.orEmpty()
                        val pinHash = obj.optString("pinHash", "").trim()
                            .takeIf { com.example.util.SecurityUtils.isHashedSecret(it) }.orEmpty()
                        if (pwHash.isBlank() && pinHash.isBlank()) {
                            null
                        } else {
                            AdminCredentialsRecord(
                                name = obj.optString("name", "").trim(),
                                email = obj.optString("email", "").trim(),
                                passwordHash = pwHash,
                                pinHash = pinHash,
                                updatedAtMillis = obj.optLong("updatedAtMillis", 0L)
                            )
                        }
                    } catch (_: Exception) {
                        null
                    }
                    if (parsed != null && (latest == null || parsed.updatedAtMillis >= latest.updatedAtMillis)) {
                        latest = parsed
                    }
                }
                return@withContext latest
            }
        } catch (e: Exception) {
            recordException("fetchAdminCredentials", e)
            null
        }
    }

    suspend fun syncStudentKudos(kudos: com.example.data.model.TeacherKudos): Boolean = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext false
        val targetId = kudos.studentId.trim()
        if (targetId.isBlank()) return@withContext false
        val baseUrl = cleanRestBaseUrl()
        val payloadJson = JSONObject().apply {
            put("id", kudos.id)
            put("studentId", targetId)
            put("studentName", kudos.studentName.take(80))
            put("studentEmail", kudos.studentEmail.trim().lowercase().take(100))
            put("sticker", kudos.sticker.take(60))
            put("emoji", kudos.emoji.take(8))
            put("message", kudos.message.take(200))
            put("senderName", kudos.senderName.take(60))
            put("createdAtMillis", kudos.createdAtMillis)
        }.toString()

        try {
            val encodedTarget = java.net.URLEncoder.encode(targetId, "UTF-8")
            val patchPayload = JSONObject().apply {
                put("spoken_text", payloadJson)
                put("feedback", "teacher_kudos")
                put("overall_score", 1)
            }
            val patchReq = Request.Builder()
                .url("$baseUrl/rest/v1/speaking_evaluations?student_id=eq.KUDOS_SYNC&target_phrase=eq.$encodedTarget")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .addHeader("Prefer", "return=representation")
                .patch(patchPayload.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(patchReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty().trim()
                    if (body.startsWith("[") && body != "[]") {
                        return@withContext true
                    }
                }
            }

            cleanSyncRows("KUDOS_SYNC", targetId)
            val evalObj = JSONObject().apply {
                put("student_id", "KUDOS_SYNC")
                put("target_phrase", targetId)
                put("spoken_text", payloadJson)
                put("feedback", "teacher_kudos")
                put("pronunciation_score", 0)
                put("fluency_score", 0)
                put("grammar_score", 0)
                put("vocabulary_score", 0)
                put("overall_score", 1)
            }
            val postReq = Request.Builder()
                .url("$baseUrl/rest/v1/speaking_evaluations")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .post(evalObj.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(postReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    recordError("syncStudentKudos", resp.code, resp.body?.string().orEmpty())
                }
                return@withContext resp.isSuccessful
            }
        } catch (e: Exception) {
            recordException("syncStudentKudos", e)
            false
        }
    }

    suspend fun fetchStudentKudos(studentId: String): com.example.data.model.TeacherKudos? = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext null
        val targetId = studentId.trim()
        if (targetId.isBlank()) return@withContext null
        val baseUrl = cleanRestBaseUrl()
        try {
            val encodedTarget = java.net.URLEncoder.encode(targetId, "UTF-8")
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/speaking_evaluations?student_id=eq.KUDOS_SYNC&target_phrase=eq.$encodedTarget&select=spoken_text&limit=1")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .get()
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val body = resp.body?.string() ?: return@withContext null
                val arr = JSONArray(body)
                var latest: com.example.data.model.TeacherKudos? = null
                for (i in 0 until arr.length()) {
                    val row = arr.optJSONObject(i) ?: continue
                    val raw = row.optString("spoken_text", "").trim()
                    if (!raw.startsWith("{")) continue
                    val parsed = try {
                        val obj = JSONObject(raw)
                        val id = obj.optString("id", "").trim()
                        val sticker = obj.optString("sticker", "").trim()
                        if (id.isBlank() || sticker.isBlank()) null
                        else com.example.data.model.TeacherKudos(
                            id = id,
                            studentId = obj.optString("studentId", targetId),
                            studentName = obj.optString("studentName", ""),
                            studentEmail = obj.optString("studentEmail", ""),
                            sticker = sticker,
                            emoji = obj.optString("emoji", "🌟"),
                            message = obj.optString("message", ""),
                            senderName = obj.optString("senderName", "Teacher"),
                            createdAtMillis = obj.optLong("createdAtMillis", 0L)
                        )
                    } catch (_: Exception) {
                        null
                    }
                    if (parsed != null && (latest == null || parsed.createdAtMillis >= latest.createdAtMillis)) {
                        latest = parsed
                    }
                }
                return@withContext latest
            }
        } catch (e: Exception) {
            recordException("fetchStudentKudos", e)
            null
        }
    }

    suspend fun fetchStudentAvatars(): Map<String, String> = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext emptyMap()
        val baseUrl = cleanRestBaseUrl()
        val result = mutableMapOf<String, String>()
        val newestTimestamp = mutableMapOf<String, String>()
        try {
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/speaking_evaluations?student_id=eq.AVATAR_SYNC&select=target_phrase,feedback,created_at&order=created_at.desc&limit=300")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .get()
                .build()

            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string() ?: ""
                    val arr = JSONArray(body)
                    for (i in 0 until arr.length()) {
                        val row = arr.optJSONObject(i) ?: continue
                        val studentId = row.optString("target_phrase", "").trim()
                        if (studentId.isBlank()) continue
                        val fb = row.optString("feedback", "").trim()
                        if (fb.isBlank()) continue
                        val avatarId = try {
                            JSONObject(fb).optString("avatarId", "").trim()
                        } catch (_: Exception) {
                            ""
                        }
                        if (avatarId.isBlank()) continue
                        val createdAt = row.optString("created_at", "")
                        val prevTs = newestTimestamp[studentId]
                        if (prevTs == null || createdAt >= prevTs) {
                            newestTimestamp[studentId] = createdAt
                            result[studentId] = avatarId
                        }
                    }
                }
            }
        } catch (_: Exception) {}
        result
    }

    /**
     * Syncs strictly non-secret AI runtime preferences (provider/model selection).
     * Never stores or transmits API keys through Supabase.
     */
    suspend fun saveAiRuntimeConfig(config: AiRuntimeConfig): Boolean = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext false
        try {
            val payload = JSONObject().apply {
                put("providerType", config.providerType.trim())
                put("activeModel", config.activeModel.trim())
                put("customModelName", config.customModelName.trim())
            }.toString()

            val patchPayload = JSONObject().apply {
                put("spoken_text", "AI Runtime Config")
                put("feedback", payload)
                put("overall_score", 1)
            }
            val patchReq = Request.Builder()
                .url("$supabaseUrl/rest/v1/speaking_evaluations?student_id=eq.NOVA_CONFIG_SYNC&target_phrase=eq.ai_runtime_config")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .addHeader("Prefer", "return=representation")
                .patch(patchPayload.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(patchReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty().trim()
                    if (body.startsWith("[") && body != "[]") {
                        return@withContext true
                    }
                }
            }

            cleanSyncRows("NOVA_CONFIG_SYNC", "ai_runtime_config")
            val evalObj = JSONObject().apply {
                put("student_id", "NOVA_CONFIG_SYNC")
                put("target_phrase", "ai_runtime_config")
                put("spoken_text", "AI Runtime Config")
                put("feedback", payload)
                put("pronunciation_score", 1)
                put("fluency_score", 1)
                put("grammar_score", 1)
                put("vocabulary_score", 1)
                put("overall_score", 1)
            }
            val postReq = Request.Builder()
                .url("$supabaseUrl/rest/v1/speaking_evaluations")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .post(evalObj.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(postReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    recordError("saveAiRuntimeConfig", resp.code, resp.body?.string().orEmpty())
                }
                return@withContext resp.isSuccessful
            }
        } catch (e: Exception) {
            recordException("saveAiRuntimeConfig", e)
            false
        }
    }

    suspend fun fetchAiRuntimeConfig(): AiRuntimeConfig? = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext null
        try {
            val req = Request.Builder()
                .url("$supabaseUrl/rest/v1/speaking_evaluations?student_id=eq.NOVA_CONFIG_SYNC&target_phrase=eq.ai_runtime_config&select=feedback&limit=1")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .get()
                .build()

            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val arr = JSONArray(resp.body?.string().orEmpty().ifBlank { "[]" })
                    if (arr.length() > 0) {
                        val fb = arr.getJSONObject(0).optString("feedback", "")
                        if (fb.isNotBlank()) {
                            val obj = JSONObject(fb)
                            val provider = obj.optString("providerType", "").trim()
                            val model = obj.optString("activeModel", "").trim()
                            val customModel = obj.optString("customModelName", "").trim()
                            if (provider.isNotBlank() || model.isNotBlank() || customModel.isNotBlank()) {
                                return@withContext AiRuntimeConfig(
                                    providerType = provider,
                                    activeModel = model,
                                    customModelName = customModel
                                )
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            recordException("fetchAiRuntimeConfig", e)
        }
        null
    }

    suspend fun deleteSpeakingPrompt(promptId: String): Boolean = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext false
        var success = false
        val encodedPromptId = try { java.net.URLEncoder.encode(promptId, "UTF-8") } catch (_: Exception) { promptId }

        try {
            val request = Request.Builder()
                .url("$supabaseUrl/rest/v1/speaking_prompts?id=eq.$encodedPromptId")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .delete()
                .build()

            client.newCall(request).execute().use {
                if (it.isSuccessful) success = true
            }
        } catch (_: Exception) {}

        try {
            cleanSyncRows("PROMPT_SYNC", promptId)
            success = true
        } catch (_: Exception) {}

        success
    }

    // =========================================================================
    // MCQ ONLINE EXAMS & QUESTIONS SYNC
    // =========================================================================

    suspend fun saveExam(exam: Exam): Boolean = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext false
        var savedInPrimary = false
        var savedInFallback = false
        val encodedId = try { java.net.URLEncoder.encode(exam.id, "UTF-8") } catch (_: Exception) { exam.id }

        val qArr = JSONArray()
        for (q in exam.questions) {
            val qObj = JSONObject().apply {
                put("id", q.id)
                put("question", q.question)
                val optArr = JSONArray()
                q.options.forEach { optArr.put(it) }
                put("options", optArr)
                put("correctOptionIndex", q.correctOptionIndex)
                put("correct_option_index", q.correctOptionIndex)
                put("marks", q.marks)
                put("explanation", q.explanation)
                put("questionType", q.questionType.name)
                put("question_type", q.questionType.name)
                put("expectedAnswer", q.expectedAnswer)
                put("expected_answer", q.expectedAnswer)
            }
            qArr.put(qObj)
        }

        // Clean snake_case payload for primary `exams` table (no camelCase duplicates or invalid TIMESTAMPTZ strings)
        val primaryExamObj = JSONObject().apply {
            put("id", exam.id)
            put("title", exam.title)
            put("description", exam.description)
            put("teacher_name", exam.teacherName)
            put("target_class", exam.targetClass)
            put("subject_category", exam.subjectCategory)
            put("duration_minutes", exam.durationMinutes)
            put("total_marks", exam.totalMarks)
            put("passing_percentage", exam.passingPercentage)
            put("due_date", exam.dueDate)
            put("is_published", exam.isPublished)
            put("questions", qArr)
            put("available_from_millis", exam.availableFromMillis)
            put("available_until_millis", exam.availableUntilMillis)
            put("auto_declare_results", exam.autoDeclareResults)
            put("results_declared", exam.resultsDeclared)
            put("results_declared_at_millis", exam.resultsDeclaredAtMillis)
        }

        val examSyncObj = JSONObject().apply {
            put("id", exam.id)
            put("title", exam.title)
            put("description", exam.description)
            put("teacher_name", exam.teacherName)
            put("teacherName", exam.teacherName)
            put("target_class", exam.targetClass)
            put("targetClass", exam.targetClass)
            put("subject_category", exam.subjectCategory)
            put("subjectCategory", exam.subjectCategory)
            put("duration_minutes", exam.durationMinutes)
            put("durationMinutes", exam.durationMinutes)
            put("total_marks", exam.totalMarks)
            put("totalMarks", exam.totalMarks)
            put("passing_percentage", exam.passingPercentage)
            put("passingPercentage", exam.passingPercentage)
            put("created_at", exam.createdAt)
            put("createdAt", exam.createdAt)
            put("due_date", exam.dueDate)
            put("dueDate", exam.dueDate)
            put("is_published", exam.isPublished)
            put("isPublished", exam.isPublished)
            put("questions", qArr)
            put("availableFromMillis", exam.availableFromMillis)
            put("available_from_millis", exam.availableFromMillis)
            put("availableUntilMillis", exam.availableUntilMillis)
            put("available_until_millis", exam.availableUntilMillis)
            put("autoDeclareResults", exam.autoDeclareResults)
            put("auto_declare_results", exam.autoDeclareResults)
            put("resultsDeclared", exam.resultsDeclared)
            put("results_declared", exam.resultsDeclared)
            put("resultsDeclaredAtMillis", exam.resultsDeclaredAtMillis)
            put("results_declared_at_millis", exam.resultsDeclaredAtMillis)
        }

        // 1. Try primary exams table
        try {
            val patchReq = Request.Builder()
                .url("$supabaseUrl/rest/v1/exams?id=eq.$encodedId")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .addHeader("Prefer", "return=representation")
                .patch(primaryExamObj.toString().toRequestBody("application/json".toMediaType()))
                .build()

            var patched = false
            client.newCall(patchReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string() ?: ""
                    if (body.trim().startsWith("[") && body.trim() != "[]") {
                        patched = true
                        savedInPrimary = true
                    }
                }
            }

            if (!patched) {
                val postReq = Request.Builder()
                    .url("$supabaseUrl/rest/v1/exams")
                    .addHeader("apikey", supabaseAnonKey)
                    .addHeader("Authorization", "Bearer $supabaseAnonKey")
                    .addHeader("Prefer", "resolution=merge-duplicates")
                    .post(primaryExamObj.toString().toRequestBody("application/json".toMediaType()))
                    .build()

                client.newCall(postReq).execute().use { resp ->
                    if (resp.isSuccessful) {
                        savedInPrimary = true
                    } else {
                        recordError("saveExam(primary)", resp.code, resp.body?.string().orEmpty())
                    }
                }
            }
        } catch (e: Exception) {
            recordException("saveExam(primary)", e)
        }

        // 2. Always sync to speaking_evaluations
        try {
            val patchPayload = JSONObject().apply {
                put("spoken_text", exam.title)
                put("feedback", examSyncObj.toString())
                put("overall_score", exam.passingPercentage)
            }

            val patchReq = Request.Builder()
                .url("$supabaseUrl/rest/v1/speaking_evaluations?student_id=eq.EXAM_SYNC&target_phrase=eq.$encodedId")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .addHeader("Prefer", "return=representation")
                .patch(patchPayload.toString().toRequestBody("application/json".toMediaType()))
                .build()

            var patched = false
            client.newCall(patchReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string() ?: ""
                    if (body.trim().startsWith("[") && body.trim() != "[]") {
                        patched = true
                        savedInFallback = true
                    }
                }
            }

            if (!patched) {
                cleanSyncRows("EXAM_SYNC", exam.id)

                val evalObj = JSONObject().apply {
                    put("student_id", "EXAM_SYNC")
                    put("target_phrase", exam.id)
                    put("spoken_text", exam.title)
                    put("feedback", examSyncObj.toString())
                    put("pronunciation_score", 100)
                    put("fluency_score", 100)
                    put("grammar_score", 100)
                    put("vocabulary_score", 100)
                    put("overall_score", exam.passingPercentage)
                }

                val postReq = Request.Builder()
                    .url("$supabaseUrl/rest/v1/speaking_evaluations")
                    .addHeader("apikey", supabaseAnonKey)
                    .addHeader("Authorization", "Bearer $supabaseAnonKey")
                    .post(evalObj.toString().toRequestBody("application/json".toMediaType()))
                    .build()

                client.newCall(postReq).execute().use { resp ->
                    if (resp.isSuccessful) savedInFallback = true
                }
            }
        } catch (_: Exception) {}

        savedInPrimary || savedInFallback
    }

    suspend fun deleteExam(examId: String): Boolean = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext false
        var success = false
        val encodedId = try { java.net.URLEncoder.encode(examId, "UTF-8") } catch (_: Exception) { examId }

        try {
            val req = Request.Builder()
                .url("$supabaseUrl/rest/v1/exams?id=eq.$encodedId")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .delete()
                .build()
            client.newCall(req).execute().use {
                if (it.isSuccessful) success = true
            }
        } catch (_: Exception) {}

        try {
            cleanSyncRows("EXAM_SYNC", examId)
            success = true
        } catch (_: Exception) {}

        success
    }

    suspend fun fetchExams(): List<Exam> = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext emptyList()
        val list = mutableListOf<Exam>()
        val seenIds = mutableSetOf<String>()

        fun optNonBlankText(obj: JSONObject, key1: String, key2: String = "", default: String = ""): String {
            val v1 = if (obj.has(key1) && !obj.isNull(key1)) obj.optString(key1, "").trim() else ""
            if (v1.isNotEmpty() && !v1.equals("null", ignoreCase = true)) return v1
            if (key2.isNotEmpty()) {
                val v2 = if (obj.has(key2) && !obj.isNull(key2)) obj.optString(key2, "").trim() else ""
                if (v2.isNotEmpty() && !v2.equals("null", ignoreCase = true)) return v2
            }
            return default
        }

        fun parseExamJson(obj: JSONObject, fallbackId: String = ""): Exam? {
            val id = optNonBlankText(obj, "id", default = fallbackId.trim()).ifBlank { return null }
            val qArr = obj.optJSONArray("questions")
            val questions = mutableListOf<ExamQuestion>()
            if (qArr != null) {
                for (j in 0 until qArr.length()) {
                    val qObj = qArr.getJSONObject(j)
                    val optArr = qObj.optJSONArray("options")
                    val options = mutableListOf<String>()
                    if (optArr != null) {
                        for (k in 0 until optArr.length()) options.add(optArr.getString(k))
                    }
                    val qTypeRaw = qObj.optString("questionType", qObj.optString("question_type", "MCQ")).uppercase()
                    val qType = if (qTypeRaw == ExamQuestionType.LONG_ANSWER.name) {
                        ExamQuestionType.LONG_ANSWER
                    } else {
                        ExamQuestionType.MCQ
                    }
                    questions.add(
                        ExamQuestion(
                            id = qObj.optString("id", "q_$j"),
                            question = qObj.optString("question", ""),
                            options = options,
                            correctOptionIndex = if (qObj.has("correctOptionIndex")) qObj.optInt("correctOptionIndex", 0) else qObj.optInt("correct_option_index", 0),
                            marks = qObj.optInt("marks", 5),
                            explanation = qObj.optString("explanation", ""),
                            questionType = qType,
                            expectedAnswer = qObj.optString("expectedAnswer", qObj.optString("expected_answer", ""))
                        )
                    )
                }
            }
            val parsedAutoDeclare = when {
                obj.has("autoDeclareResults") -> obj.optBoolean("autoDeclareResults", true)
                obj.has("auto_declare_results") -> obj.optBoolean("auto_declare_results", true)
                else -> true
            }
            val parsedResultsDeclared = when {
                obj.has("resultsDeclared") -> obj.optBoolean("resultsDeclared", parsedAutoDeclare)
                obj.has("results_declared") -> obj.optBoolean("results_declared", parsedAutoDeclare)
                else -> parsedAutoDeclare
            }
            val parsedResultsDeclaredAt = when {
                obj.has("resultsDeclaredAtMillis") -> obj.optLong("resultsDeclaredAtMillis", 0L)
                obj.has("results_declared_at_millis") -> obj.optLong("results_declared_at_millis", 0L)
                else -> 0L
            }
            return Exam(
                id = id,
                title = obj.optString("title", "Exam"),
                description = obj.optString("description", ""),
                teacherName = obj.optString("teacherName", obj.optString("teacher_name", "Faculty")),
                targetClass = obj.optString("targetClass", obj.optString("target_class", AcademicClasses.DEFAULT_CLASS)),
                subjectCategory = obj.optString("subjectCategory", obj.optString("subject_category", "English Grammar")),
                durationMinutes = if (obj.has("durationMinutes")) obj.optInt("durationMinutes", 15) else obj.optInt("duration_minutes", 15),
                totalMarks = if (obj.has("totalMarks")) obj.optInt("totalMarks", 50) else obj.optInt("total_marks", 50),
                passingPercentage = if (obj.has("passingPercentage")) obj.optInt("passingPercentage", 60) else obj.optInt("passing_percentage", 60),
                questions = questions,
                createdAt = obj.optString("createdAt", obj.optString("created_at", "Nov 2026")),
                dueDate = obj.optString("dueDate", obj.optString("due_date", "Tomorrow, 6 PM")),
                isPublished = if (obj.has("isPublished")) obj.optBoolean("isPublished", true) else obj.optBoolean("is_published", true),
                availableFromMillis = if (obj.has("availableFromMillis")) obj.optLong("availableFromMillis", 0L) else obj.optLong("available_from_millis", 0L),
                availableUntilMillis = if (obj.has("availableUntilMillis")) obj.optLong("availableUntilMillis", 0L) else obj.optLong("available_until_millis", 0L),
                autoDeclareResults = parsedAutoDeclare,
                resultsDeclared = parsedResultsDeclared,
                resultsDeclaredAtMillis = parsedResultsDeclaredAt
            )
        }

        // 1. Try primary exams table with ordering and 1 lightweight retry for weak networks
        var primarySucceeded = false
        var primaryHasScheduleCols = true
        lastExamsFetchComplete = false
        var useOrder = true
        for (attempt in 0..1) {
            var shouldRetry = false
            val orderParam = if (useOrder) "&order=id.desc" else ""
            try {
                val req = Request.Builder()
                    .url("$supabaseUrl/rest/v1/exams?select=*$orderParam&limit=100")
                    .addHeader("apikey", supabaseAnonKey)
                    .addHeader("Authorization", "Bearer $supabaseAnonKey")
                    .get()
                    .build()

                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        primarySucceeded = true
                        val body = resp.body?.string() ?: ""
                        val array = JSONArray(body)
                        for (i in 0 until array.length()) {
                            val obj = array.getJSONObject(i)
                            if (!obj.has("available_from_millis") && !obj.has("availableFromMillis")) {
                                primaryHasScheduleCols = false
                            }
                            val exam = parseExamJson(obj)
                            if (exam != null && seenIds.add(exam.id)) {
                                list.add(exam)
                            }
                        }
                    } else if (resp.code == 400 && useOrder) {
                        useOrder = false
                        shouldRetry = true
                    }
                }
            } catch (_: IOException) {
                if (attempt == 0) shouldRetry = true
            } catch (_: Exception) {}
            if (primarySucceeded || !shouldRetry) break
        }

        // 2. Skip fallback channel when primary succeeded cleanly with schedule metadata
        // AND the lightweight EXAM_SYNC count probe does not reveal extra fallback exams
        if (primarySucceeded && list.isNotEmpty() && primaryHasScheduleCols) {
            val syncSig = try {
                fetchTableSignature(
                    tablePathWithFilter = "speaking_evaluations?student_id=eq.EXAM_SYNC",
                    keyColumn = "target_phrase",
                    orderParam = null
                )
            } catch (_: Exception) {
                null
            }
            val syncCount = syncSig?.substringBefore("|")?.toIntOrNull()
            if (syncCount == null || syncCount <= list.size) {
                lastExamsFetchComplete = true
                return@withContext list
            }
        }
        var fallbackSucceeded = false
        for (attempt in 0..1) {
            var shouldRetry = false
            try {
                val req = Request.Builder()
                    .url("$supabaseUrl/rest/v1/speaking_evaluations?student_id=eq.EXAM_SYNC&select=target_phrase,feedback&limit=200")
                    .addHeader("apikey", supabaseAnonKey)
                    .addHeader("Authorization", "Bearer $supabaseAnonKey")
                    .get()
                    .build()

                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        fallbackSucceeded = true
                        val body = resp.body?.string() ?: ""
                        val array = JSONArray(body)
                        for (i in 0 until array.length()) {
                            val row = array.getJSONObject(i)
                            val feedback = row.optString("feedback", "")
                            val targetId = row.optString("target_phrase", "")
                            if (feedback.isNotBlank()) {
                                try {
                                    val obj = JSONObject(feedback)
                                    val exam = parseExamJson(obj, targetId)
                                    if (exam != null) {
                                        if (seenIds.add(exam.id)) {
                                            list.add(exam)
                                        } else {
                                            val existingIdx = list.indexOfFirst { it.id == exam.id }
                                            if (existingIdx >= 0) {
                                                list[existingIdx] = exam
                                            }
                                        }
                                    }
                                } catch (_: Exception) {}
                            }
                        }
                    }
                }
            } catch (_: IOException) {
                if (attempt == 0) shouldRetry = true
            } catch (_: Exception) {}
            if (fallbackSucceeded || !shouldRetry) break
        }

        lastExamsFetchComplete = primarySucceeded || fallbackSucceeded
        list
    }

    suspend fun saveExamSubmission(submission: ExamSubmission): Boolean = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext false
        var saved = false
        val encodedSubId = try { java.net.URLEncoder.encode(submission.id, "UTF-8") } catch (_: Exception) { submission.id }

        val answersObj = JSONObject()
        submission.selectedAnswers.forEach { (k, v) -> answersObj.put(k, v) }

        val writtenObj = JSONObject()
        submission.writtenAnswers.forEach { (k, v) -> writtenObj.put(k, v) }

        val longScoresObj = JSONObject()
        submission.longAnswerScores.forEach { (k, v) -> longScoresObj.put(k, v) }

        // Clean snake_case payload for primary `exam_submissions` table (no camelCase duplicates or invalid TIMESTAMPTZ strings)
        val primarySubObj = JSONObject().apply {
            put("id", submission.id)
            put("exam_id", submission.examId)
            put("exam_title", submission.examTitle)
            put("student_id", submission.studentId)
            put("student_name", submission.studentName)
            put("student_class", submission.studentClass)
            put("student_avatar", submission.studentAvatar)
            put("selected_answers", answersObj)
            put("written_answers", writtenObj)
            put("long_answer_scores", longScoresObj)
            put("grading_status", submission.gradingStatus)
            put("teacher_feedback", submission.teacherFeedback)
            put("score_obtained", submission.scoreObtained)
            put("total_marks", submission.totalMarks)
            put("percentage", submission.percentage)
            put("is_passed", submission.isPassed)
            put("grade", submission.grade)
            put("performance_title", submission.performanceTitle)
            put("time_taken_seconds", submission.timeTakenSeconds)
            put("certificate_id", submission.certificateId)
        }

        val subSyncObj = JSONObject().apply {
            put("id", submission.id)
            put("exam_id", submission.examId)
            put("examId", submission.examId)
            put("exam_title", submission.examTitle)
            put("examTitle", submission.examTitle)
            put("student_id", submission.studentId)
            put("studentId", submission.studentId)
            put("student_name", submission.studentName)
            put("studentName", submission.studentName)
            put("student_class", submission.studentClass)
            put("studentClass", submission.studentClass)
            put("student_avatar", submission.studentAvatar)
            put("studentAvatar", submission.studentAvatar)
            put("selected_answers", answersObj)
            put("selectedAnswers", answersObj)
            put("score_obtained", submission.scoreObtained)
            put("scoreObtained", submission.scoreObtained)
            put("total_marks", submission.totalMarks)
            put("totalMarks", submission.totalMarks)
            put("percentage", submission.percentage)
            put("is_passed", submission.isPassed)
            put("isPassed", submission.isPassed)
            put("grade", submission.grade)
            put("performance_title", submission.performanceTitle)
            put("performanceTitle", submission.performanceTitle)
            put("time_taken_seconds", submission.timeTakenSeconds)
            put("timeTakenSeconds", submission.timeTakenSeconds)
            put("completed_at", submission.completedAt)
            put("completedAt", submission.completedAt)
            put("certificate_id", submission.certificateId)
            put("certificateId", submission.certificateId)
            put("writtenAnswers", writtenObj)
            put("written_answers", writtenObj)
            put("longAnswerScores", longScoresObj)
            put("long_answer_scores", longScoresObj)
            put("gradingStatus", submission.gradingStatus)
            put("grading_status", submission.gradingStatus)
            put("teacherFeedback", submission.teacherFeedback)
            put("teacher_feedback", submission.teacherFeedback)
        }

        // Clean minimal core payload fallback for older `exam_submissions` schemas without written/grading columns
        val coreSubObj = JSONObject().apply {
            put("id", submission.id)
            put("exam_id", submission.examId)
            put("exam_title", submission.examTitle)
            put("student_id", submission.studentId)
            put("student_name", submission.studentName)
            put("student_class", submission.studentClass)
            put("student_avatar", submission.studentAvatar)
            put("selected_answers", answersObj)
            put("score_obtained", submission.scoreObtained)
            put("total_marks", submission.totalMarks)
            put("percentage", submission.percentage)
            put("is_passed", submission.isPassed)
            put("grade", submission.grade)
            put("performance_title", submission.performanceTitle)
            put("time_taken_seconds", submission.timeTakenSeconds)
            put("certificate_id", submission.certificateId)
        }

        try {
            fun patchPrimary(payload: JSONObject): Boolean {
                val patchReq = Request.Builder()
                    .url("$supabaseUrl/rest/v1/exam_submissions?id=eq.$encodedSubId")
                    .addHeader("apikey", supabaseAnonKey)
                    .addHeader("Authorization", "Bearer $supabaseAnonKey")
                    .addHeader("Prefer", "return=representation")
                    .patch(payload.toString().toRequestBody("application/json".toMediaType()))
                    .build()
                return client.newCall(patchReq).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val body = resp.body?.string() ?: ""
                        body.trim().startsWith("[") && body.trim() != "[]"
                    } else false
                }
            }

            fun postPrimary(payload: JSONObject): Pair<Int, String> {
                val postReq = Request.Builder()
                    .url("$supabaseUrl/rest/v1/exam_submissions?on_conflict=id")
                    .addHeader("apikey", supabaseAnonKey)
                    .addHeader("Authorization", "Bearer $supabaseAnonKey")
                    .addHeader("Prefer", "resolution=merge-duplicates")
                    .post(payload.toString().toRequestBody("application/json".toMediaType()))
                    .build()
                return client.newCall(postReq).execute().use { resp ->
                    resp.code to resp.body?.string().orEmpty()
                }
            }

            var patched = patchPrimary(primarySubObj)
            if (patched) {
                saved = true
            } else {
                var (code, body) = postPrimary(primarySubObj)
                if (code in 200..299) {
                    saved = true
                } else if (code == 400) {
                    recordError("saveExamSubmission(primary)", code, body)
                    patched = patchPrimary(coreSubObj)
                    if (patched) {
                        saved = true
                    } else {
                        val retry = postPrimary(coreSubObj)
                        code = retry.first
                        body = retry.second
                        if (code in 200..299) {
                            saved = true
                        } else {
                            recordError("saveExamSubmission(core)", code, body)
                        }
                    }
                } else {
                    recordError("saveExamSubmission(primary)", code, body)
                }
            }
        } catch (e: Exception) {
            recordException("saveExamSubmission(primary)", e)
        }

        try {
            val patchPayload = JSONObject().apply {
                put("spoken_text", submission.examId)
                put("feedback", subSyncObj.toString())
                put("overall_score", submission.percentage)
            }
            val patchSyncReq = Request.Builder()
                .url("$supabaseUrl/rest/v1/speaking_evaluations?student_id=eq.SUBMISSION_SYNC&target_phrase=eq.$encodedSubId")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .addHeader("Prefer", "return=representation")
                .patch(patchPayload.toString().toRequestBody("application/json".toMediaType()))
                .build()

            var syncPatched = false
            client.newCall(patchSyncReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string() ?: ""
                    if (body.trim().startsWith("[") && body.trim() != "[]") {
                        syncPatched = true
                        saved = true
                    }
                }
            }

            if (!syncPatched) {
                cleanSyncRows("SUBMISSION_SYNC", submission.id)
                val evalObj = JSONObject().apply {
                    put("student_id", "SUBMISSION_SYNC")
                    put("target_phrase", submission.id)
                    put("spoken_text", submission.examId)
                    put("feedback", subSyncObj.toString())
                    put("pronunciation_score", 100)
                    put("fluency_score", 100)
                    put("grammar_score", 100)
                    put("vocabulary_score", 100)
                    put("overall_score", submission.percentage)
                }
                val postReq = Request.Builder()
                    .url("$supabaseUrl/rest/v1/speaking_evaluations")
                    .addHeader("apikey", supabaseAnonKey)
                    .addHeader("Authorization", "Bearer $supabaseAnonKey")
                    .post(evalObj.toString().toRequestBody("application/json".toMediaType()))
                    .build()
                client.newCall(postReq).execute().use { resp ->
                    if (resp.isSuccessful) {
                        saved = true
                    } else {
                        recordError("saveExamSubmission(sync)", resp.code, resp.body?.string().orEmpty())
                    }
                }
            }
        } catch (e: Exception) {
            recordException("saveExamSubmission(sync)", e)
        }

        saved
    }

    suspend fun fetchExamSubmissions(
        studentIdFilter: String? = null,
        studentNameFilter: String? = null
    ): List<ExamSubmission> = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext emptyList()
        val list = mutableListOf<ExamSubmission>()
        val seenIds = mutableSetOf<String>()

        fun optNonBlankText(obj: JSONObject, key1: String, key2: String = "", default: String = ""): String {
            val v1 = if (obj.has(key1) && !obj.isNull(key1)) obj.optString(key1, "").trim() else ""
            if (v1.isNotEmpty() && !v1.equals("null", ignoreCase = true)) return v1
            if (key2.isNotEmpty()) {
                val v2 = if (obj.has(key2) && !obj.isNull(key2)) obj.optString(key2, "").trim() else ""
                if (v2.isNotEmpty() && !v2.equals("null", ignoreCase = true)) return v2
            }
            return default
        }

        fun parseSubJson(obj: JSONObject, fallbackId: String = "", fallbackExamId: String = ""): ExamSubmission? {
            val id = optNonBlankText(obj, "id", default = fallbackId.trim()).ifBlank { return null }
            val examId = optNonBlankText(obj, "examId", "exam_id", default = fallbackExamId.trim()).ifBlank { return null }
            val ansObj = obj.optJSONObject("selected_answers") ?: obj.optJSONObject("selectedAnswers")
            val answers = mutableMapOf<String, Int>()
            if (ansObj != null) {
                ansObj.keys().forEach { k -> answers[k] = ansObj.optInt(k, 0) }
            }
            val writtenObj = obj.optJSONObject("written_answers") ?: obj.optJSONObject("writtenAnswers")
            val writtenAnswers = mutableMapOf<String, String>()
            if (writtenObj != null) {
                writtenObj.keys().forEach { k -> writtenAnswers[k] = writtenObj.optString(k, "") }
            }
            val longScoresObj = obj.optJSONObject("long_answer_scores") ?: obj.optJSONObject("longAnswerScores")
            val longAnswerScores = mutableMapOf<String, Int>()
            if (longScoresObj != null) {
                longScoresObj.keys().forEach { k -> longAnswerScores[k] = longScoresObj.optInt(k, 0) }
            }
            return ExamSubmission(
                id = id,
                examId = examId,
                examTitle = optNonBlankText(obj, "examTitle", "exam_title"),
                studentId = optNonBlankText(obj, "studentId", "student_id"),
                studentName = optNonBlankText(obj, "studentName", "student_name"),
                studentClass = optNonBlankText(obj, "studentClass", "student_class", "Class 10"),
                studentAvatar = optNonBlankText(obj, "studentAvatar", "student_avatar", "🎓"),
                selectedAnswers = answers,
                writtenAnswers = writtenAnswers,
                longAnswerScores = longAnswerScores,
                gradingStatus = optNonBlankText(obj, "gradingStatus", "grading_status", "AUTO_GRADED"),
                teacherFeedback = optNonBlankText(obj, "teacherFeedback", "teacher_feedback"),
                scoreObtained = if (obj.has("scoreObtained")) obj.optInt("scoreObtained", 0) else obj.optInt("score_obtained", 0),
                totalMarks = if (obj.has("totalMarks")) obj.optInt("totalMarks", 50) else obj.optInt("total_marks", 50),
                percentage = obj.optInt("percentage", 0),
                isPassed = if (obj.has("isPassed")) obj.optBoolean("isPassed", false) else obj.optBoolean("is_passed", false),
                grade = ExamSubmission.normalizeGrade(
                    rawGrade = optNonBlankText(obj, "grade", default = "B"),
                    percentage = obj.optInt("percentage", 0),
                    isPassed = if (obj.has("isPassed")) obj.optBoolean("isPassed", false) else obj.optBoolean("is_passed", false)
                ),
                performanceTitle = optNonBlankText(obj, "performanceTitle", "performance_title", "Academic Distinction"),
                timeTakenSeconds = if (obj.has("timeTakenSeconds")) obj.optInt("timeTakenSeconds", 0) else obj.optInt("time_taken_seconds", 0),
                completedAt = optNonBlankText(obj, "completedAt", "completed_at", "Today"),
                certificateId = optNonBlankText(obj, "certificateId", "certificate_id", "SPK-EXM-0000")
            )
        }

        fun getJsonArrayWithFallback(primaryUrl: String, fallbackUrl: String): JSONArray? {
            for (url in listOf(primaryUrl, fallbackUrl)) {
                val req = Request.Builder()
                    .url(url)
                    .addHeader("apikey", supabaseAnonKey)
                    .addHeader("Authorization", "Bearer $supabaseAnonKey")
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        return JSONArray(resp.body?.string().orEmpty().ifBlank { "[]" })
                    }
                }
            }
            return null
        }

        val cleanStudentId = studentIdFilter?.trim().orEmpty().replace(Regex("[,()]"), "")
        val cleanStudentName = studentNameFilter?.trim().orEmpty().replace(Regex("[,()]"), "")
        val hasStudentScope = cleanStudentId.isNotBlank() || cleanStudentName.isNotBlank()
        val primaryScopeFilter = when {
            cleanStudentId.isNotBlank() && cleanStudentName.isNotBlank() ->
                "&or=(student_id.eq.${encodeQueryParam(cleanStudentId)},student_name.ilike.${encodeQueryParam(cleanStudentName)})"
            cleanStudentId.isNotBlank() -> "&student_id=eq.${encodeQueryParam(cleanStudentId)}"
            cleanStudentName.isNotBlank() -> "&student_name=ilike.${encodeQueryParam(cleanStudentName)}"
            else -> ""
        }
        val rowLimit = if (hasStudentScope) 40 else 200

        var primarySucceeded = false
        var primaryHasGradingCol = true
        lastExamSubmissionsFetchComplete = false
        try {
            val array = getJsonArrayWithFallback(
                primaryUrl = "$supabaseUrl/rest/v1/exam_submissions?select=*$primaryScopeFilter&order=completed_at.desc.nullslast&limit=$rowLimit",
                fallbackUrl = "$supabaseUrl/rest/v1/exam_submissions?select=*$primaryScopeFilter&limit=$rowLimit"
            )
            if (array != null) {
                primarySucceeded = true
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    if (!obj.has("grading_status") && !obj.has("gradingStatus")) {
                        primaryHasGradingCol = false
                    }
                    val sub = parseSubJson(obj)
                    if (sub != null && seenIds.add(sub.id)) list.add(sub)
                }
            }
        } catch (_: Exception) {}

        // Never fall back to downloading all students' SUBMISSION_SYNC rows just because a student has 0 submissions
        if (primarySucceeded && primaryHasGradingCol) {
            lastExamSubmissionsFetchComplete = true
            return@withContext list
        }
        var fallbackSucceeded = false
        try {
            val array = getJsonArrayWithFallback(
                primaryUrl = "$supabaseUrl/rest/v1/speaking_evaluations?student_id=eq.SUBMISSION_SYNC&select=target_phrase,spoken_text,feedback&order=created_at.desc&limit=$rowLimit",
                fallbackUrl = "$supabaseUrl/rest/v1/speaking_evaluations?student_id=eq.SUBMISSION_SYNC&select=target_phrase,spoken_text,feedback&limit=$rowLimit"
            )
            if (array != null) {
                fallbackSucceeded = true
                for (i in 0 until array.length()) {
                    val row = array.getJSONObject(i)
                    val feedback = row.optString("feedback", "")
                    val targetId = row.optString("target_phrase", "")
                    val spokenExamId = row.optString("spoken_text", "")
                    if (feedback.isNotBlank()) {
                        try {
                            val obj = JSONObject(feedback)
                            val sub = parseSubJson(obj, targetId, spokenExamId)
                            if (sub != null) {
                                if (seenIds.add(sub.id)) {
                                    list.add(sub)
                                } else {
                                    val existingIdx = list.indexOfFirst { it.id == sub.id }
                                    if (existingIdx >= 0) {
                                        val existing = list[existingIdx]
                                        val existingIsGraded = existing.gradingStatus == "GRADED" && sub.gradingStatus != "GRADED"
                                        if (!existingIsGraded) {
                                            list[existingIdx] = sub
                                        }
                                    }
                                }
                            }
                        } catch (_: Exception) {}
                    }
                }
            }
        } catch (_: Exception) {}

        lastExamSubmissionsFetchComplete = primarySucceeded || fallbackSucceeded
        list
    }

    suspend fun deleteStudentExamSubmissions(
        studentId: String,
        studentName: String,
        clearedSubmissionIds: List<String> = emptyList()
    ): Boolean = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext false
        var anyDeleted = false
        try {
            val cleanId = studentId.trim()
            if (cleanId.isNotEmpty()) {
                val encodedId = java.net.URLEncoder.encode(cleanId, "UTF-8")
                val reqById = Request.Builder()
                    .url("$supabaseUrl/rest/v1/exam_submissions?student_id=eq.$encodedId")
                    .addHeader("apikey", supabaseAnonKey)
                    .addHeader("Authorization", "Bearer $supabaseAnonKey")
                    .delete()
                    .build()
                client.newCall(reqById).execute().use { resp ->
                    if (resp.isSuccessful) anyDeleted = true
                }
            }
            val cleanName = studentName.trim()
            if (cleanName.isNotEmpty()) {
                val encodedName = java.net.URLEncoder.encode(cleanName, "UTF-8")
                val reqByName = Request.Builder()
                    .url("$supabaseUrl/rest/v1/exam_submissions?student_name=eq.$encodedName")
                    .addHeader("apikey", supabaseAnonKey)
                    .addHeader("Authorization", "Bearer $supabaseAnonKey")
                    .delete()
                    .build()
                client.newCall(reqByName).execute().use { resp ->
                    if (resp.isSuccessful) anyDeleted = true
                }
            }
            clearedSubmissionIds.forEach { subId ->
                if (subId.isNotBlank()) {
                    cleanSyncRows("SUBMISSION_SYNC", subId)
                    val encodedSubId = java.net.URLEncoder.encode(subId, "UTF-8")
                    val reqBySubId = Request.Builder()
                        .url("$supabaseUrl/rest/v1/exam_submissions?id=eq.$encodedSubId")
                        .addHeader("apikey", supabaseAnonKey)
                        .addHeader("Authorization", "Bearer $supabaseAnonKey")
                        .delete()
                        .build()
                    client.newCall(reqBySubId).execute().use { resp ->
                        if (resp.isSuccessful) anyDeleted = true
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("SupabaseService", "Error deleting student exam submissions: ${e.message}")
        }
        anyDeleted
    }

    // =========================================================================
    // ENGLISH ADVENTURE PROGRESSION
    // =========================================================================

    suspend fun syncAdventureProgress(
        studentId: String,
        currentWorld: String,
        completedLevels: Int,
        totalStars: Int,
        totalCoins: Int,
        totalXp: Int
    ): Boolean = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext false
        try {
            val jsonPayload = JSONObject().apply {
                put("student_id", studentId)
                put("current_world", currentWorld)
                put("completed_levels", completedLevels)
                put("total_stars", totalStars)
                put("total_coins", totalCoins)
                put("total_xp", totalXp)
                put("last_updated", "now()")
            }.toString()

            val request = Request.Builder()
                .url("$supabaseUrl/rest/v1/student_adventure_progress")
                .addHeader("apikey", supabaseAnonKey)
                .addHeader("Authorization", "Bearer $supabaseAnonKey")
                .addHeader("Prefer", "resolution=merge-duplicates")
                .post(jsonPayload.toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                response.isSuccessful
            }
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        private val INVISIBLE_CHARS_REGEX = Regex("[\\u200B-\\u200D\\uFEFF]")

        fun stripInvisibleChars(raw: String?): String {
            if (raw.isNullOrEmpty()) return ""
            return raw.replace('\u00A0', ' ').replace(INVISIBLE_CHARS_REGEX, "")
        }

        fun normalizeIdentifier(raw: String?): String {
            return stripInvisibleChars(raw).trim().lowercase()
        }

        private fun pinOrTrim(raw: String): String = stripInvisibleChars(raw).trim()

        /**
         * Parses an ISO-8601 / Postgres timestamptz string into epoch millis safely across minSdk 24+.
         */
        fun parseIsoTimestampMillis(raw: String?): Long {
            val clean = raw?.trim().orEmpty()
            if (clean.isBlank()) return 0L
            var normalized = clean.replace(' ', 'T')
            if (normalized.endsWith("Z", ignoreCase = true)) {
                normalized = normalized.dropLast(1) + "+0000"
            } else {
                normalized = normalized.replace(Regex("([+-]\\d{2}):(\\d{2})$"), "$1$2")
                normalized = normalized.replace(Regex("([+-]\\d{2})$"), "$100")
            }
            val fracRegex = Regex("\\.(\\d+)")
            normalized = fracRegex.replace(normalized) { m ->
                val digits = m.groupValues[1]
                "." + digits.padEnd(3, '0').take(3)
            }
            val patterns = listOf(
                "yyyy-MM-dd'T'HH:mm:ss.SSSZ",
                "yyyy-MM-dd'T'HH:mm:ssZ",
                "yyyy-MM-dd'T'HH:mm:ss.SSS",
                "yyyy-MM-dd'T'HH:mm:ss",
                "yyyy-MM-dd"
            )
            for (pattern in patterns) {
                try {
                    val sdf = java.text.SimpleDateFormat(pattern, java.util.Locale.US)
                    sdf.timeZone = java.util.TimeZone.getTimeZone("UTC")
                    sdf.isLenient = true
                    val parsed = sdf.parse(normalized)
                    if (parsed != null) return parsed.time
                } catch (_: Exception) {
                }
            }
            return 0L
        }

        /**
         * Determines whether a live account row is genuinely deleted by cloud tombstones.
         * Stale email tombstones left behind after re-registration (e.g. when RLS blocks DELETE
         * on speaking_evaluations) must NOT hide a newly created active account.
         */
        fun isAccountDeletedByTombstones(
            idKey: String,
            emailKey: String,
            accountCreatedAtMillis: Long,
            tombstoneTimestamps: Map<String, Long>
        ): Boolean {
            if (tombstoneTimestamps.isEmpty()) return false
            val idTombstoneTime = tombstoneTimestamps[idKey]
            if (idTombstoneTime != null) {
                return if (idTombstoneTime > 0L && accountCreatedAtMillis > 0L) {
                    idTombstoneTime >= accountCreatedAtMillis - 1_000L
                } else {
                    true
                }
            }
            if (emailKey.isNotBlank()) {
                val emailTombstoneTime = tombstoneTimestamps[emailKey]
                if (emailTombstoneTime != null) {
                    return emailTombstoneTime > 0L &&
                        accountCreatedAtMillis > 0L &&
                        emailTombstoneTime > accountCreatedAtMillis + 1_000L
                }
            }
            return false
        }

        val SQL_SCHEMA_BLUEPRINT = """
            -- =========================================================
            -- Speakly Supabase PostgreSQL Schema & RLS Permissions
            -- Run this in your Supabase SQL Editor:
            -- =========================================================

            -- 1. Students / Learners Table
            CREATE TABLE IF NOT EXISTS students (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                email TEXT NOT NULL UNIQUE,
                batch TEXT DEFAULT 'Batch Alpha',
                security_pin TEXT NOT NULL,
                role TEXT DEFAULT 'STUDENT',
                xp_points INT DEFAULT 100,
                coins INT DEFAULT 50,
                is_active BOOLEAN DEFAULT TRUE,
                created_at TIMESTAMPTZ DEFAULT NOW()
            );

            -- 2. Faculty / Teachers Table
            CREATE TABLE IF NOT EXISTS teachers (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                email TEXT NOT NULL UNIQUE,
                department TEXT DEFAULT 'Spoken English Dept',
                security_pin TEXT NOT NULL,
                role TEXT DEFAULT 'TEACHER',
                is_active BOOLEAN DEFAULT TRUE,
                created_at TIMESTAMPTZ DEFAULT NOW()
            );

            -- 3. Student Progress Table
            CREATE TABLE IF NOT EXISTS student_progress (
                student_id TEXT PRIMARY KEY,
                xp_points INT DEFAULT 0,
                coins INT DEFAULT 0,
                speaking_score INT DEFAULT 0,
                completed_stages INT DEFAULT 0,
                last_active TIMESTAMPTZ DEFAULT NOW()
            );

            -- 4. Speaking Evaluations & Cloud Sync Table
            CREATE TABLE IF NOT EXISTS speaking_evaluations (
                id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                student_id TEXT,
                spoken_text TEXT,
                target_phrase TEXT,
                pronunciation_score INT,
                fluency_score INT,
                grammar_score INT,
                vocabulary_score INT,
                overall_score INT,
                feedback TEXT,
                created_at TIMESTAMPTZ DEFAULT NOW()
            );

            -- 5. Academic Assignments Table
            CREATE TABLE IF NOT EXISTS assignments (
                id TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                teacher_name TEXT,
                batch TEXT,
                due_date TEXT,
                instructions TEXT,
                max_points INT DEFAULT 100
            );

            -- 6. English & Assamese Vocabulary Words Table
            CREATE TABLE IF NOT EXISTS vocabulary_words (
                id TEXT PRIMARY KEY,
                word TEXT NOT NULL,
                phonetic TEXT,
                part_of_speech TEXT DEFAULT 'noun',
                meaning TEXT,
                example_sentence TEXT,
                category TEXT DEFAULT 'General',
                is_favorite BOOLEAN DEFAULT FALSE,
                is_mastered BOOLEAN DEFAULT FALSE,
                assamese_meaning TEXT,
                assamese_transliteration TEXT,
                syllables TEXT,
                coaching_tip TEXT,
                added_by_teacher TEXT,
                created_at TIMESTAMPTZ DEFAULT NOW()
            );

            -- 7. Game Challenges Table (Sentence Builder, Word Match, Missing Letters)
            CREATE TABLE IF NOT EXISTS game_challenges (
                id TEXT PRIMARY KEY,
                type TEXT NOT NULL,
                title_or_word TEXT NOT NULL,
                hint_or_meaning TEXT,
                category TEXT DEFAULT 'General',
                options JSONB,
                correct_index INT DEFAULT 0,
                extra_data TEXT,
                created_by TEXT DEFAULT 'Faculty',
                created_at TIMESTAMPTZ DEFAULT NOW()
            );

            -- 8. Pronunciation Drills Table
            CREATE TABLE IF NOT EXISTS pronunciation_drills (
                id TEXT PRIMARY KEY,
                word_or_sentence TEXT NOT NULL,
                ipa_phonetic TEXT,
                audio_focus TEXT,
                difficulty TEXT DEFAULT 'Medium',
                tips TEXT,
                created_by TEXT DEFAULT 'Faculty',
                created_at TIMESTAMPTZ DEFAULT NOW()
            );

            -- 9. AI Speaking Prompts Table
            CREATE TABLE IF NOT EXISTS speaking_prompts (
                id TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                category TEXT DEFAULT 'General',
                question TEXT NOT NULL,
                follow_up_tip TEXT,
                keywords JSONB,
                min_seconds INT DEFAULT 20,
                emoji TEXT DEFAULT '💬',
                difficulty_level TEXT DEFAULT 'Intermediate',
                milestone_turns INT DEFAULT 0,
                week_number INT DEFAULT 1,
                created_by TEXT DEFAULT 'Faculty',
                created_at TIMESTAMPTZ DEFAULT NOW()
            );

            -- 10. English Adventure Progress Table
            CREATE TABLE IF NOT EXISTS student_adventure_progress (
                student_id TEXT PRIMARY KEY,
                current_world TEXT,
                completed_levels INT DEFAULT 0,
                total_stars INT DEFAULT 0,
                total_coins INT DEFAULT 0,
                total_xp INT DEFAULT 0,
                last_updated TIMESTAMPTZ DEFAULT NOW()
            );

            -- 11. Online Exams Table
            CREATE TABLE IF NOT EXISTS exams (
                id TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                description TEXT,
                teacher_name TEXT,
                target_class TEXT DEFAULT 'Batch Alpha',
                subject_category TEXT DEFAULT 'English Grammar',
                duration_minutes INT DEFAULT 15,
                total_marks INT DEFAULT 50,
                passing_percentage INT DEFAULT 60,
                due_date TEXT,
                is_published BOOLEAN DEFAULT TRUE,
                questions JSONB DEFAULT '[]'::jsonb,
                available_from_millis BIGINT DEFAULT 0,
                available_until_millis BIGINT DEFAULT 0,
                auto_declare_results BOOLEAN DEFAULT TRUE,
                results_declared BOOLEAN DEFAULT TRUE,
                results_declared_at_millis BIGINT DEFAULT 0,
                created_at TIMESTAMPTZ DEFAULT NOW()
            );

            -- 12. Exam Submissions Table
            CREATE TABLE IF NOT EXISTS exam_submissions (
                id TEXT PRIMARY KEY,
                exam_id TEXT NOT NULL,
                exam_title TEXT,
                student_id TEXT NOT NULL,
                student_name TEXT,
                student_class TEXT,
                student_avatar TEXT DEFAULT '🎓',
                selected_answers JSONB DEFAULT '{}'::jsonb,
                written_answers JSONB DEFAULT '{}'::jsonb,
                long_answer_scores JSONB DEFAULT '{}'::jsonb,
                grading_status TEXT DEFAULT 'AUTO_GRADED',
                teacher_feedback TEXT DEFAULT '',
                score_obtained INT DEFAULT 0,
                total_marks INT DEFAULT 50,
                percentage INT DEFAULT 0,
                is_passed BOOLEAN DEFAULT FALSE,
                grade TEXT DEFAULT 'B',
                performance_title TEXT,
                time_taken_seconds INT DEFAULT 0,
                certificate_id TEXT,
                completed_at TIMESTAMPTZ DEFAULT NOW()
            );

            GRANT USAGE ON SCHEMA public TO anon, authenticated;
            GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO anon, authenticated;

            -- Enable RLS and grant full permissions to public Anon/Publishable key
            ALTER TABLE students ENABLE ROW LEVEL SECURITY;
            ALTER TABLE teachers ENABLE ROW LEVEL SECURITY;
            ALTER TABLE student_progress ENABLE ROW LEVEL SECURITY;
            ALTER TABLE speaking_evaluations ENABLE ROW LEVEL SECURITY;
            ALTER TABLE assignments ENABLE ROW LEVEL SECURITY;
            ALTER TABLE vocabulary_words ENABLE ROW LEVEL SECURITY;
            ALTER TABLE game_challenges ENABLE ROW LEVEL SECURITY;
            ALTER TABLE pronunciation_drills ENABLE ROW LEVEL SECURITY;
            ALTER TABLE speaking_prompts ENABLE ROW LEVEL SECURITY;
            ALTER TABLE student_adventure_progress ENABLE ROW LEVEL SECURITY;
            ALTER TABLE exams ENABLE ROW LEVEL SECURITY;
            ALTER TABLE exam_submissions ENABLE ROW LEVEL SECURITY;

            DROP POLICY IF EXISTS "Allow public students" ON students;
            CREATE POLICY "Allow public students" ON students FOR ALL USING (true) WITH CHECK (true);

            DROP POLICY IF EXISTS "Allow public teachers" ON teachers;
            CREATE POLICY "Allow public teachers" ON teachers FOR ALL USING (true) WITH CHECK (true);

            DROP POLICY IF EXISTS "Allow public student_progress" ON student_progress;
            CREATE POLICY "Allow public student_progress" ON student_progress FOR ALL USING (true) WITH CHECK (true);

            DROP POLICY IF EXISTS "Allow public speaking_evals" ON speaking_evaluations;
            CREATE POLICY "Allow public speaking_evals" ON speaking_evaluations FOR ALL USING (true) WITH CHECK (true);

            DROP POLICY IF EXISTS "Allow public assignments" ON assignments;
            CREATE POLICY "Allow public assignments" ON assignments FOR ALL USING (true) WITH CHECK (true);

            DROP POLICY IF EXISTS "Allow public vocabulary_words" ON vocabulary_words;
            CREATE POLICY "Allow public vocabulary_words" ON vocabulary_words FOR ALL USING (true) WITH CHECK (true);

            DROP POLICY IF EXISTS "Allow public game_challenges" ON game_challenges;
            CREATE POLICY "Allow public game_challenges" ON game_challenges FOR ALL USING (true) WITH CHECK (true);

            DROP POLICY IF EXISTS "Allow public pronunciation_drills" ON pronunciation_drills;
            CREATE POLICY "Allow public pronunciation_drills" ON pronunciation_drills FOR ALL USING (true) WITH CHECK (true);

            DROP POLICY IF EXISTS "Allow public speaking_prompts" ON speaking_prompts;
            CREATE POLICY "Allow public speaking_prompts" ON speaking_prompts FOR ALL USING (true) WITH CHECK (true);

            DROP POLICY IF EXISTS "Allow public adventure" ON student_adventure_progress;
            CREATE POLICY "Allow public adventure" ON student_adventure_progress FOR ALL USING (true) WITH CHECK (true);

            DROP POLICY IF EXISTS "Allow public exams" ON exams;
            CREATE POLICY "Allow public exams" ON exams FOR ALL USING (true) WITH CHECK (true);

            DROP POLICY IF EXISTS "Allow public exam_submissions" ON exam_submissions;
            CREATE POLICY "Allow public exam_submissions" ON exam_submissions FOR ALL USING (true) WITH CHECK (true);
        """.trimIndent()
    }
}
