package com.example.data.api

import android.util.JsonReader
import android.util.JsonToken
import com.example.data.local.ChannelNameNormalizer
import com.example.data.local.QualityDetector
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.MediaItemEntity
import com.example.data.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStreamReader
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

import android.util.Base64
import okhttp3.Response

data class ConditionalHttpHeaders(
    val etag: String? = null,
    val lastModified: String? = null
)

sealed class ConditionalFetchResult<out T> {
    data class Success<T>(val data: T, val headers: ConditionalHttpHeaders) : ConditionalFetchResult<T>()
    data class NotModified(val headers: ConditionalHttpHeaders) : ConditionalFetchResult<Nothing>()
    data class Failure(val error: String, val httpCode: Int = 0) : ConditionalFetchResult<Nothing>()
}

class XtreamClient(
    private val httpClient: OkHttpClient = defaultHttpClient()
) {

    private fun buildConditionalRequest(
        url: String,
        conditionalHeaders: ConditionalHttpHeaders? = null
    ): Request {
        val builder = Request.Builder().url(url).get()
        conditionalHeaders?.etag?.takeIf { it.isNotBlank() }?.let { etag ->
            builder.header("If-None-Match", etag)
        }
        conditionalHeaders?.lastModified?.takeIf { it.isNotBlank() }?.let { lastMod ->
            builder.header("If-Modified-Since", lastMod)
        }
        return builder.build()
    }

    private fun extractConditionalHeaders(
        response: Response,
        previous: ConditionalHttpHeaders? = null
    ): ConditionalHttpHeaders {
        val etag = response.header("ETag")?.trim()?.takeIf { it.isNotBlank() } ?: previous?.etag
        val lastMod = response.header("Last-Modified")?.trim()?.takeIf { it.isNotBlank() } ?: previous?.lastModified
        return ConditionalHttpHeaders(etag = etag, lastModified = lastMod)
    }

    private fun normalizeUrl(serverUrl: String): String {
        var url = serverUrl.trim()
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            url = "http://$url"
        }
        if (url.endsWith("/")) {
            url = url.substring(0, url.length - 1)
        }
        return url
    }

    private fun encodeQueryParam(value: String): String {
        return try {
            java.net.URLEncoder.encode(value, "UTF-8").replace("+", "%20")
        } catch (_: Exception) {
            value
        }
    }

    private fun buildPlayerApiUrl(
        serverUrl: String,
        username: String,
        password: String,
        extraParams: String = ""
    ): String {
        val base = normalizeUrl(serverUrl)
        val u = encodeQueryParam(username)
        val p = encodeQueryParam(password)
        return if (extraParams.isNotEmpty()) {
            "$base/player_api.php?username=$u&password=$p&$extraParams"
        } else {
            "$base/player_api.php?username=$u&password=$p"
        }
    }

    suspend fun authenticate(
        serverUrl: String,
        user: String,
        pass: String
    ): Result<Account> = withContext(Dispatchers.IO) {
        try {
            val base = normalizeUrl(serverUrl)

            // Support direct M3U playlist URLs in addition to Xtream Codes servers
            if (M3uPlaylistParser.isM3uPlaylistUrl(base)) {
                val m3uRequest = Request.Builder().url(base).get().build()
                val m3uBody = httpClient.newCall(m3uRequest).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(
                            Exception("M3U server returned HTTP error ${response.code}. Please verify the playlist URL.")
                        )
                    }
                    response.body?.string().orEmpty()
                }
                if (!m3uBody.contains("#EXTINF", ignoreCase = true) && !m3uBody.contains("#EXTM3U", ignoreCase = true)) {
                    return@withContext Result.failure(
                        Exception("The provided URL is not a valid M3U playlist.")
                    )
                }
                val account = Account(
                    id = java.util.UUID.randomUUID().toString(),
                    name = user.ifBlank { "M3U Playlist" },
                    serverUrl = base,
                    username = user,
                    password = pass,
                    isActive = true,
                    status = "Active",
                    expDate = "",
                    maxConnections = "1",
                    activationDate = (System.currentTimeMillis() / 1000L).toString()
                )
                return@withContext Result.success(account)
            }

            val apiUrl = buildPlayerApiUrl(base, user, pass)
            val request = Request.Builder().url(apiUrl).get().build()

            val body = httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        Exception("Server returned HTTP error ${response.code}. Please verify the URL.")
                    )
                }
                response.body?.string().orEmpty()
            }

            if (body.isBlank() || body == "[]" || body == "null") {
                return@withContext Result.failure(
                    Exception("Server returned an empty response. Please check server status.")
                )
            }

            val json = try {
                JSONObject(body)
            } catch (e: Exception) {
                return@withContext Result.failure(
                    Exception("Server response is not valid JSON. Please check server address.")
                )
            }

            if (!json.has("user_info")) {
                return@withContext Result.failure(
                    Exception("Unrecognized Xtream Codes response. Please verify credentials.")
                )
            }

            val userInfo = json.optJSONObject("user_info") ?: JSONObject()
            val authStatus = userInfo.optString("auth", "1")
            val status = userInfo.optString("status", "Active")

            if (authStatus == "0" || status.equals("Disabled", ignoreCase = true) || status.equals("Banned", ignoreCase = true)) {
                return@withContext Result.failure(
                    Exception("Account authorization failed: $status")
                )
            }

            val expDateRaw = if (userInfo.isNull("exp_date")) {
                ""
            } else {
                userInfo.optString("exp_date", "").trim().takeUnless { it.equals("null", ignoreCase = true) }.orEmpty()
            }
            val createdAtRaw = if (userInfo.isNull("created_at")) {
                ""
            } else {
                userInfo.optString("created_at", "").trim().takeUnless { it.equals("null", ignoreCase = true) }.orEmpty()
            }
            val maxConn = if (userInfo.isNull("max_connections")) {
                "1"
            } else {
                userInfo.optString("max_connections", "1").trim().ifBlank { "1" }
            }

            val account = Account(
                id = java.util.UUID.randomUUID().toString(),
                name = user,
                serverUrl = base,
                username = user,
                password = pass,
                isActive = true,
                status = status,
                expDate = expDateRaw,
                maxConnections = maxConn,
                activationDate = createdAtRaw
            )

            Result.success(account)
        } catch (e: UnknownHostException) {
            Result.failure(Exception("Cannot resolve host. Please check your internet connection or URL."))
        } catch (e: SocketTimeoutException) {
            Result.failure(Exception("Server connection timed out. Server might be down."))
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Connection error occurred"))
        }
    }

    suspend fun fetchM3uPlaylistConditional(
        account: Account,
        conditionalHeaders: ConditionalHttpHeaders? = null
    ): ConditionalFetchResult<M3uImportResult> = withContext(Dispatchers.IO) {
        try {
            val url = normalizeUrl(account.serverUrl)
            val request = buildConditionalRequest(url, conditionalHeaders)
            httpClient.newCall(request).execute().use { response ->
                val headers = extractConditionalHeaders(response, conditionalHeaders)
                if (response.code == 304) {
                    return@withContext ConditionalFetchResult.NotModified(headers)
                }
                if (!response.isSuccessful) {
                    return@withContext ConditionalFetchResult.Failure(
                        error = "M3U server returned HTTP ${response.code}",
                        httpCode = response.code
                    )
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) {
                    return@withContext ConditionalFetchResult.Failure("Empty M3U playlist response")
                }
                val parsed = M3uPlaylistParser.parse(body, account.id)
                ConditionalFetchResult.Success(parsed, headers)
            }
        } catch (e: Exception) {
            ConditionalFetchResult.Failure(e.message ?: "Unable to fetch M3U playlist")
        }
    }

    /**
     * Downloads and parses an M3U playlist into Live TV, Movies, and Series categories and entities.
     */
    suspend fun fetchM3uPlaylist(account: Account): M3uImportResult? {
        return when (val result = fetchM3uPlaylistConditional(account, null)) {
            is ConditionalFetchResult.Success -> result.data
            else -> null
        }
    }

    /**
     * Refreshes authenticated subscription information with HTTP ETag / Last-Modified support.
     */
    suspend fun fetchSubscriptionInfoConditional(
        account: Account,
        conditionalHeaders: ConditionalHttpHeaders? = null
    ): ConditionalFetchResult<Account> = withContext(Dispatchers.IO) {
        if (account.isDemo || account.serverUrl.isBlank() || account.username.isBlank() || M3uPlaylistParser.isM3uPlaylistUrl(account.serverUrl)) {
            return@withContext ConditionalFetchResult.Success(account, conditionalHeaders ?: ConditionalHttpHeaders())
        }
        try {
            val apiUrl = buildPlayerApiUrl(account.serverUrl, account.username, account.password)
            val request = buildConditionalRequest(apiUrl, conditionalHeaders)

            httpClient.newCall(request).execute().use { response ->
                val headers = extractConditionalHeaders(response, conditionalHeaders)
                if (response.code == 304) {
                    return@withContext ConditionalFetchResult.NotModified(headers)
                }
                if (!response.isSuccessful) {
                    return@withContext ConditionalFetchResult.Failure("HTTP ${response.code}", response.code)
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank() || !body.trimStart().startsWith("{")) {
                    return@withContext ConditionalFetchResult.Failure("Invalid subscription response")
                }

                val json = JSONObject(body)
                val userInfo = json.optJSONObject("user_info")
                    ?: return@withContext ConditionalFetchResult.Failure("Missing user_info")

                val status = if (userInfo.isNull("status")) {
                    account.status
                } else {
                    userInfo.optString("status", account.status).trim().ifBlank { account.status }
                }
                val expDateRaw = if (userInfo.isNull("exp_date")) {
                    ""
                } else {
                    userInfo.optString("exp_date", "").trim().takeUnless { it.equals("null", ignoreCase = true) }.orEmpty()
                }
                val createdAtRaw = if (userInfo.isNull("created_at")) {
                    ""
                } else {
                    userInfo.optString("created_at", "").trim().takeUnless { it.equals("null", ignoreCase = true) }.orEmpty()
                }
                val maxConn = if (userInfo.isNull("max_connections")) {
                    account.maxConnections
                } else {
                    userInfo.optString("max_connections", account.maxConnections).trim().ifBlank { account.maxConnections }
                }

                ConditionalFetchResult.Success(
                    data = account.copy(
                        status = status,
                        expDate = expDateRaw,
                        activationDate = createdAtRaw.ifBlank { account.activationDate },
                        maxConnections = maxConn
                    ),
                    headers = headers
                )
            }
        } catch (e: Exception) {
            ConditionalFetchResult.Failure(e.message ?: "Subscription refresh failed")
        }
    }

    /**
     * Refreshes authenticated subscription information (`user_info.exp_date`, `user_info.created_at`,
     * `user_info.status`, and `user_info.max_connections`) for an existing Xtream Codes account.
     * Preserves the existing account ID, name, and active flag.
     */
    suspend fun fetchSubscriptionInfo(account: Account): Result<Account> {
        return when (val result = fetchSubscriptionInfoConditional(account, null)) {
            is ConditionalFetchResult.Success -> Result.success(result.data)
            is ConditionalFetchResult.NotModified -> Result.success(account)
            is ConditionalFetchResult.Failure -> Result.failure(Exception(result.error))
        }
    }

    // --- Streamed Category Parsing with JsonReader & HTTP Conditional Headers ---
    suspend fun fetchCategoriesConditional(
        account: Account,
        type: MediaType,
        conditionalHeaders: ConditionalHttpHeaders? = null
    ): ConditionalFetchResult<List<CategoryEntity>> = withContext(Dispatchers.IO) {
        val action = when (type) {
            MediaType.LIVE -> "get_live_categories"
            MediaType.MOVIE -> "get_vod_categories"
            MediaType.SERIES -> "get_series_categories"
        }
        val defaultName = when (type) {
            MediaType.LIVE -> "Live TV"
            MediaType.MOVIE -> "Movies"
            MediaType.SERIES -> "Series"
        }
        val list = mutableListOf<CategoryEntity>()
        val url = buildPlayerApiUrl(account.serverUrl, account.username, account.password, "action=$action")
        val request = buildConditionalRequest(url, conditionalHeaders)

        try {
            httpClient.newCall(request).execute().use { response ->
                val headers = extractConditionalHeaders(response, conditionalHeaders)
                if (response.code == 304) {
                    return@withContext ConditionalFetchResult.NotModified(headers)
                }
                if (!response.isSuccessful) {
                    return@withContext ConditionalFetchResult.Failure("HTTP ${response.code}", response.code)
                }
                val inputStream = response.body?.byteStream()
                    ?: return@withContext ConditionalFetchResult.Failure("Empty category stream")
                val reader = JsonReader(InputStreamReader(inputStream, "UTF-8"))

                if (reader.peek() == JsonToken.BEGIN_ARRAY) {
                    reader.beginArray()
                    while (reader.hasNext()) {
                        if (reader.peek() == JsonToken.BEGIN_OBJECT) {
                            reader.beginObject()
                            var id = ""
                            var name = defaultName
                            var parentId = 0
                            while (reader.hasNext()) {
                                val field = reader.nextName()
                                if (reader.peek() == JsonToken.NULL) {
                                    reader.nextNull()
                                    continue
                                }
                                when (field) {
                                    "category_id" -> {
                                        id = if (reader.peek() == JsonToken.NUMBER) {
                                            reader.nextInt().toString()
                                        } else {
                                            reader.nextString()
                                        }
                                    }
                                    "category_name" -> name = reader.nextString()
                                    "parent_id" -> {
                                        parentId = if (reader.peek() == JsonToken.NUMBER) {
                                            reader.nextInt()
                                        } else {
                                            reader.nextString().toIntOrNull() ?: 0
                                        }
                                    }
                                    else -> reader.skipValue()
                                }
                            }
                            reader.endObject()

                            if (id.isNotBlank()) {
                                list.add(
                                    CategoryEntity(
                                        id = "${account.id}_${type.name}_$id",
                                        accountId = account.id,
                                        categoryId = id,
                                        categoryName = name,
                                        parentId = parentId,
                                        type = type.name
                                    )
                                )
                            }
                        } else {
                            reader.skipValue()
                        }
                    }
                    reader.endArray()
                }
                ConditionalFetchResult.Success(list, headers)
            }
        } catch (e: Exception) {
            ConditionalFetchResult.Failure(e.message ?: "Failed to fetch categories")
        }
    }

    suspend fun fetchCategories(
        account: Account,
        type: MediaType
    ): List<CategoryEntity> {
        return when (val result = fetchCategoriesConditional(account, type, null)) {
            is ConditionalFetchResult.Success -> result.data
            else -> emptyList()
        }
    }

    suspend fun streamLiveStreamsConditional(
        account: Account,
        batchSize: Int = 500,
        categoryMap: Map<String, String> = emptyMap(),
        conditionalHeaders: ConditionalHttpHeaders? = null,
        onBatch: suspend (List<MediaItemEntity>) -> Unit
    ): ConditionalFetchResult<Int> = withContext(Dispatchers.IO) {
        val url = buildPlayerApiUrl(account.serverUrl, account.username, account.password, "action=get_live_streams")
        val request = buildConditionalRequest(url, conditionalHeaders)
        val base = normalizeUrl(account.serverUrl)
        var totalCount = 0
        val batch = ArrayList<MediaItemEntity>(batchSize)
        val groupingTracker = ChannelNameNormalizer.ChannelGroupingTracker()

        try {
            httpClient.newCall(request).execute().use { response ->
                val headers = extractConditionalHeaders(response, conditionalHeaders)
                if (response.code == 304) {
                    return@withContext ConditionalFetchResult.NotModified(headers)
                }
                if (!response.isSuccessful) {
                    return@withContext ConditionalFetchResult.Failure("HTTP ${response.code}", response.code)
                }
                val inputStream = response.body?.byteStream()
                    ?: return@withContext ConditionalFetchResult.Failure("Empty live streams response")
                val reader = JsonReader(InputStreamReader(inputStream, "UTF-8"))

                if (reader.peek() == JsonToken.BEGIN_ARRAY) {
                    reader.beginArray()
                    while (reader.hasNext()) {
                        if (reader.peek() == JsonToken.BEGIN_OBJECT) {
                            reader.beginObject()
                            var streamId = 0
                            var name = ""
                            var streamIcon = ""
                            var categoryId = ""

                            while (reader.hasNext()) {
                                val field = reader.nextName()
                                if (reader.peek() == JsonToken.NULL) {
                                    reader.nextNull()
                                    continue
                                }
                                when (field) {
                                    "stream_id" -> {
                                        streamId = if (reader.peek() == JsonToken.NUMBER) {
                                            reader.nextInt()
                                        } else {
                                            reader.nextString().toIntOrNull() ?: 0
                                        }
                                    }
                                    "name" -> name = reader.nextString()
                                    "stream_icon" -> streamIcon = reader.nextString()
                                    "category_id" -> {
                                        categoryId = if (reader.peek() == JsonToken.NUMBER) {
                                            reader.nextInt().toString()
                                        } else {
                                            reader.nextString()
                                        }
                                    }
                                    else -> reader.skipValue()
                                }
                            }
                            reader.endObject()

                            if (streamId > 0) {
                                val channelName = name.ifBlank { "Channel $streamId" }
                                val categoryName = categoryMap[categoryId].orEmpty()
                                val detectedQuality = QualityDetector.detectFromNameAndCategory(channelName, categoryName)
                                val streamUrl = "$base/live/${account.username}/${account.password}/$streamId.m3u8"
                                val orderInfo = groupingTracker.nextChannel(channelName)
                                batch.add(
                                    MediaItemEntity(
                                        id = "live_$streamId",
                                        accountId = account.id,
                                        streamId = streamId,
                                        name = channelName,
                                        title = channelName,
                                        type = "LIVE",
                                        posterUrl = streamIcon,
                                        backdropUrl = streamIcon,
                                        categoryId = categoryId,
                                        categoryName = categoryName,
                                        rating = 8.0,
                                        year = "2024",
                                        resolution = detectedQuality,
                                        quality = detectedQuality,
                                        streamUrl = streamUrl,
                                        containerExtension = "m3u8",
                                        addedTimestamp = 0L,
                                        groupKey = orderInfo.groupKey,
                                        seq = orderInfo.seq,
                                        groupOrder = orderInfo.groupOrder,
                                        serverOrder = orderInfo.serverOrder
                                    )
                                )
                                totalCount++

                                if (batch.size >= batchSize) {
                                    onBatch(batch.toList())
                                    batch.clear()
                                    yield()
                                }
                            }
                        } else {
                            reader.skipValue()
                        }
                    }
                    reader.endArray()
                }
                if (batch.isNotEmpty()) {
                    onBatch(batch.toList())
                    batch.clear()
                }
                ConditionalFetchResult.Success(totalCount, headers)
            }
        } catch (e: Exception) {
            ConditionalFetchResult.Failure(e.message ?: "Live streams sync failed")
        }
    }

    // --- Streamed Live Channels Parsing (No giant strings in RAM) ---
    suspend fun streamLiveStreams(
        account: Account,
        batchSize: Int = 500,
        categoryMap: Map<String, String> = emptyMap(),
        onBatch: suspend (List<MediaItemEntity>) -> Unit
    ): Int {
        return when (val result = streamLiveStreamsConditional(account, batchSize, categoryMap, null, onBatch)) {
            is ConditionalFetchResult.Success -> result.data
            else -> 0
        }
    }

    companion object {
        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .header("User-Agent", "KrasTV/2.0 (Android; SmartIPTV; ExoPlayer)")
                    .header("Accept", "*/*")
                    .build()
                chain.proceed(request)
            }
            .build()
        /**
         * Parses an Xtream Codes / playlist server addition timestamp (`added`, `date_added`, `last_modified`)
         * into epoch milliseconds. Returns 0L when missing or invalid so the repository can assign/preserve
         * a locally tracked first-seen timestamp (clearly distinguished from a server upload timestamp).
         */
        fun parseServerTimestampMs(raw: String?): Long {
            val cleaned = raw?.trim().orEmpty()
            if (cleaned.isEmpty() || cleaned == "0" || cleaned.equals("null", ignoreCase = true)) {
                return 0L
            }
            val numeric = cleaned.toLongOrNull()
            if (numeric != null) {
                return when {
                    numeric <= 0L -> 0L
                    numeric < 100_000_000_000L -> numeric * 1000L // Unix seconds -> milliseconds
                    else -> numeric // Already epoch milliseconds
                }
            }
            val dateFormats = arrayOf(
                "yyyy-MM-dd HH:mm:ss",
                "yyyy-MM-dd'T'HH:mm:ss",
                "yyyy-MM-dd"
            )
            for (pattern in dateFormats) {
                try {
                    val sdf = java.text.SimpleDateFormat(pattern, java.util.Locale.US).apply {
                        timeZone = java.util.TimeZone.getTimeZone("UTC")
                    }
                    val parsed = sdf.parse(cleaned)?.time ?: 0L
                    if (parsed > 0L) return parsed
                } catch (_: Exception) {
                }
            }
            return 0L
        }

        private val EXPLICIT_YEAR_REGEX = Regex("""\b(19\d{2}|20\d{2})\b""")
        private val TITLE_YEAR_REGEX = Regex("""[\(\[](19\d{2}|20[0-3]\d)[\)\]]""")

        /**
         * Extracts an actual 4-digit release year from Xtream metadata (`year`, `releaseDate`, `release_date`)
         * or from a parenthesized/bracketed year in the title (e.g. "Movie (2024)").
         * Never invents a release year when metadata is missing, and never confuses resolution (e.g. 2160p/1080p)
         * or date_added with release year.
         */
        fun extractReleaseYear(rawYearField: String?, rawTitle: String? = null): String {
            val cleanedField = rawYearField?.trim().orEmpty()
            if (cleanedField.isNotEmpty() && !cleanedField.equals("null", ignoreCase = true) && cleanedField != "0") {
                val match = EXPLICIT_YEAR_REGEX.find(cleanedField)
                if (match != null) {
                    val yr = match.groupValues[1].toIntOrNull() ?: 0
                    if (yr in 1900..2100) return yr.toString()
                }
            }
            val cleanedTitle = rawTitle?.trim().orEmpty()
            if (cleanedTitle.isNotEmpty()) {
                val titleMatch = TITLE_YEAR_REGEX.find(cleanedTitle)
                if (titleMatch != null) {
                    return titleMatch.groupValues[1]
                }
            }
            return ""
        }
    }

    // --- Streamed Movies Parsing with HTTP Conditional Headers ---
    suspend fun streamVodStreamsConditional(
        account: Account,
        batchSize: Int = 500,
        categoryMap: Map<String, String> = emptyMap(),
        conditionalHeaders: ConditionalHttpHeaders? = null,
        onBatch: suspend (List<MediaItemEntity>) -> Unit
    ): ConditionalFetchResult<Int> = withContext(Dispatchers.IO) {
        val url = buildPlayerApiUrl(account.serverUrl, account.username, account.password, "action=get_vod_streams")
        val request = buildConditionalRequest(url, conditionalHeaders)
        val base = normalizeUrl(account.serverUrl)
        var totalCount = 0
        val batch = ArrayList<MediaItemEntity>(batchSize)
        val groupingTracker = ChannelNameNormalizer.ChannelGroupingTracker()

        try {
            httpClient.newCall(request).execute().use { response ->
                val headers = extractConditionalHeaders(response, conditionalHeaders)
                if (response.code == 304) {
                    return@withContext ConditionalFetchResult.NotModified(headers)
                }
                if (!response.isSuccessful) {
                    return@withContext ConditionalFetchResult.Failure("HTTP ${response.code}", response.code)
                }
                val inputStream = response.body?.byteStream()
                    ?: return@withContext ConditionalFetchResult.Failure("Empty movies response")
                val reader = JsonReader(InputStreamReader(inputStream, "UTF-8"))

                if (reader.peek() == JsonToken.BEGIN_ARRAY) {
                    reader.beginArray()
                    while (reader.hasNext()) {
                        if (reader.peek() == JsonToken.BEGIN_OBJECT) {
                            reader.beginObject()
                            var streamId = 0
                            var name = ""
                            var streamIcon = ""
                            var categoryId = ""
                            var containerExt = "mp4"
                            var rating = 7.0
                            var rawYear = ""
                            var serverAddedMs = 0L
                            var tmdbId = 0
                            var plot = ""
                            var genre = ""
                            var cast = ""
                            var director = ""

                            while (reader.hasNext()) {
                                val field = reader.nextName()
                                if (reader.peek() == JsonToken.NULL) {
                                    reader.nextNull()
                                    continue
                                }
                                when (field) {
                                    "stream_id" -> {
                                        streamId = if (reader.peek() == JsonToken.NUMBER) {
                                            reader.nextInt()
                                        } else {
                                            reader.nextString().toIntOrNull() ?: 0
                                        }
                                    }
                                    "name" -> name = reader.nextString()
                                    "stream_icon" -> streamIcon = reader.nextString()
                                    "category_id" -> {
                                        categoryId = if (reader.peek() == JsonToken.NUMBER) {
                                            reader.nextInt().toString()
                                        } else {
                                            reader.nextString()
                                        }
                                    }
                                    "container_extension" -> {
                                        val ext = reader.nextString().trim()
                                        if (ext.isNotBlank()) containerExt = ext
                                    }
                                    "rating" -> {
                                        rating = if (reader.peek() == JsonToken.NUMBER) {
                                            reader.nextDouble()
                                        } else {
                                            reader.nextString().toDoubleOrNull() ?: 7.0
                                        }
                                    }
                                    "year", "releaseDate", "release_date" -> {
                                        val candidate = if (reader.peek() == JsonToken.NUMBER) {
                                            reader.nextInt().toString()
                                        } else {
                                            reader.nextString()
                                        }
                                        if (candidate.isNotBlank() && rawYear.isBlank()) {
                                            rawYear = candidate
                                        }
                                    }
                                    "added", "date_added", "last_modified" -> {
                                        val rawAdded = if (reader.peek() == JsonToken.NUMBER) {
                                            reader.nextLong().toString()
                                        } else {
                                            reader.nextString()
                                        }
                                        val parsed = parseServerTimestampMs(rawAdded)
                                        if (parsed > 0L) {
                                            serverAddedMs = parsed
                                        }
                                    }
                                    "tmdb", "tmdb_id" -> {
                                        tmdbId = if (reader.peek() == JsonToken.NUMBER) {
                                            reader.nextInt()
                                        } else {
                                            reader.nextString().trim().toIntOrNull() ?: 0
                                        }
                                    }
                                    "plot" -> plot = reader.nextString()
                                    "genre" -> genre = reader.nextString()
                                    "cast" -> cast = reader.nextString()
                                    "director" -> director = reader.nextString()
                                    else -> reader.skipValue()
                                }
                            }
                            reader.endObject()

                            if (streamId > 0) {
                                val movieName = name.ifBlank { "Movie $streamId" }
                                val resolvedYear = extractReleaseYear(rawYear, movieName)
                                val categoryName = categoryMap[categoryId].orEmpty()
                                val detectedQuality = QualityDetector.detectFromNameAndCategory(movieName, categoryName)
                                val streamUrl = "$base/movie/${account.username}/${account.password}/$streamId.$containerExt"
                                val orderInfo = groupingTracker.nextChannel(movieName)
                                batch.add(
                                    MediaItemEntity(
                                        id = "vod_$streamId",
                                        accountId = account.id,
                                        streamId = streamId,
                                        name = movieName,
                                        title = movieName,
                                        type = "MOVIE",
                                        posterUrl = streamIcon,
                                        backdropUrl = "",
                                        categoryId = categoryId,
                                        categoryName = categoryName,
                                        rating = rating,
                                        year = resolvedYear,
                                        resolution = detectedQuality,
                                        quality = detectedQuality,
                                        streamUrl = streamUrl,
                                        containerExtension = containerExt,
                                        addedTimestamp = serverAddedMs,
                                        groupKey = orderInfo.groupKey,
                                        seq = orderInfo.seq,
                                        groupOrder = orderInfo.groupOrder,
                                        serverOrder = orderInfo.serverOrder,
                                        plot = plot,
                                        genre = genre,
                                        cast = cast,
                                        director = director,
                                        tmdbId = tmdbId
                                    )
                                )
                                totalCount++

                                if (batch.size >= batchSize) {
                                    onBatch(batch.toList())
                                    batch.clear()
                                    yield()
                                }
                            }
                        } else {
                            reader.skipValue()
                        }
                    }
                    reader.endArray()
                }
                if (batch.isNotEmpty()) {
                    onBatch(batch.toList())
                    batch.clear()
                }
                ConditionalFetchResult.Success(totalCount, headers)
            }
        } catch (e: Exception) {
            ConditionalFetchResult.Failure(e.message ?: "Movies sync failed")
        }
    }

    suspend fun streamVodStreams(
        account: Account,
        batchSize: Int = 500,
        categoryMap: Map<String, String> = emptyMap(),
        onBatch: suspend (List<MediaItemEntity>) -> Unit
    ): Int {
        return when (val result = streamVodStreamsConditional(account, batchSize, categoryMap, null, onBatch)) {
            is ConditionalFetchResult.Success -> result.data
            else -> 0
        }
    }

    // --- Streamed Series Parsing with HTTP Conditional Headers ---
    suspend fun streamSeriesConditional(
        account: Account,
        batchSize: Int = 500,
        categoryMap: Map<String, String> = emptyMap(),
        conditionalHeaders: ConditionalHttpHeaders? = null,
        onBatch: suspend (List<MediaItemEntity>) -> Unit
    ): ConditionalFetchResult<Int> = withContext(Dispatchers.IO) {
        val url = buildPlayerApiUrl(account.serverUrl, account.username, account.password, "action=get_series")
        val request = buildConditionalRequest(url, conditionalHeaders)
        var totalCount = 0
        val batch = ArrayList<MediaItemEntity>(batchSize)
        val groupingTracker = ChannelNameNormalizer.ChannelGroupingTracker()

        try {
            httpClient.newCall(request).execute().use { response ->
                val headers = extractConditionalHeaders(response, conditionalHeaders)
                if (response.code == 304) {
                    return@withContext ConditionalFetchResult.NotModified(headers)
                }
                if (!response.isSuccessful) {
                    return@withContext ConditionalFetchResult.Failure("HTTP ${response.code}", response.code)
                }
                val inputStream = response.body?.byteStream()
                    ?: return@withContext ConditionalFetchResult.Failure("Empty series response")
                val reader = JsonReader(InputStreamReader(inputStream, "UTF-8"))

                if (reader.peek() == JsonToken.BEGIN_ARRAY) {
                    reader.beginArray()
                    while (reader.hasNext()) {
                        if (reader.peek() == JsonToken.BEGIN_OBJECT) {
                            reader.beginObject()
                            var seriesId = 0
                            var name = ""
                            var cover = ""
                            var categoryId = ""
                            var rating = 8.0
                            var rawYear = ""
                            var serverAddedMs = 0L
                            var tmdbId = 0
                            var plot = ""
                            var genre = ""
                            var cast = ""
                            var director = ""

                            while (reader.hasNext()) {
                                val field = reader.nextName()
                                if (reader.peek() == JsonToken.NULL) {
                                    reader.nextNull()
                                    continue
                                }
                                when (field) {
                                    "series_id" -> {
                                        seriesId = if (reader.peek() == JsonToken.NUMBER) {
                                            reader.nextInt()
                                        } else {
                                            reader.nextString().toIntOrNull() ?: 0
                                        }
                                    }
                                    "name" -> name = reader.nextString()
                                    "cover" -> cover = reader.nextString()
                                    "category_id" -> {
                                        categoryId = if (reader.peek() == JsonToken.NUMBER) {
                                            reader.nextInt().toString()
                                        } else {
                                            reader.nextString()
                                        }
                                    }
                                    "rating" -> {
                                        rating = if (reader.peek() == JsonToken.NUMBER) {
                                            reader.nextDouble()
                                        } else {
                                            reader.nextString().toDoubleOrNull() ?: 8.0
                                        }
                                    }
                                    "releaseDate", "release_date", "year" -> {
                                        val rDate = if (reader.peek() == JsonToken.NUMBER) {
                                            reader.nextInt().toString()
                                        } else {
                                            reader.nextString()
                                        }
                                        if (rDate.isNotBlank() && rawYear.isBlank()) {
                                            rawYear = rDate
                                        }
                                    }
                                    "last_modified", "added", "date_added" -> {
                                        val rawAdded = if (reader.peek() == JsonToken.NUMBER) {
                                            reader.nextLong().toString()
                                        } else {
                                            reader.nextString()
                                        }
                                        val parsed = parseServerTimestampMs(rawAdded)
                                        if (parsed > 0L) {
                                            serverAddedMs = parsed
                                        }
                                    }
                                    "tmdb", "tmdb_id" -> {
                                        tmdbId = if (reader.peek() == JsonToken.NUMBER) {
                                            reader.nextInt()
                                        } else {
                                            reader.nextString().trim().toIntOrNull() ?: 0
                                        }
                                    }
                                    "plot" -> plot = reader.nextString()
                                    "genre" -> genre = reader.nextString()
                                    "cast" -> cast = reader.nextString()
                                    "director" -> director = reader.nextString()
                                    else -> reader.skipValue()
                                }
                            }
                            reader.endObject()

                            if (seriesId > 0) {
                                val seriesName = name.ifBlank { "Series $seriesId" }
                                val resolvedYear = extractReleaseYear(rawYear, seriesName)
                                val categoryName = categoryMap[categoryId].orEmpty()
                                val detectedQuality = QualityDetector.detectFromNameAndCategory(seriesName, categoryName)
                                val orderInfo = groupingTracker.nextChannel(seriesName)
                                batch.add(
                                    MediaItemEntity(
                                        id = "series_$seriesId",
                                        accountId = account.id,
                                        streamId = seriesId,
                                        name = seriesName,
                                        title = seriesName,
                                        type = "SERIES",
                                        posterUrl = cover,
                                        backdropUrl = "",
                                        categoryId = categoryId,
                                        categoryName = categoryName,
                                        rating = rating,
                                        year = resolvedYear,
                                        resolution = detectedQuality,
                                        quality = detectedQuality,
                                        streamUrl = "",
                                        containerExtension = "mp4",
                                        addedTimestamp = serverAddedMs,
                                        groupKey = orderInfo.groupKey,
                                        seq = orderInfo.seq,
                                        groupOrder = orderInfo.groupOrder,
                                        serverOrder = orderInfo.serverOrder,
                                        plot = plot,
                                        genre = genre,
                                        cast = cast,
                                        director = director,
                                        tmdbId = tmdbId
                                    )
                                )
                                totalCount++

                                if (batch.size >= batchSize) {
                                    onBatch(batch.toList())
                                    batch.clear()
                                    yield()
                                }
                            }
                        } else {
                            reader.skipValue()
                        }
                    }
                    reader.endArray()
                }
                if (batch.isNotEmpty()) {
                    onBatch(batch.toList())
                    batch.clear()
                }
                ConditionalFetchResult.Success(totalCount, headers)
            }
        } catch (e: Exception) {
            ConditionalFetchResult.Failure(e.message ?: "Series sync failed")
        }
    }

    suspend fun streamSeries(
        account: Account,
        batchSize: Int = 500,
        categoryMap: Map<String, String> = emptyMap(),
        onBatch: suspend (List<MediaItemEntity>) -> Unit
    ): Int {
        return when (val result = streamSeriesConditional(account, batchSize, categoryMap, null, onBatch)) {
            is ConditionalFetchResult.Success -> result.data
            else -> 0
        }
    }

    /**
     * Lightweight Xtream EPG fetch for active/recent/favorite live channels (`action=get_short_epg`),
     * decoding Base64 program titles when encoded by the provider.
     */
    suspend fun fetchShortEpgForChannels(
        account: Account,
        channels: List<MediaItem>
    ): ConditionalFetchResult<Map<String, String>> = withContext(Dispatchers.IO) {
        if (account.isDemo || account.serverUrl.isBlank() || account.username.isBlank() || M3uPlaylistParser.isM3uPlaylistUrl(account.serverUrl)) {
            return@withContext ConditionalFetchResult.Success(emptyMap(), ConditionalHttpHeaders())
        }
        if (channels.isEmpty()) {
            return@withContext ConditionalFetchResult.Success(emptyMap(), ConditionalHttpHeaders())
        }
        val base = normalizeUrl(account.serverUrl)
        val epgMap = LinkedHashMap<String, String>()
        var hadAnySuccess = false
        var lastError: String? = null

        for (channel in channels.take(30)) {
            if (channel.streamId <= 0) continue
            try {
                val url = buildPlayerApiUrl(account.serverUrl, account.username, account.password, "action=get_short_epg&stream_id=${channel.streamId}&limit=2")
                val request = Request.Builder().url(url).get().build()
                httpClient.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        lastError = "HTTP ${resp.code}"
                        return@use
                    }
                    hadAnySuccess = true
                    val body = resp.body?.string().orEmpty()
                    if (body.startsWith("{")) {
                        val json = JSONObject(body)
                        val listings = json.optJSONArray("epg_listings")
                        if (listings != null && listings.length() > 0) {
                            val nowObj = listings.optJSONObject(0)
                            val nextObj = if (listings.length() > 1) listings.optJSONObject(1) else null
                            val nowTitle = decodeEpgText(nowObj?.optString("title", "").orEmpty())
                            val nextTitle = decodeEpgText(nextObj?.optString("title", "").orEmpty())
                            val summary = when {
                                nowTitle.isNotBlank() && nextTitle.isNotBlank() -> "Now: $nowTitle • Next: $nextTitle"
                                nowTitle.isNotBlank() -> "Now: $nowTitle"
                                else -> ""
                            }
                            if (summary.isNotBlank()) {
                                epgMap[channel.id] = summary
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                lastError = e.message ?: "EPG fetch error"
            }
        }

        if (hadAnySuccess || lastError == null) {
            ConditionalFetchResult.Success(epgMap, ConditionalHttpHeaders())
        } else {
            ConditionalFetchResult.Failure(lastError ?: "EPG sync failed")
        }
    }

    private fun decodeEpgText(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        return try {
            val decodedBytes = Base64.decode(trimmed, Base64.DEFAULT)
            val decoded = String(decodedBytes, Charsets.UTF_8).trim()
            if (decoded.isNotBlank() && decoded.none { it.code < 9 }) decoded else trimmed
        } catch (_: Exception) {
            trimmed
        }
    }

    /**
     * Step 2b: Extracts real video width, height, codec, bitrate, framerate, and audio channels
     * from a JSON "info" object returned by get_vod_info or get_series_info.
     */
    fun parseVideoAudioSpecsFromInfo(infoObj: JSONObject?, fallbackQuality: String = ""): String {
        if (infoObj == null) return fallbackQuality
        return try {
            val videoObj = infoObj.optJSONObject("video")
            val audioObj = infoObj.optJSONObject("audio")

            val width = videoObj?.optInt("width", 0) ?: infoObj.optInt("width", 0)
            val rawHeight = videoObj?.optInt("height", 0) ?: infoObj.optInt("height", 0)
            val effectiveHeight = when {
                rawHeight > 0 -> rawHeight
                width >= 7680 -> 4320
                width >= 3840 -> 2160
                width >= 1920 -> 1080
                width >= 1280 -> 720
                width > 0 -> 480
                else -> 0
            }

            val codecName = videoObj?.optString("codec_name", "")?.ifBlank {
                videoObj.optString("codec_long_name", "")
            } ?: infoObj.optString("video_codec", "")

            val fpsStr = videoObj?.optString("avg_frame_rate", "")?.ifBlank {
                videoObj.optString("r_frame_rate", "")
            } ?: infoObj.optString("framerate", "")
            val fps = QualityDetector.parseFrameRateString(fpsStr)

            val audioChannels = audioObj?.optInt("channels", 0) ?: 0
            val audioLayout = audioObj?.optString("channel_layout", "") ?: ""

            if (effectiveHeight > 0 || codecName.isNotBlank() || fps > 0f || audioChannels > 0) {
                QualityDetector.buildFromRealSpecs(
                    height = effectiveHeight,
                    frameRate = fps,
                    codecOrMime = codecName,
                    audioChannels = audioChannels,
                    audioLayout = audioLayout,
                    fallbackQuality = fallbackQuality
                )
            } else {
                fallbackQuality
            }
        } catch (e: Exception) {
            fallbackQuality
        }
    }

    /**
     * Step 2b: Fetches real video resolution/codec/framerate for a movie from get_vod_info.
     */
    suspend fun getVodVideoInfo(
        account: Account,
        vodId: Int,
        fallbackQuality: String = ""
    ): String? = withContext(Dispatchers.IO) {
        try {
            val url = buildPlayerApiUrl(account.serverUrl, account.username, account.password, "action=get_vod_info&vod_id=$vodId")
            val request = Request.Builder().url(url).build()
            val body = httpClient.newCall(request).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string().orEmpty() else ""
            }
            if (!body.startsWith("{")) return@withContext null

            val json = try { JSONObject(body) } catch (e: Exception) { return@withContext null }
            val info = json.optJSONObject("info")
            val movieData = json.optJSONObject("movie_data")

            val nameHint = movieData?.optString("name", "") ?: info?.optString("name", "") ?: ""
            val baseFallback = fallbackQuality.ifBlank {
                QualityDetector.detectFromNameAndCategory(nameHint)
            }

            val detected = parseVideoAudioSpecsFromInfo(info, baseFallback)
            detected.takeIf { it.isNotBlank() }
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Fetches complete Xtream VOD details (plot, cast, director, genre, release date, rating, duration,
     * backdrop, youtube_trailer, and tmdb_id) via action=get_vod_info&vod_id=ID.
     */
    suspend fun fetchVodDetails(
        account: Account,
        vodId: Int,
        fallbackQuality: String = ""
    ): XtreamVodDetails? = withContext(Dispatchers.IO) {
        try {
            val url = buildPlayerApiUrl(account.serverUrl, account.username, account.password, "action=get_vod_info&vod_id=$vodId")
            val request = Request.Builder().url(url).build()
            val body = httpClient.newCall(request).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string().orEmpty() else ""
            }
            if (!body.startsWith("{")) return@withContext null

            val json = try { JSONObject(body) } catch (e: Exception) { return@withContext null }
            val info = json.optJSONObject("info") ?: JSONObject()
            val movieData = json.optJSONObject("movie_data") ?: JSONObject()

            val name = movieData.optString("name", info.optString("name", "Movie $vodId")).trim()
            val streamIcon = info.optString("movie_image", movieData.optString("stream_icon", "")).trim()

            val backdropArr = info.optJSONArray("backdrop_path")
            val rawBackdrop = if (backdropArr != null && backdropArr.length() > 0) {
                backdropArr.optString(0, "").trim()
            } else {
                info.optString("backdrop_path", "").trim()
            }
            val backdrop = TmdbMetadataMatcher.normalizeTmdbImageUrl(rawBackdrop, size = "w1280")

            val plot = info.optString("plot", movieData.optString("plot", "")).trim()
            val cast = info.optString("cast", movieData.optString("cast", "")).trim()
            val director = info.optString("director", movieData.optString("director", "")).trim()
            val genre = info.optString("genre", movieData.optString("genre", "")).trim()

            val releaseDate = info.optString("releasedate", info.optString("release_date", movieData.optString("release_date", ""))).trim()

            val ratingRaw = info.optDouble("rating", movieData.optDouble("rating", 7.0))
            val rating = if (ratingRaw.isNaN() || ratingRaw <= 0.0) 7.0 else ratingRaw

            val durationSecs = info.optInt("duration_secs", movieData.optInt("duration_secs", 0))
            val duration = info.optString("duration", "").ifBlank {
                if (durationSecs > 0) "${durationSecs / 60}m" else ""
            }.trim()

            val youtubeTrailer = info.optString("youtube_trailer", movieData.optString("youtube_trailer", "")).trim()

            val tmdbId = info.optInt("tmdb_id", 0).let {
                if (it > 0) it else info.optString("tmdb_id", "").trim().toIntOrNull() ?: info.optInt("tmdb", 0)
            }

            val ext = movieData.optString("container_extension", "mp4").ifBlank { "mp4" }
            val detectedQuality = parseVideoAudioSpecsFromInfo(info, fallbackQuality.ifBlank {
                QualityDetector.detectFromNameAndCategory(name, genre)
            })

            XtreamVodDetails(
                vodId = vodId,
                name = name,
                streamIcon = streamIcon,
                backdrop = backdrop,
                plot = plot,
                cast = cast,
                director = director,
                genre = genre,
                releaseDate = releaseDate,
                rating = rating,
                duration = duration,
                youtubeTrailer = youtubeTrailer,
                tmdbId = tmdbId,
                quality = detectedQuality,
                containerExtension = ext
            )
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    // --- On-Demand Series Details (Fetched per series, not for the whole catalog) ---
    suspend fun getSeriesDetails(account: Account, seriesId: Int): SeriesDetails? = withContext(Dispatchers.IO) {
        try {
            val url = buildPlayerApiUrl(account.serverUrl, account.username, account.password, "action=get_series_info&series_id=$seriesId")
            val request = Request.Builder().url(url).build()
            val body = httpClient.newCall(request).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string().orEmpty() else ""
            }
            if (!body.startsWith("{")) return@withContext null

            val json = try { JSONObject(body) } catch (e: Exception) { return@withContext null }
            val info = json.optJSONObject("info") ?: JSONObject()
            val rawEpisodes = json.opt("episodes")

            val name = info.optString("name", "Series $seriesId")
            val cover = info.optString("cover", "")
            val plot = info.optString("plot", "")
            val cast = info.optString("cast", "")
            val director = info.optString("director", "")
            val genre = info.optString("genre", "")
            val releaseDate = info.optString("releaseDate", "")
            val ratingRaw = info.optDouble("rating", 8.2)
            val rating = if (ratingRaw.isNaN() || ratingRaw < 0.0) 8.2 else ratingRaw

            val backdropArr = info.optJSONArray("backdrop_path")
            val rawBackdrop = if (backdropArr != null && backdropArr.length() > 0) {
                backdropArr.optString(0, "").trim()
            } else {
                info.optString("backdrop_path", "").trim()
            }
            val backdrop = TmdbMetadataMatcher.normalizeTmdbImageUrl(rawBackdrop, size = "w1280")

            val youtubeTrailer = info.optString("youtube_trailer", "").trim()
            val tmdbId = info.optInt("tmdb_id", 0).let {
                if (it > 0) it else info.optString("tmdb_id", "").trim().toIntOrNull() ?: info.optInt("tmdb", 0)
            }

            val seriesBaseQuality = parseVideoAudioSpecsFromInfo(
                info,
                QualityDetector.detectFromNameAndCategory(name, genre)
            )

            val seasonsList = mutableListOf<Season>()
            val base = normalizeUrl(account.serverUrl)
            var bestEpisodeQuality = seriesBaseQuality

            // Xtream servers may return "episodes" as a JSONObject ({"1": [...], "2": [...]})
            // OR as a JSONArray ([[ep1, ep2], [ep1]]) or empty JSONArray ([]).
            val seasonEntries = mutableListOf<Pair<Int, JSONArray>>()
            when (rawEpisodes) {
                is JSONObject -> {
                    val keys = rawEpisodes.keys()
                    while (keys.hasNext()) {
                        val seasonNumStr = keys.next()
                        val seasonNum = seasonNumStr.toIntOrNull() ?: 1
                        val epArray = rawEpisodes.optJSONArray(seasonNumStr) ?: continue
                        seasonEntries.add(seasonNum to epArray)
                    }
                }
                is JSONArray -> {
                    for (idx in 0 until rawEpisodes.length()) {
                        val entry = rawEpisodes.opt(idx)
                        if (entry is JSONArray && entry.length() > 0) {
                            val firstSeasonNum = entry.optJSONObject(0)?.optInt("season", idx + 1) ?: (idx + 1)
                            seasonEntries.add(firstSeasonNum.coerceAtLeast(1) to entry)
                        }
                    }
                }
            }

            for ((seasonNum, epArray) in seasonEntries) {
                val epList = mutableListOf<Episode>()
                for (j in 0 until epArray.length()) {
                    try {
                        val epObj = epArray.optJSONObject(j) ?: continue
                        val epId = epObj.optString("id", "${seriesId}_${seasonNum}_${j + 1}")
                        val epNum = epObj.optInt("episode_num", j + 1)
                        val epTitle = epObj.optString("title", "Episode $epNum")
                        val ext = epObj.optString("container_extension", "mp4").ifBlank { "mp4" }
                        val epInfo = epObj.optJSONObject("info")
                        val epPlot = epInfo?.optString("plot", "") ?: ""
                        val duration = epInfo?.optInt("duration_secs", 2700) ?: 2700
                        val epCover = epInfo?.optString("movie_image", "")?.ifBlank { epObj.optString("cover", "") }.orEmpty().trim()

                        val epFallback = QualityDetector.detectFromNameAndCategory(epTitle, name, seriesBaseQuality)
                        val epQuality = parseVideoAudioSpecsFromInfo(epInfo, epFallback)
                        if (QualityDetector.rankForBadge(epQuality) > QualityDetector.rankForBadge(bestEpisodeQuality)) {
                            bestEpisodeQuality = epQuality
                        } else if (bestEpisodeQuality.isBlank() && epQuality.isNotBlank()) {
                            bestEpisodeQuality = epQuality
                        }

                        val streamUrl = "$base/series/${account.username}/${account.password}/$epId.$ext"

                        epList.add(
                            Episode(
                                id = epId,
                                episodeNum = epNum,
                                title = epTitle,
                                containerExtension = ext,
                                plot = epPlot,
                                durationSec = duration,
                                rating = 8.0,
                                coverUrl = epCover,
                                streamUrl = streamUrl,
                                seriesId = seriesId,
                                seasonNumber = seasonNum,
                                quality = epQuality
                            )
                        )
                    } catch (e: Exception) {
                        // Safe skip
                    }
                }

                seasonsList.add(
                    Season(
                        seasonNumber = seasonNum,
                        name = "Season $seasonNum",
                        episodeCount = epList.size,
                        episodes = epList
                    )
                )
            }

            SeriesDetails(
                seriesId = seriesId,
                name = name,
                cover = cover,
                backdrop = backdrop,
                plot = plot,
                cast = cast,
                director = director,
                genre = genre,
                releaseDate = releaseDate,
                rating = rating,
                seasons = seasonsList.sortedBy { it.seasonNumber },
                quality = bestEpisodeQuality,
                youtubeTrailer = youtubeTrailer,
                tmdbId = tmdbId
            )
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}

data class XtreamVodDetails(
    val vodId: Int,
    val name: String,
    val streamIcon: String,
    val backdrop: String,
    val plot: String,
    val cast: String,
    val director: String,
    val genre: String,
    val releaseDate: String,
    val rating: Double,
    val duration: String,
    val youtubeTrailer: String,
    val tmdbId: Int,
    val quality: String,
    val containerExtension: String
)
