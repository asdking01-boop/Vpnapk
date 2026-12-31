package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import com.example.data.api.TmdbProxyClient
import com.example.data.local.db.KrasDatabase
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.MediaItemEntity
import com.example.data.model.*
import com.example.data.sample.SampleData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class KrasRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("kras_tv_prefs", Context.MODE_PRIVATE)

    private val db = KrasDatabase.getInstance(context)
    val mediaDao = db.mediaDao()

    init {
        migrateStoredTmdbProxyUrl()
        migrateLegacyGlobalSyncListsIfPresent()
    }

    private fun resolveUserKey(krasAccountId: String? = null): String {
        val explicit = krasAccountId?.trim().orEmpty()
        val id = explicit.ifEmpty { getActiveAccount().id.trim() }.ifEmpty { "demo" }
        return id.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
    }

    private fun favoritesKeyForUser(krasAccountId: String? = null): String =
        "favorites_list_v2_${resolveUserKey(krasAccountId)}"

    private fun watchlistKeyForUser(krasAccountId: String? = null): String =
        "tmdb_watchlist_items_v2_${resolveUserKey(krasAccountId)}"

    private fun ratingsKeyForUser(krasAccountId: String? = null): String =
        "tmdb_user_ratings_v2_${resolveUserKey(krasAccountId)}"

    private fun pendingMutationsKeyForUser(krasAccountId: String? = null): String =
        "tmdb_pending_mutations_v2_${resolveUserKey(krasAccountId)}"

    /**
     * Migrates legacy un-scoped favorites/watchlist/ratings keys to the active user's scoped keys
     * and removes the legacy un-scoped keys so users never share TMDb sync lists.
     */
    private fun migrateLegacyGlobalSyncListsIfPresent() {
        val activeUserKey = resolveUserKey(null)
        val editor = prefs.edit()
        var migratedAny = false

        val legacyFavs = prefs.getString("favorites_list", null)
        if (legacyFavs != null) {
            val targetKey = "favorites_list_v2_$activeUserKey"
            if (!prefs.contains(targetKey)) {
                editor.putString(targetKey, legacyFavs)
            }
            editor.remove("favorites_list")
            migratedAny = true
        }

        val legacyWatchlist = prefs.getString("tmdb_watchlist_items", null)
        if (legacyWatchlist != null) {
            val targetKey = "tmdb_watchlist_items_v2_$activeUserKey"
            if (!prefs.contains(targetKey)) {
                editor.putString(targetKey, legacyWatchlist)
            }
            editor.remove("tmdb_watchlist_items")
            migratedAny = true
        }

        val legacyRatings = prefs.getString("tmdb_user_ratings", null)
        if (legacyRatings != null) {
            val targetKey = "tmdb_user_ratings_v2_$activeUserKey"
            if (!prefs.contains(targetKey)) {
                editor.putString(targetKey, legacyRatings)
            }
            editor.remove("tmdb_user_ratings")
            migratedAny = true
        }

        if (migratedAny) {
            editor.apply()
        }
    }

    // --- Accounts ---
    fun getAccounts(): List<Account> {
        val jsonStr = prefs.getString("saved_accounts", null) ?: return listOf(SampleData.demoAccount)
        val list = mutableListOf<Account>()
        try {
            val array = JSONArray(jsonStr)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(
                    Account(
                        id = obj.getString("id"),
                        name = obj.getString("name"),
                        serverUrl = obj.getString("serverUrl"),
                        username = obj.getString("username"),
                        password = obj.getString("password"),
                        isActive = obj.optBoolean("isActive", false),
                        status = obj.optString("status", "Active"),
                        expDate = obj.optString("expDate", ""),
                        maxConnections = obj.optString("maxConnections", "1"),
                        isDemo = obj.optBoolean("isDemo", false),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        activationDate = obj.optString("activationDate", "")
                    )
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        if (list.isEmpty()) {
            list.add(SampleData.demoAccount)
        }
        return list
    }

    fun saveAccounts(accounts: List<Account>) {
        try {
            val array = JSONArray()
            for (acc in accounts) {
                val obj = JSONObject().apply {
                    put("id", acc.id)
                    put("name", acc.name)
                    put("serverUrl", acc.serverUrl)
                    put("username", acc.username)
                    put("password", acc.password)
                    put("isActive", acc.isActive)
                    put("status", acc.status)
                    put("expDate", acc.expDate)
                    put("maxConnections", acc.maxConnections)
                    put("isDemo", acc.isDemo)
                    put("createdAt", acc.createdAt)
                    put("activationDate", acc.activationDate)
                }
                array.put(obj)
            }
            prefs.edit().putString("saved_accounts", array.toString()).apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun getActiveAccount(): Account {
        val accounts = getAccounts()
        return accounts.firstOrNull { it.isActive } ?: accounts.first()
    }

    fun setActiveAccount(accountId: String) {
        val accounts = getAccounts().map {
            it.copy(isActive = (it.id == accountId))
        }
        saveAccounts(accounts)
    }

    fun addAccount(account: Account) {
        val existing = getAccounts().filter { it.id != account.id }
        val updated = existing.map { it.copy(isActive = false) } + account.copy(isActive = true)
        saveAccounts(updated)
    }

    fun updateAccountSubscription(updatedAccount: Account) {
        val existing = getAccounts()
        if (existing.none { it.id == updatedAccount.id }) return
        val updated = existing.map { acc ->
            if (acc.id == updatedAccount.id) {
                acc.copy(
                    status = updatedAccount.status,
                    expDate = updatedAccount.expDate,
                    activationDate = updatedAccount.activationDate.ifBlank { acc.activationDate },
                    maxConnections = updatedAccount.maxConnections.ifBlank { acc.maxConnections }
                )
            } else {
                acc
            }
        }
        saveAccounts(updated)
    }

    fun removeAccount(accountId: String) {
        val remaining = getAccounts().filter { it.id != accountId }
        val finalAccounts = if (remaining.none { it.isActive } && remaining.isNotEmpty()) {
            remaining.mapIndexed { idx, acc -> if (idx == 0) acc.copy(isActive = true) else acc }
        } else remaining
        saveAccounts(if (finalAccounts.isEmpty()) listOf(SampleData.demoAccount) else finalAccounts)
    }

    // --- Favorites (Scoped Per KRAS TV User) ---
    private fun getFavoritesRaw(krasAccountId: String? = null): List<FavoriteItem> {
        val jsonStr = prefs.getString(favoritesKeyForUser(krasAccountId), null) ?: return emptyList()
        val list = mutableListOf<FavoriteItem>()
        val tracker = ChannelNameNormalizer.ChannelGroupingTracker()
        try {
            val array = JSONArray(jsonStr)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val title = obj.getString("title")
                val computed = tracker.nextChannel(title)
                val savedGroupKey = obj.optString("groupKey", "").ifEmpty { computed.groupKey }
                val savedSeq = if (obj.has("seq")) obj.optInt("seq", computed.seq) else computed.seq
                val savedGroupOrder = if (obj.has("groupOrder") && obj.optInt("groupOrder", -1) >= 0) {
                    obj.optInt("groupOrder", computed.groupOrder)
                } else {
                    computed.groupOrder
                }
                val savedServerOrder = if (obj.has("serverOrder") && obj.optInt("serverOrder", -1) >= 0) {
                    obj.optInt("serverOrder", computed.serverOrder)
                } else {
                    computed.serverOrder
                }
                list.add(
                    FavoriteItem(
                        id = obj.getString("id"),
                        mediaId = obj.getString("mediaId"),
                        type = MediaType.valueOf(obj.getString("type")),
                        title = title,
                        posterUrl = obj.optString("posterUrl", ""),
                        rating = obj.optDouble("rating", 0.0),
                        year = obj.optString("year", ""),
                        categoryName = obj.optString("categoryName", ""),
                        streamUrl = obj.optString("streamUrl", ""),
                        timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                        groupKey = savedGroupKey,
                        seq = savedSeq,
                        groupOrder = savedGroupOrder,
                        serverOrder = savedServerOrder,
                        quality = obj.optString("quality", "").ifBlank {
                            QualityDetector.detectFromNameAndCategory(title, obj.optString("categoryName", ""))
                        },
                        tmdbId = obj.optInt("tmdbId", 0)
                    )
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return deduplicateFavorites(list)
    }

    private fun deduplicateFavorites(items: List<FavoriteItem>): List<FavoriteItem> {
        val map = LinkedHashMap<String, FavoriteItem>()
        for (fav in items) {
            val key = if (fav.type != MediaType.LIVE && fav.tmdbId > 0) {
                "${fav.type.name}:tmdb:${fav.tmdbId}"
            } else {
                "${fav.type.name}:id:${fav.mediaId}"
            }
            val existing = map[key]
            if (existing == null) {
                map[key] = fav
            } else if (existing.streamUrl.isBlank() && fav.streamUrl.isNotBlank()) {
                map[key] = fav
            }
        }
        return map.values.toList()
    }

    fun getFavorites(
        order: LiveChannelOrder = getUserSettings().liveChannelOrder,
        krasAccountId: String? = null
    ): List<FavoriteItem> {
        val raw = getFavoritesRaw(krasAccountId)
        return ChannelNameNormalizer.sortFavorites(raw, order)
    }

    fun toggleFavorite(item: MediaItem, krasAccountId: String? = null): Boolean {
        val userKey = resolveUserKey(krasAccountId)
        val list = getFavoritesRaw(userKey).toMutableList()
        val existing = list.find {
            it.mediaId == item.id ||
                (item.type != MediaType.LIVE && item.tmdbId > 0 && it.tmdbId == item.tmdbId && it.type == item.type)
        }
        val isAdded: Boolean
        if (existing != null) {
            list.remove(existing)
            isAdded = false
        } else {
            val norm = ChannelNameNormalizer.normalize(item.name)
            val resolvedQuality = item.quality.ifBlank { item.resolution }.ifBlank {
                QualityDetector.detectFromNameAndCategory(item.name, item.categoryName)
            }
            list.add(
                FavoriteItem(
                    id = java.util.UUID.randomUUID().toString(),
                    mediaId = item.id,
                    type = item.type,
                    title = item.name,
                    posterUrl = item.streamIcon,
                    rating = item.rating,
                    year = item.year,
                    categoryName = item.categoryName,
                    streamUrl = item.streamUrl,
                    groupKey = item.groupKey.ifBlank { norm.groupKey },
                    seq = if (item.groupKey.isNotBlank()) item.seq else norm.seq,
                    groupOrder = item.groupOrder,
                    serverOrder = item.serverOrder,
                    quality = resolvedQuality,
                    tmdbId = item.tmdbId
                )
            )
            isAdded = true
        }
        val tracker = ChannelNameNormalizer.ChannelGroupingTracker()
        val updatedList = deduplicateFavorites(list).map { fav ->
            val computed = tracker.nextChannel(fav.title)
            if (fav.groupOrder == 0 && fav.serverOrder == 0) {
                fav.copy(
                    groupKey = computed.groupKey,
                    seq = computed.seq,
                    groupOrder = computed.groupOrder,
                    serverOrder = computed.serverOrder
                )
            } else {
                fav
            }
        }
        saveFavoritesList(updatedList, userKey)

        if (item.type == MediaType.MOVIE || item.type == MediaType.SERIES) {
            recordPendingTmdbMutation(
                PendingTmdbMutation(
                    krasAccountId = userKey,
                    tmdbId = item.tmdbId.takeIf { it > 0 } ?: (existing?.tmdbId ?: 0),
                    mediaId = item.id,
                    mediaType = item.type.name,
                    title = item.name,
                    year = item.year,
                    category = TmdbMutationCategory.FAVORITE,
                    action = if (isAdded) TmdbMutationAction.ADD else TmdbMutationAction.REMOVE
                )
            )
        }
        return isAdded
    }

    private fun saveFavoritesList(updatedList: List<FavoriteItem>, krasAccountId: String? = null) {
        try {
            val deduplicated = deduplicateFavorites(updatedList)
            val array = JSONArray()
            for (fav in deduplicated) {
                val obj = JSONObject().apply {
                    put("id", fav.id)
                    put("mediaId", fav.mediaId)
                    put("type", fav.type.name)
                    put("title", fav.title)
                    put("posterUrl", fav.posterUrl)
                    put("rating", fav.rating)
                    put("year", fav.year)
                    put("categoryName", fav.categoryName)
                    put("streamUrl", fav.streamUrl)
                    put("timestamp", fav.timestamp)
                    put("groupKey", fav.groupKey)
                    put("seq", fav.seq)
                    put("groupOrder", fav.groupOrder)
                    put("serverOrder", fav.serverOrder)
                    put("quality", fav.quality)
                    put("tmdbId", fav.tmdbId)
                }
                array.put(obj)
            }
            prefs.edit().putString(favoritesKeyForUser(krasAccountId), array.toString()).apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun isFavorite(mediaId: String, krasAccountId: String? = null): Boolean {
        return getFavoritesRaw(krasAccountId).any { it.mediaId == mediaId }
    }

    // --- Watchlist (Scoped Per KRAS TV User + TMDb Two-Way Sync) ---
    fun getWatchlist(krasAccountId: String? = null): List<TmdbWatchlistItem> {
        val jsonStr = prefs.getString(watchlistKeyForUser(krasAccountId), null) ?: return emptyList()
        val list = mutableListOf<TmdbWatchlistItem>()
        try {
            val array = JSONArray(jsonStr)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(
                    TmdbWatchlistItem(
                        id = obj.optString("id", java.util.UUID.randomUUID().toString()),
                        mediaId = obj.optString("mediaId", ""),
                        tmdbId = obj.optInt("tmdbId", 0),
                        type = try { MediaType.valueOf(obj.optString("type", "MOVIE")) } catch (_: Exception) { MediaType.MOVIE },
                        title = obj.optString("title", ""),
                        posterUrl = obj.optString("posterUrl", ""),
                        rating = obj.optDouble("rating", 0.0),
                        year = obj.optString("year", ""),
                        categoryName = obj.optString("categoryName", ""),
                        streamUrl = obj.optString("streamUrl", ""),
                        timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                    )
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return deduplicateWatchlist(list)
    }

    private fun deduplicateWatchlist(items: List<TmdbWatchlistItem>): List<TmdbWatchlistItem> {
        val map = LinkedHashMap<String, TmdbWatchlistItem>()
        for (item in items) {
            val key = if (item.tmdbId > 0) {
                "${item.type.name}:tmdb:${item.tmdbId}"
            } else {
                "${item.type.name}:id:${item.mediaId.ifBlank { item.title.lowercase() }}"
            }
            if (!map.containsKey(key)) {
                map[key] = item
            }
        }
        return map.values.toList()
    }

    private fun saveWatchlist(items: List<TmdbWatchlistItem>, krasAccountId: String? = null) {
        try {
            val deduplicated = deduplicateWatchlist(items)
            val array = JSONArray()
            for (item in deduplicated) {
                val obj = JSONObject().apply {
                    put("id", item.id)
                    put("mediaId", item.mediaId)
                    put("tmdbId", item.tmdbId)
                    put("type", item.type.name)
                    put("title", item.title)
                    put("posterUrl", item.posterUrl)
                    put("rating", item.rating)
                    put("year", item.year)
                    put("categoryName", item.categoryName)
                    put("streamUrl", item.streamUrl)
                    put("timestamp", item.timestamp)
                }
                array.put(obj)
            }
            prefs.edit().putString(watchlistKeyForUser(krasAccountId), array.toString()).apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun toggleWatchlist(item: MediaItem, krasAccountId: String? = null): Boolean {
        val userKey = resolveUserKey(krasAccountId)
        val list = getWatchlist(userKey).toMutableList()
        val existing = list.find {
            it.mediaId == item.id || (item.tmdbId > 0 && it.tmdbId == item.tmdbId && it.type == item.type)
        }
        val isAdded: Boolean
        if (existing != null) {
            list.remove(existing)
            isAdded = false
        } else {
            list.add(
                0,
                TmdbWatchlistItem(
                    id = java.util.UUID.randomUUID().toString(),
                    mediaId = item.id,
                    tmdbId = item.tmdbId,
                    type = item.type,
                    title = item.name,
                    posterUrl = item.streamIcon,
                    rating = item.rating,
                    year = item.year,
                    categoryName = item.categoryName,
                    streamUrl = item.streamUrl
                )
            )
            isAdded = true
        }
        saveWatchlist(list, userKey)

        if (item.type == MediaType.MOVIE || item.type == MediaType.SERIES) {
            recordPendingTmdbMutation(
                PendingTmdbMutation(
                    krasAccountId = userKey,
                    tmdbId = item.tmdbId.takeIf { it > 0 } ?: (existing?.tmdbId ?: 0),
                    mediaId = item.id,
                    mediaType = item.type.name,
                    title = item.name,
                    year = item.year,
                    category = TmdbMutationCategory.WATCHLIST,
                    action = if (isAdded) TmdbMutationAction.ADD else TmdbMutationAction.REMOVE
                )
            )
        }
        return isAdded
    }

    fun isInWatchlist(mediaId: String, krasAccountId: String? = null): Boolean {
        return getWatchlist(krasAccountId).any { it.mediaId == mediaId }
    }

    // --- User Ratings (Scoped Per KRAS TV User + TMDb Two-Way Sync) ---
    fun getUserRatings(krasAccountId: String? = null): List<TmdbUserRatingItem> {
        val jsonStr = prefs.getString(ratingsKeyForUser(krasAccountId), null) ?: return emptyList()
        val list = mutableListOf<TmdbUserRatingItem>()
        try {
            val array = JSONArray(jsonStr)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(
                    TmdbUserRatingItem(
                        mediaId = obj.optString("mediaId", ""),
                        tmdbId = obj.optInt("tmdbId", 0),
                        type = try { MediaType.valueOf(obj.optString("type", "MOVIE")) } catch (_: Exception) { MediaType.MOVIE },
                        title = obj.optString("title", ""),
                        posterUrl = obj.optString("posterUrl", ""),
                        year = obj.optString("year", ""),
                        userRating = obj.optDouble("userRating", 0.0),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return deduplicateRatings(list)
    }

    private fun deduplicateRatings(items: List<TmdbUserRatingItem>): List<TmdbUserRatingItem> {
        val map = LinkedHashMap<String, TmdbUserRatingItem>()
        for (item in items) {
            val key = if (item.tmdbId > 0) {
                "${item.type.name}:tmdb:${item.tmdbId}"
            } else {
                "${item.type.name}:id:${item.mediaId.ifBlank { item.title.lowercase() }}"
            }
            val existing = map[key]
            if (existing == null || item.updatedAt >= existing.updatedAt) {
                map[key] = item
            }
        }
        return map.values.toList()
    }

    private fun saveUserRatings(items: List<TmdbUserRatingItem>, krasAccountId: String? = null) {
        try {
            val deduplicated = deduplicateRatings(items)
            val array = JSONArray()
            for (item in deduplicated) {
                val obj = JSONObject().apply {
                    put("mediaId", item.mediaId)
                    put("tmdbId", item.tmdbId)
                    put("type", item.type.name)
                    put("title", item.title)
                    put("posterUrl", item.posterUrl)
                    put("year", item.year)
                    put("userRating", item.userRating)
                    put("updatedAt", item.updatedAt)
                }
                array.put(obj)
            }
            prefs.edit().putString(ratingsKeyForUser(krasAccountId), array.toString()).apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun setUserRating(item: MediaItem, rating: Double, krasAccountId: String? = null) {
        val userKey = resolveUserKey(krasAccountId)
        val clamped = rating.coerceIn(0.5, 10.0)
        val nowMs = System.currentTimeMillis()
        val list = getUserRatings(userKey).filterNot {
            it.mediaId == item.id || (item.tmdbId > 0 && it.tmdbId == item.tmdbId && it.type == item.type)
        }.toMutableList()
        list.add(
            0,
            TmdbUserRatingItem(
                mediaId = item.id,
                tmdbId = item.tmdbId,
                type = item.type,
                title = item.name,
                posterUrl = item.streamIcon,
                year = item.year,
                userRating = clamped,
                updatedAt = nowMs
            )
        )
        saveUserRatings(list, userKey)

        if (item.type == MediaType.MOVIE || item.type == MediaType.SERIES) {
            recordPendingTmdbMutation(
                PendingTmdbMutation(
                    krasAccountId = userKey,
                    tmdbId = item.tmdbId,
                    mediaId = item.id,
                    mediaType = item.type.name,
                    title = item.name,
                    year = item.year,
                    category = TmdbMutationCategory.RATING,
                    action = TmdbMutationAction.RATE,
                    userRating = clamped,
                    updatedAtMs = nowMs
                )
            )
        }
    }

    fun getUserRating(mediaId: String, krasAccountId: String? = null): Double? {
        return getUserRatings(krasAccountId).find { it.mediaId == mediaId }?.userRating
    }

    // --- Offline Mutation Queue & Conflict Tracking (Scoped Per KRAS TV User) ---
    fun getPendingTmdbMutations(krasAccountId: String? = null): List<PendingTmdbMutation> {
        val userKey = resolveUserKey(krasAccountId)
        val jsonStr = prefs.getString(pendingMutationsKeyForUser(userKey), null) ?: return emptyList()
        val list = mutableListOf<PendingTmdbMutation>()
        try {
            val arr = JSONArray(jsonStr)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val category = try {
                    TmdbMutationCategory.valueOf(obj.optString("category", "FAVORITE"))
                } catch (_: Exception) {
                    TmdbMutationCategory.FAVORITE
                }
                val action = try {
                    TmdbMutationAction.valueOf(obj.optString("action", "ADD"))
                } catch (_: Exception) {
                    TmdbMutationAction.ADD
                }
                list.add(
                    PendingTmdbMutation(
                        krasAccountId = obj.optString("krasAccountId", userKey),
                        tmdbId = obj.optInt("tmdbId", 0),
                        mediaId = obj.optString("mediaId", ""),
                        mediaType = obj.optString("mediaType", "MOVIE"),
                        title = obj.optString("title", ""),
                        year = obj.optString("year", ""),
                        category = category,
                        action = action,
                        userRating = obj.optDouble("userRating", 0.0),
                        updatedAtMs = obj.optLong("updatedAtMs", 0L)
                    )
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return list
    }

    fun recordPendingTmdbMutation(mutation: PendingTmdbMutation) {
        val userKey = resolveUserKey(mutation.krasAccountId)
        val existing = getPendingTmdbMutations(userKey)
            .filterNot { it.deduplicationKey == mutation.deduplicationKey }
            .toMutableList()
        existing.add(mutation.copy(krasAccountId = userKey))
        savePendingTmdbMutations(existing, userKey)
    }

    fun clearPendingTmdbMutations(krasAccountId: String? = null) {
        val userKey = resolveUserKey(krasAccountId)
        prefs.edit().remove(pendingMutationsKeyForUser(userKey)).apply()
    }

    private fun savePendingTmdbMutations(mutations: List<PendingTmdbMutation>, krasAccountId: String? = null) {
        try {
            val userKey = resolveUserKey(krasAccountId)
            val arr = JSONArray()
            for (m in mutations) {
                arr.put(
                    JSONObject().apply {
                        put("krasAccountId", userKey)
                        put("tmdbId", m.tmdbId)
                        put("mediaId", m.mediaId)
                        put("mediaType", m.normalizedMediaType)
                        put("title", m.title)
                        put("year", m.year)
                        put("category", m.category.name)
                        put("action", m.action.name)
                        put("userRating", m.userRating)
                        put("updatedAtMs", m.updatedAtMs)
                    }
                )
            }
            prefs.edit().putString(pendingMutationsKeyForUser(userKey), arr.toString()).apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun getLocalTmdbSyncFavorites(krasAccountId: String? = null): List<TmdbSyncItem> {
        return getFavoritesRaw(krasAccountId)
            .filter { it.type == MediaType.MOVIE || it.type == MediaType.SERIES }
            .map { fav ->
                TmdbSyncItem(
                    tmdbId = fav.tmdbId,
                    mediaType = if (fav.type == MediaType.SERIES) "SERIES" else "MOVIE",
                    title = fav.title,
                    posterUrl = fav.posterUrl,
                    releaseYear = fav.year,
                    rating = fav.rating,
                    favorite = true,
                    updatedAtMs = fav.timestamp
                )
            }
    }

    fun getLocalTmdbSyncWatchlist(krasAccountId: String? = null): List<TmdbSyncItem> {
        return getWatchlist(krasAccountId)
            .filter { it.type == MediaType.MOVIE || it.type == MediaType.SERIES }
            .map { wl ->
                TmdbSyncItem(
                    tmdbId = wl.tmdbId,
                    mediaType = if (wl.type == MediaType.SERIES) "SERIES" else "MOVIE",
                    title = wl.title,
                    posterUrl = wl.posterUrl,
                    releaseYear = wl.year,
                    rating = wl.rating,
                    watchlist = true,
                    updatedAtMs = wl.timestamp
                )
            }
    }

    fun getLocalTmdbSyncRatings(krasAccountId: String? = null): List<TmdbSyncItem> {
        return getUserRatings(krasAccountId)
            .filter { (it.type == MediaType.MOVIE || it.type == MediaType.SERIES) && it.userRating >= 0.5 }
            .map { rt ->
                TmdbSyncItem(
                    tmdbId = rt.tmdbId,
                    mediaType = if (rt.type == MediaType.SERIES) "SERIES" else "MOVIE",
                    title = rt.title,
                    posterUrl = rt.posterUrl,
                    releaseYear = rt.year,
                    rating = rt.userRating,
                    userRating = rt.userRating,
                    updatedAtMs = rt.updatedAt
                )
            }
    }

    /**
     * Merges remote TMDb Favorites, Watchlist, and Ratings into local KRAS TV persistence
     * for a specific KRAS TV user (`krasAccountId`) using a deterministic conflict resolution policy:
     * 1. Tombstone Protection: Items explicitly removed locally while offline (`PendingTmdbMutation` with `REMOVE`)
     *    are not resurrected by a stale remote list.
     * 2. Deduplicated Union: Additions from both TMDb and KRAS TV are merged without duplicate records.
     * 3. Latest-Timestamp Wins for Ratings: If an item is rated on both sides, the newer rating wins.
     */
    fun mergeTmdbSyncedData(
        remoteFavorites: List<TmdbSyncItem>,
        remoteWatchlist: List<TmdbSyncItem>,
        remoteRatings: List<TmdbSyncItem>,
        krasAccountId: String? = null
    ) {
        val userKey = resolveUserKey(krasAccountId)
        val pendingMutations = getPendingTmdbMutations(userKey)
        val removedFavTmdbIds = pendingMutations
            .filter { it.category == TmdbMutationCategory.FAVORITE && it.action == TmdbMutationAction.REMOVE }
            .map { "${it.normalizedMediaType}:${it.tmdbId}" }
            .toSet()
        val removedFavTitles = pendingMutations
            .filter { it.category == TmdbMutationCategory.FAVORITE && it.action == TmdbMutationAction.REMOVE && it.title.isNotBlank() }
            .map { "${it.normalizedMediaType}:${it.title.lowercase()}" }
            .toSet()

        val removedWlTmdbIds = pendingMutations
            .filter { it.category == TmdbMutationCategory.WATCHLIST && it.action == TmdbMutationAction.REMOVE }
            .map { "${it.normalizedMediaType}:${it.tmdbId}" }
            .toSet()
        val removedWlTitles = pendingMutations
            .filter { it.category == TmdbMutationCategory.WATCHLIST && it.action == TmdbMutationAction.REMOVE && it.title.isNotBlank() }
            .map { "${it.normalizedMediaType}:${it.title.lowercase()}" }
            .toSet()

        // 1. Merge Favorites (Movies & TV Series)
        val currentFavorites = getFavoritesRaw(userKey).toMutableList()
        var favChanged = false
        for (remote in remoteFavorites) {
            val normType = remote.normalizedMediaType
            if (remote.tmdbId > 0 && "$normType:${remote.tmdbId}" in removedFavTmdbIds) continue
            if (remote.title.isNotBlank() && "$normType:${remote.title.lowercase()}" in removedFavTitles) continue

            val targetType = if (normType == "SERIES") MediaType.SERIES else MediaType.MOVIE
            val existingIdx = currentFavorites.indexOfFirst { fav ->
                fav.type == targetType && (
                    (remote.tmdbId > 0 && fav.tmdbId == remote.tmdbId) ||
                        fav.title.equals(remote.title, ignoreCase = true)
                    )
            }
            if (existingIdx >= 0) {
                val existing = currentFavorites[existingIdx]
                if (existing.tmdbId == 0 && remote.tmdbId > 0) {
                    currentFavorites[existingIdx] = existing.copy(
                        tmdbId = remote.tmdbId,
                        posterUrl = existing.posterUrl.ifBlank { remote.posterUrl },
                        year = existing.year.ifBlank { remote.releaseYear }
                    )
                    favChanged = true
                }
            } else if (remote.title.isNotBlank()) {
                val norm = ChannelNameNormalizer.normalize(remote.title)
                val typeSlug = if (targetType == MediaType.SERIES) "tv" else "movie"
                currentFavorites.add(
                    FavoriteItem(
                        id = java.util.UUID.randomUUID().toString(),
                        mediaId = "tmdb_${typeSlug}_${remote.tmdbId}",
                        type = targetType,
                        title = remote.title,
                        posterUrl = remote.posterUrl,
                        rating = remote.rating,
                        year = remote.releaseYear,
                        categoryName = "TMDb Synced",
                        streamUrl = "",
                        groupKey = norm.groupKey,
                        seq = norm.seq,
                        tmdbId = remote.tmdbId
                    )
                )
                favChanged = true
            }
        }
        if (favChanged) {
            saveFavoritesList(currentFavorites, userKey)
        }

        // 2. Merge Watchlist (Movies & TV Series)
        val currentWatchlist = getWatchlist(userKey).toMutableList()
        var wlChanged = false
        for (remote in remoteWatchlist) {
            val normType = remote.normalizedMediaType
            if (remote.tmdbId > 0 && "$normType:${remote.tmdbId}" in removedWlTmdbIds) continue
            if (remote.title.isNotBlank() && "$normType:${remote.title.lowercase()}" in removedWlTitles) continue

            val targetType = if (normType == "SERIES") MediaType.SERIES else MediaType.MOVIE
            val exists = currentWatchlist.any { wl ->
                wl.type == targetType && (
                    (remote.tmdbId > 0 && wl.tmdbId == remote.tmdbId) ||
                        wl.title.equals(remote.title, ignoreCase = true)
                    )
            }
            if (!exists && remote.title.isNotBlank()) {
                val typeSlug = if (targetType == MediaType.SERIES) "tv" else "movie"
                currentWatchlist.add(
                    TmdbWatchlistItem(
                        id = java.util.UUID.randomUUID().toString(),
                        mediaId = "tmdb_${typeSlug}_${remote.tmdbId}",
                        tmdbId = remote.tmdbId,
                        type = targetType,
                        title = remote.title,
                        posterUrl = remote.posterUrl,
                        rating = remote.rating,
                        year = remote.releaseYear,
                        categoryName = "TMDb Watchlist"
                    )
                )
                wlChanged = true
            }
        }
        if (wlChanged) {
            saveWatchlist(currentWatchlist, userKey)
        }

        // 3. Merge User Ratings (Latest Timestamp Wins)
        val currentRatings = getUserRatings(userKey).toMutableList()
        var ratingsChanged = false
        for (remote in remoteRatings) {
            val effectiveRating = if (remote.userRating > 0.0) remote.userRating else remote.rating
            if (effectiveRating <= 0.0) continue
            val normType = remote.normalizedMediaType
            val targetType = if (normType == "SERIES") MediaType.SERIES else MediaType.MOVIE
            val existingIdx = currentRatings.indexOfFirst { rt ->
                rt.type == targetType && (
                    (remote.tmdbId > 0 && rt.tmdbId == remote.tmdbId) ||
                        rt.title.equals(remote.title, ignoreCase = true)
                    )
            }
            if (existingIdx >= 0) {
                val existing = currentRatings[existingIdx]
                if (remote.updatedAtMs > existing.updatedAt && existing.userRating != effectiveRating) {
                    currentRatings[existingIdx] = existing.copy(
                        tmdbId = if (existing.tmdbId > 0) existing.tmdbId else remote.tmdbId,
                        userRating = effectiveRating,
                        updatedAt = remote.updatedAtMs
                    )
                    ratingsChanged = true
                }
            } else if (remote.title.isNotBlank()) {
                val typeSlug = if (targetType == MediaType.SERIES) "tv" else "movie"
                currentRatings.add(
                    TmdbUserRatingItem(
                        mediaId = "tmdb_${typeSlug}_${remote.tmdbId}",
                        tmdbId = remote.tmdbId,
                        type = targetType,
                        title = remote.title,
                        posterUrl = remote.posterUrl,
                        year = remote.releaseYear,
                        userRating = effectiveRating,
                        updatedAt = remote.updatedAtMs.takeIf { it > 0L } ?: System.currentTimeMillis()
                    )
                )
                ratingsChanged = true
            }
        }
        if (ratingsChanged) {
            saveUserRatings(currentRatings, userKey)
        }

        // Clear replayed offline mutations after successful merge
        clearPendingTmdbMutations(userKey)
    }

    /**
     * Clears TMDb-synced items for a disconnected user while keeping Live TV favorites intact.
     */
    fun clearTmdbSyncedDataOnDisconnect(krasAccountId: String? = null) {
        val userKey = resolveUserKey(krasAccountId)
        val liveOnlyFavs = getFavoritesRaw(userKey).filter { it.type == MediaType.LIVE }
        saveFavoritesList(liveOnlyFavs, userKey)
        prefs.edit()
            .remove(watchlistKeyForUser(userKey))
            .remove(ratingsKeyForUser(userKey))
            .remove(pendingMutationsKeyForUser(userKey))
            .apply()
    }

    // --- Watch History ---
    fun getWatchHistory(): List<WatchProgress> {
        val jsonStr = prefs.getString("watch_history", null) ?: return emptyList()
        val list = mutableListOf<WatchProgress>()
        try {
            val array = JSONArray(jsonStr)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(
                    WatchProgress(
                        id = obj.getString("id"),
                        mediaId = obj.getString("mediaId"),
                        title = obj.getString("title"),
                        type = MediaType.valueOf(obj.getString("type")),
                        posterUrl = obj.optString("posterUrl", ""),
                        positionMs = obj.getLong("positionMs"),
                        durationMs = obj.getLong("durationMs"),
                        seasonNum = if (obj.has("seasonNum")) obj.getInt("seasonNum") else null,
                        episodeNum = if (obj.has("episodeNum")) obj.getInt("episodeNum") else null,
                        streamUrl = obj.optString("streamUrl", ""),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return list.sortedByDescending { it.updatedAt }
    }

    fun saveWatchProgress(progress: WatchProgress) {
        val list = getWatchHistory().filter { it.mediaId != progress.mediaId }.toMutableList()
        list.add(0, progress)
        val trimmed = list.take(50)
        try {
            val array = JSONArray()
            for (wp in trimmed) {
                val obj = JSONObject().apply {
                    put("id", wp.id)
                    put("mediaId", wp.mediaId)
                    put("title", wp.title)
                    put("type", wp.type.name)
                    put("posterUrl", wp.posterUrl)
                    put("positionMs", wp.positionMs)
                    put("durationMs", wp.durationMs)
                    if (wp.seasonNum != null) put("seasonNum", wp.seasonNum)
                    if (wp.episodeNum != null) put("episodeNum", wp.episodeNum)
                    put("streamUrl", wp.streamUrl)
                    put("updatedAt", wp.updatedAt)
                }
                array.put(obj)
            }
            prefs.edit().putString("watch_history", array.toString()).apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // --- Downloads ---
    fun getDownloads(): List<DownloadItem> {
        val jsonStr = prefs.getString("downloads_list", null) ?: return emptyList()
        val list = mutableListOf<DownloadItem>()
        try {
            val array = JSONArray(jsonStr)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(
                    DownloadItem(
                        id = obj.getString("id"),
                        mediaId = obj.getString("mediaId"),
                        title = obj.getString("title"),
                        type = MediaType.valueOf(obj.getString("type")),
                        posterUrl = obj.optString("posterUrl", ""),
                        status = DownloadStatus.valueOf(obj.getString("status")),
                        progress = obj.getDouble("progress").toFloat(),
                        downloadedBytes = obj.getLong("downloadedBytes"),
                        fileSizeBytes = obj.getLong("fileSizeBytes"),
                        streamUrl = obj.optString("streamUrl", "")
                    )
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return list
    }

    fun saveDownloads(downloads: List<DownloadItem>) {
        try {
            val array = JSONArray()
            for (dl in downloads) {
                val obj = JSONObject().apply {
                    put("id", dl.id)
                    put("mediaId", dl.mediaId)
                    put("title", dl.title)
                    put("type", dl.type.name)
                    put("posterUrl", dl.posterUrl)
                    put("status", dl.status.name)
                    put("progress", dl.progress)
                    put("downloadedBytes", dl.downloadedBytes)
                    put("fileSizeBytes", dl.fileSizeBytes)
                    put("streamUrl", dl.streamUrl)
                }
                array.put(obj)
            }
            prefs.edit().putString("downloads_list", array.toString()).apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // --- Settings ---
    fun migrateStoredTmdbProxyUrl(): String {
        val rawStored = prefs.getString("tmdbProxyUrl", null)
        val defaultCanonical = com.example.BuildConfig.DEFAULT_TMDB_PROXY_URL.ifBlank {
            TmdbProxyClient.CANONICAL_BACKEND_BASE_URL
        }
        val normalized = TmdbProxyClient.normalizeOrFallbackToCanonical(rawStored, defaultCanonical)
        if (rawStored != normalized) {
            prefs.edit().putString("tmdbProxyUrl", normalized).apply()
        }
        return normalized
    }

    fun getUserSettings(): UserSettings {
        val orderName = prefs.getString("liveChannelOrder", LiveChannelOrder.SMART.name) ?: LiveChannelOrder.SMART.name
        val liveOrder = try {
            LiveChannelOrder.valueOf(orderName)
        } catch (e: Exception) {
            LiveChannelOrder.SMART
        }

        val interfaceStyle = try {
            InterfaceStyle.valueOf(
                prefs.getString("interfaceStyle", InterfaceStyle.CLASSIC_ORIGINAL.name)
                    ?: InterfaceStyle.CLASSIC_ORIGINAL.name
            )
        } catch (_: Exception) {
            InterfaceStyle.CLASSIC_ORIGINAL
        }

        val premiumTheme = try {
            KrasPremiumTheme.valueOf(
                prefs.getString("premiumTheme", KrasPremiumTheme.MIDNIGHT_BLACK.name)
                    ?: KrasPremiumTheme.MIDNIGHT_BLACK.name
            )
        } catch (_: Exception) {
            KrasPremiumTheme.MIDNIGHT_BLACK
        }

        val ambientIntensity = try {
            AmbientCinemaIntensity.valueOf(
                prefs.getString("ambientCinemaIntensity", AmbientCinemaIntensity.MEDIUM.name)
                    ?: AmbientCinemaIntensity.MEDIUM.name
            )
        } catch (_: Exception) {
            AmbientCinemaIntensity.MEDIUM
        }

        val startupAnimMode = try {
            StartupAnimationMode.valueOf(
                prefs.getString("startupAnimationMode", StartupAnimationMode.CINEMATIC_K_ZOOM_THROUGH.name)
                    ?: StartupAnimationMode.CINEMATIC_K_ZOOM_THROUGH.name
            )
        } catch (_: Exception) {
            StartupAnimationMode.CINEMATIC_K_ZOOM_THROUGH
        }

        val tmdbMetadataLang = try {
            TmdbMetadataLanguage.valueOf(
                prefs.getString("tmdbMetadataLanguage", TmdbMetadataLanguage.ARABIC.name)
                    ?: TmdbMetadataLanguage.ARABIC.name
            )
        } catch (_: Exception) {
            TmdbMetadataLanguage.ARABIC
        }

        val canonicalProxyUrl = migrateStoredTmdbProxyUrl()

        return UserSettings(
            accentColorIndex = prefs.getInt("accentColorIndex", 0),
            blurIntensity = prefs.getString("blurIntensity", "Medium") ?: "Medium",
            cardStyle = try {
                CardStyle.valueOf(prefs.getString("cardStyle", CardStyle.POSTER.name) ?: CardStyle.POSTER.name)
            } catch (_: Exception) {
                CardStyle.POSTER
            },
            defaultQuality = prefs.getString("defaultQuality", "Auto") ?: "Auto",
            bufferSize = prefs.getString("bufferSize", "Large") ?: "Large",
            defaultAspectRatio = try {
                AspectRatioMode.valueOf(prefs.getString("defaultAspectRatio", AspectRatioMode.FIT.name) ?: AspectRatioMode.FIT.name)
            } catch (_: Exception) {
                AspectRatioMode.FIT
            },
            language = prefs.getString("language", "Arabic") ?: "Arabic",
            parentalPin = prefs.getString("parentalPin", "") ?: "",
            parentalEnabled = prefs.getBoolean("parentalEnabled", false),
            playIntroSound = prefs.getBoolean("playIntroSound", true),
            silenceNotificationsWhileWatching = prefs.getBoolean("silenceNotificationsWhileWatching", false),
            liveChannelOrder = liveOrder,
            autoCheckUpdates = prefs.getBoolean("autoCheckUpdates", true),
            backgroundPlayback = prefs.getBoolean("backgroundPlayback", true),
            liveSwipeGesturesEnabled = prefs.getBoolean("liveSwipeGesturesEnabled", true),
            tmdbProxyUrl = canonicalProxyUrl,
            tmdbAutoEnrichEnabled = true,
            tmdbAutoSyncEnabled = prefs.getBoolean("tmdbAutoSyncEnabled", true),
            tmdbMetadataLanguage = tmdbMetadataLang,
            interfaceStyle = interfaceStyle,
            premiumTheme = premiumTheme,
            cinematicBackgroundsEnabled = prefs.getBoolean("cinematicBackgroundsEnabled", true),
            liquidGlassNavigationEnabled = prefs.getBoolean("liquidGlassNavigationEnabled", true),
            movieReelsEnabled = prefs.getBoolean("movieReelsEnabled", true),
            ambientCinemaModeEnabled = prefs.getBoolean("ambientCinemaModeEnabled", false),
            ambientCinemaIntensity = ambientIntensity,
            premiumAnimationsEnabled = prefs.getBoolean("premiumAnimationsEnabled", true),
            hapticFeedbackEnabled = prefs.getBoolean("hapticFeedbackEnabled", true),
            batterySavingMode = prefs.getBoolean("batterySavingMode", false),
            reelsAutoplayEnabled = prefs.getBoolean("reelsAutoplayEnabled", true),
            reelsWifiOnlyAutoplay = prefs.getBoolean("reelsWifiOnlyAutoplay", true),
            startupAnimationMode = startupAnimMode,
            usePremium3DLogo = prefs.getBoolean("usePremium3DLogo", true),
            playZoomThroughBassSound = prefs.getBoolean("playZoomThroughBassSound", false),
            smartAutoSyncEnabled = prefs.getBoolean("smartAutoSyncEnabled", true),
            syncWifiOnly = prefs.getBoolean("syncWifiOnly", false),
            batterySavingSyncMode = prefs.getBoolean("batterySavingSyncMode", false),
            syncIntervalMoviesHours = prefs.getInt("syncIntervalMoviesHours", 6).coerceIn(1, 168),
            syncIntervalSeriesHours = prefs.getInt("syncIntervalSeriesHours", 6).coerceIn(1, 168),
            syncIntervalLiveHours = prefs.getInt("syncIntervalLiveHours", 12).coerceIn(1, 168),
            syncIntervalCategoriesHours = prefs.getInt("syncIntervalCategoriesHours", 24).coerceIn(1, 168),
            syncIntervalEpgHours = prefs.getInt("syncIntervalEpgHours", 3).coerceIn(1, 48),
            syncIntervalTmdbHours = prefs.getInt("syncIntervalTmdbHours", 24).coerceIn(1, 168),
            syncIntervalAccountHours = prefs.getInt("syncIntervalAccountHours", 24).coerceIn(1, 168)
        )
    }

    fun saveUserSettings(settings: UserSettings) {
        val defaultCanonical = com.example.BuildConfig.DEFAULT_TMDB_PROXY_URL.ifBlank {
            TmdbProxyClient.CANONICAL_BACKEND_BASE_URL
        }
        val normalizedProxyUrl = TmdbProxyClient.normalizeOrFallbackToCanonical(settings.tmdbProxyUrl, defaultCanonical)
        prefs.edit().apply {
            putInt("accentColorIndex", settings.accentColorIndex)
            putString("blurIntensity", settings.blurIntensity)
            putString("cardStyle", settings.cardStyle.name)
            putString("defaultQuality", settings.defaultQuality)
            putString("bufferSize", settings.bufferSize)
            putString("defaultAspectRatio", settings.defaultAspectRatio.name)
            putString("language", settings.language)
            putString("parentalPin", settings.parentalPin)
            putBoolean("parentalEnabled", settings.parentalEnabled)
            putBoolean("playIntroSound", settings.playIntroSound)
            putBoolean("silenceNotificationsWhileWatching", settings.silenceNotificationsWhileWatching)
            putString("liveChannelOrder", settings.liveChannelOrder.name)
            putBoolean("autoCheckUpdates", settings.autoCheckUpdates)
            putBoolean("backgroundPlayback", settings.backgroundPlayback)
            putBoolean("liveSwipeGesturesEnabled", settings.liveSwipeGesturesEnabled)
            putString("tmdbProxyUrl", normalizedProxyUrl)
            putBoolean("tmdbAutoEnrichEnabled", true)
            putBoolean("tmdbAutoSyncEnabled", settings.tmdbAutoSyncEnabled)
            putString("tmdbMetadataLanguage", settings.tmdbMetadataLanguage.name)
            putString("interfaceStyle", settings.interfaceStyle.name)
            putString("premiumTheme", settings.premiumTheme.name)
            putBoolean("cinematicBackgroundsEnabled", settings.cinematicBackgroundsEnabled)
            putBoolean("liquidGlassNavigationEnabled", settings.liquidGlassNavigationEnabled)
            putBoolean("movieReelsEnabled", settings.movieReelsEnabled)
            putBoolean("ambientCinemaModeEnabled", settings.ambientCinemaModeEnabled)
            putString("ambientCinemaIntensity", settings.ambientCinemaIntensity.name)
            putBoolean("premiumAnimationsEnabled", settings.premiumAnimationsEnabled)
            putBoolean("hapticFeedbackEnabled", settings.hapticFeedbackEnabled)
            putBoolean("batterySavingMode", settings.batterySavingMode)
            putBoolean("reelsAutoplayEnabled", settings.reelsAutoplayEnabled)
            putBoolean("reelsWifiOnlyAutoplay", settings.reelsWifiOnlyAutoplay)
            putString("startupAnimationMode", settings.startupAnimationMode.name)
            putBoolean("usePremium3DLogo", settings.usePremium3DLogo)
            putBoolean("playZoomThroughBassSound", settings.playZoomThroughBassSound)
            putBoolean("smartAutoSyncEnabled", settings.smartAutoSyncEnabled)
            putBoolean("syncWifiOnly", settings.syncWifiOnly)
            putBoolean("batterySavingSyncMode", settings.batterySavingSyncMode)
            putInt("syncIntervalMoviesHours", settings.syncIntervalMoviesHours.coerceIn(1, 168))
            putInt("syncIntervalSeriesHours", settings.syncIntervalSeriesHours.coerceIn(1, 168))
            putInt("syncIntervalLiveHours", settings.syncIntervalLiveHours.coerceIn(1, 168))
            putInt("syncIntervalCategoriesHours", settings.syncIntervalCategoriesHours.coerceIn(1, 168))
            putInt("syncIntervalEpgHours", settings.syncIntervalEpgHours.coerceIn(1, 48))
            putInt("syncIntervalTmdbHours", settings.syncIntervalTmdbHours.coerceIn(1, 168))
            putInt("syncIntervalAccountHours", settings.syncIntervalAccountHours.coerceIn(1, 168))
        }.apply()
    }

    // --- Recently Watched & Last Watched Live TV Channels ---
    fun recordRecentLiveChannel(channel: MediaItem) {
        try {
            val current = getRecentLiveChannels().filter { it.id != channel.id }.toMutableList()
            current.add(0, channel)
            val trimmed = current.take(20)
            val array = JSONArray()
            for (ch in trimmed) {
                val obj = JSONObject().apply {
                    put("id", ch.id)
                    put("streamId", ch.streamId)
                    put("name", ch.name)
                    put("title", ch.title.ifBlank { ch.name })
                    put("streamIcon", ch.streamIcon)
                    put("backdrop", ch.backdrop)
                    put("categoryId", ch.categoryId)
                    put("categoryName", ch.categoryName)
                    put("quality", ch.quality)
                    put("resolution", ch.resolution)
                    put("plot", ch.plot)
                    put("streamUrl", ch.streamUrl)
                }
                array.put(obj)
            }
            prefs.edit()
                .putString("recent_live_channels", array.toString())
                .putString("last_watched_live_channel_id", channel.id)
                .apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun getRecentLiveChannels(): List<MediaItem> {
        val json = prefs.getString("recent_live_channels", null) ?: return emptyList()
        val list = mutableListOf<MediaItem>()
        try {
            val array = JSONArray(json)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val q = obj.optString("quality", "")
                val r = obj.optString("resolution", q)
                list.add(
                    MediaItem(
                        id = obj.getString("id"),
                        streamId = obj.optInt("streamId", 0),
                        name = obj.optString("name", "Channel"),
                        title = obj.optString("title", obj.optString("name", "Channel")),
                        type = MediaType.LIVE,
                        streamIcon = obj.optString("streamIcon", ""),
                        backdrop = obj.optString("backdrop", ""),
                        categoryId = obj.optString("categoryId", ""),
                        categoryName = obj.optString("categoryName", ""),
                        quality = q,
                        resolution = r,
                        plot = obj.optString("plot", ""),
                        streamUrl = obj.optString("streamUrl", "")
                    )
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return list
    }

    fun getLastWatchedLiveChannel(): MediaItem? {
        val recent = getRecentLiveChannels()
        val lastId = prefs.getString("last_watched_live_channel_id", null)
        return if (!lastId.isNullOrBlank()) {
            recent.find { it.id == lastId } ?: recent.firstOrNull()
        } else {
            recent.firstOrNull()
        }
    }

    fun getLastUpdateCheckMs(): Long {
        return prefs.getLong("last_update_check_ms", 0L)
    }

    fun saveLastUpdateCheckMs(timestampMs: Long) {
        prefs.edit().putLong("last_update_check_ms", timestampMs).apply()
    }

    fun getLastKnownVersionCode(): Int {
        return prefs.getInt("last_known_version_code", -1)
    }

    fun saveLastKnownVersionCode(versionCode: Int) {
        prefs.edit().putInt("last_known_version_code", versionCode).apply()
    }

    fun getSavedInterruptionFilter(): Int? {
        return if (prefs.contains("saved_dnd_filter")) prefs.getInt("saved_dnd_filter", -1) else null
    }

    fun saveInterruptionFilter(filter: Int?) {
        if (filter != null) {
            prefs.edit().putInt("saved_dnd_filter", filter).apply()
        } else {
            prefs.edit().remove("saved_dnd_filter").apply()
        }
    }

    // --- Room Database Batch Operations ---

    suspend fun insertMediaBatch(items: List<MediaItemEntity>) = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext
        val needsOrderComputation = items.size > 1 && items.all { it.serverOrder == 0 && it.groupOrder == 0 }
        val tracker = if (needsOrderComputation) ChannelNameNormalizer.ChannelGroupingTracker() else null

        val processed = items.map { item ->
            val canonicalQuality = MediaItemEntity.computeCanonicalQuality(
                name = item.name,
                categoryName = item.categoryName,
                explicitQuality = item.quality,
                explicitResolution = item.resolution
            )
            if (tracker != null) {
                val info = tracker.nextChannel(item.name)
                item.copy(
                    groupKey = info.groupKey,
                    seq = info.seq,
                    groupOrder = info.groupOrder,
                    serverOrder = info.serverOrder,
                    quality = canonicalQuality,
                    resolution = canonicalQuality
                )
            } else if (item.groupKey.isEmpty()) {
                val norm = ChannelNameNormalizer.normalize(item.name)
                item.copy(
                    groupKey = norm.groupKey,
                    seq = norm.seq,
                    quality = canonicalQuality,
                    resolution = canonicalQuality
                )
            } else if (item.quality != canonicalQuality || item.resolution != canonicalQuality) {
                item.copy(
                    quality = canonicalQuality,
                    resolution = canonicalQuality
                )
            } else {
                item
            }
        }
        mediaDao.insertAll(processed)
    }

    suspend fun updateMediaQuality(id: String, quality: String) = withContext(Dispatchers.IO) {
        if (id.isBlank() || quality.isBlank()) return@withContext
        try {
            mediaDao.updateMediaQuality(id, quality)
            val favs = getFavoritesRaw()
            if (favs.any { it.mediaId == id }) {
                val updatedFavs = favs.map { fav ->
                    if (fav.mediaId == id) fav.copy(quality = quality) else fav
                }
                saveFavoritesList(updatedFavs)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    suspend fun updateTmdbMetadata(item: MediaItem) = withContext(Dispatchers.IO) {
        if (item.id.isBlank()) return@withContext
        try {
            mediaDao.updateTmdbMetadata(
                id = item.id,
                posterUrl = item.streamIcon,
                backdropUrl = item.backdrop.takeIf {
                    com.example.data.api.TmdbMetadataMatcher.isValidBackdropUrl(it, item.streamIcon)
                }.orEmpty(),
                plot = item.plot,
                genre = item.genre,
                cast = item.cast,
                director = item.director,
                rating = item.rating,
                year = item.year,
                tmdbId = item.tmdbId
            )
            val favs = getFavoritesRaw()
            if (favs.any { it.mediaId == item.id }) {
                val updatedFavs = favs.map { fav ->
                    if (fav.mediaId == item.id) {
                        fav.copy(
                            posterUrl = item.streamIcon.ifBlank { fav.posterUrl },
                            rating = if (item.rating > 0.0) item.rating else fav.rating,
                            year = item.year.ifBlank { fav.year }
                        )
                    } else {
                        fav
                    }
                }
                saveFavoritesList(updatedFavs)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    suspend fun getItemById(id: String): MediaItem? = withContext(Dispatchers.IO) {
        if (id.isBlank()) return@withContext null
        try {
            mediaDao.getItemById(id)?.toMediaItem()
        } catch (e: Exception) {
            null
        }
    }

    suspend fun getUnenrichedMedia(
        accountId: String,
        type: String,
        limit: Int = 30
    ): List<MediaItem> = withContext(Dispatchers.IO) {
        try {
            mediaDao.getUnenrichedMedia(accountId, type, limit).map { it.toMediaItem() }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun clearOldRows(accountId: String, type: String) = withContext(Dispatchers.IO) {
        mediaDao.deleteByAccountAndType(accountId, type)
    }

    suspend fun clearAllMedia() = withContext(Dispatchers.IO) {
        mediaDao.clearAll()
    }

    suspend fun getTopRated(accountId: String, type: String, limit: Int = 20): List<MediaItem> = withContext(Dispatchers.IO) {
        if (type.equals("LIVE", ignoreCase = true)) {
            queryMediaPaged(accountId, "LIVE", "all", "", 0.0, "All", limit, 0)
        } else {
            mediaDao.getTopRated(accountId, type, limit).map { it.toMediaItem() }
        }
    }

    suspend fun getRecentlyAdded(accountId: String, limit: Int = 20): List<MediaItem> = withContext(Dispatchers.IO) {
        mediaDao.getRecentlyAdded(accountId, limit).map { it.toMediaItem() }
    }

    suspend fun getByCategory(accountId: String, type: String, categoryId: String, limit: Int = 15): List<MediaItem> = withContext(Dispatchers.IO) {
        if (type.equals("LIVE", ignoreCase = true)) {
            queryMediaPaged(accountId, "LIVE", categoryId, "", 0.0, "All", limit, 0)
        } else {
            mediaDao.getByCategory(accountId, type, categoryId, limit).map { it.toMediaItem() }
        }
    }

    suspend fun getLatestByCategory(
        accountId: String,
        type: String,
        categoryId: String,
        limit: Int = 20
    ): List<MediaItem> = withContext(Dispatchers.IO) {
        try {
            val rawEntities = mediaDao.getLatestByCategory(accountId, type, categoryId, limit * 2)
            val seenIds = HashSet<String>()
            val seenStreamIds = HashSet<Int>()
            val seenTitles = HashSet<String>()
            val deduplicated = ArrayList<MediaItem>(limit)
            for (entity in rawEntities) {
                val item = entity.toMediaItem()
                if (!seenIds.add(item.id)) continue
                if (item.streamId > 0 && !seenStreamIds.add(item.streamId)) continue
                val titleKey = "${item.categoryId}_${item.name.trim().lowercase()}"
                if (!seenTitles.add(titleKey)) continue
                deduplicated.add(item)
                if (deduplicated.size >= limit) break
            }
            deduplicated
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun getLatestForAllCategories(
        accountId: String,
        type: String,
        categories: List<Category>,
        limitPerCategory: Int = 20
    ): Map<String, List<MediaItem>> = withContext(Dispatchers.IO) {
        val result = LinkedHashMap<String, List<MediaItem>>()
        result["all"] = getLatestByCategory(accountId, type, "all", limitPerCategory)
        // Bound eager per-category fan-out on massive IPTV catalogs; selected category still queries on demand
        for (cat in categories.take(40)) {
            result[cat.categoryId] = getLatestByCategory(accountId, type, cat.categoryId, limitPerCategory)
        }
        result
    }

    suspend fun getAvailableYears(
        accountId: String,
        type: String,
        categoryId: String = "all"
    ): List<String> = withContext(Dispatchers.IO) {
        try {
            mediaDao.getAvailableYears(accountId, type, categoryId)
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun queryMediaPaged(
        accountId: String,
        type: String,
        categoryId: String,
        query: String,
        minRating: Double,
        year: String,
        limit: Int,
        offset: Int,
        liveChannelOrder: LiveChannelOrder = getUserSettings().liveChannelOrder,
        qualityFilter: String = "All",
        sortByQuality: Boolean = false,
        sortOrder: MediaSortOrder = MediaSortOrder.RECENTLY_ADDED
    ): List<MediaItem> = withContext(Dispatchers.IO) {
        if (type.equals("LIVE", ignoreCase = true)) {
            if (categoryId == "favorites") {
                val favIds = getFavoritesRaw(accountId).filter { it.type == MediaType.LIVE }.map { it.mediaId }
                if (favIds.isEmpty()) return@withContext emptyList()
                val favEntities = when (liveChannelOrder) {
                    LiveChannelOrder.SMART -> mediaDao.getFavoritesSmart(accountId, favIds, query, qualityFilter, sortByQuality)
                    LiveChannelOrder.SERVER -> mediaDao.getFavoritesServer(accountId, favIds, query, qualityFilter, sortByQuality)
                    LiveChannelOrder.A_TO_Z -> mediaDao.getFavoritesAZ(accountId, favIds, query, qualityFilter, sortByQuality)
                }
                return@withContext favEntities.drop(offset).take(limit).map { it.toMediaItem() }
            }
            if (categoryId == "recent") {
                val recentList = getRecentLiveChannels().filter { ch ->
                    (query.isBlank() || ch.name.contains(query, ignoreCase = true)) &&
                            QualityDetector.matchesQualityFilter(ch.quality.ifBlank { ch.resolution }, qualityFilter)
                }
                val sorted = if (sortByQuality) QualityDetector.sortMediaByQualityDescending(recentList) else recentList
                return@withContext sorted.drop(offset).take(limit)
            }

            val entities = when (liveChannelOrder) {
                LiveChannelOrder.SMART -> mediaDao.queryLiveSmartPaged(accountId, categoryId, query, limit, offset, qualityFilter, sortByQuality)
                LiveChannelOrder.SERVER -> mediaDao.queryLiveServerPaged(accountId, categoryId, query, limit, offset, qualityFilter, sortByQuality)
                LiveChannelOrder.A_TO_Z -> mediaDao.queryLiveAZPaged(accountId, categoryId, query, limit, offset, qualityFilter, sortByQuality)
            }
            entities.map { it.toMediaItem() }
        } else {
            mediaDao.queryMediaPaged(
                accountId = accountId,
                type = type,
                categoryId = categoryId,
                query = query,
                minRating = minRating,
                year = year,
                limit = limit,
                offset = offset,
                qualityFilter = qualityFilter,
                sortByQuality = sortByQuality,
                sortOrder = sortOrder.name
            ).map { it.toMediaItem() }
        }
    }


    suspend fun countMedia(
        accountId: String,
        type: String,
        categoryId: String,
        query: String,
        minRating: Double,
        year: String,
        qualityFilter: String = "All"
    ): Int = withContext(Dispatchers.IO) {
        if (type.equals("LIVE", ignoreCase = true) && categoryId == "favorites") {
            val favIds = getFavoritesRaw(accountId).filter { it.type == MediaType.LIVE }.map { it.mediaId }
            if (favIds.isEmpty()) return@withContext 0
            return@withContext mediaDao.getFavoritesSmart(accountId, favIds, query, qualityFilter, false).size
        }
        if (type.equals("LIVE", ignoreCase = true) && categoryId == "recent") {
            return@withContext getRecentLiveChannels().count { ch ->
                (query.isBlank() || ch.name.contains(query, ignoreCase = true)) &&
                        QualityDetector.matchesQualityFilter(ch.quality.ifBlank { ch.resolution }, qualityFilter)
            }
        }
        mediaDao.countMedia(accountId, type, categoryId, query, minRating, year, qualityFilter)
    }

    suspend fun getItemsByIds(ids: List<String>): List<MediaItem> = withContext(Dispatchers.IO) {
        mediaDao.getItemsByIds(ids).map { it.toMediaItem() }
    }

    suspend fun searchAll(
        accountId: String,
        query: String,
        liveChannelOrder: LiveChannelOrder = getUserSettings().liveChannelOrder
    ): List<MediaItem> = withContext(Dispatchers.IO) {
        val entities = when (liveChannelOrder) {
            LiveChannelOrder.SMART -> mediaDao.searchAll(accountId, query)
            LiveChannelOrder.SERVER -> mediaDao.searchAllServer(accountId, query)
            LiveChannelOrder.A_TO_Z -> mediaDao.searchAllAZ(accountId, query)
        }
        entities.map { it.toMediaItem() }
    }

    suspend fun saveCategories(accountId: String, type: MediaType, categories: List<CategoryEntity>) = withContext(Dispatchers.IO) {
        mediaDao.deleteCategoriesByAccountAndType(accountId, type.name)
        mediaDao.insertCategories(categories)
    }

    /**
     * Incremental category update: avoids rewriting SQLite rows when categories are unchanged.
     * Never deletes existing categories if incoming list is empty.
     */
    suspend fun saveCategoriesIfChanged(
        accountId: String,
        type: MediaType,
        incoming: List<CategoryEntity>
    ): Boolean = withContext(Dispatchers.IO) {
        if (incoming.isEmpty()) return@withContext false
        val existing = mediaDao.getCategories(accountId, type.name)
        val existingSig = existing.map { Triple(it.categoryId, it.categoryName, it.parentId) }.sortedBy { it.first }
        val incomingSig = incoming.map { Triple(it.categoryId, it.categoryName, it.parentId) }.sortedBy { it.first }
        if (existingSig == incomingSig) {
            return@withContext false
        }
        mediaDao.deleteCategoriesByAccountAndType(accountId, type.name)
        mediaDao.insertCategories(incoming)
        true
    }

    suspend fun getCategories(accountId: String, type: MediaType): List<Category> = withContext(Dispatchers.IO) {
        mediaDao.getCategories(accountId, type.name).map { it.toCategory() }
    }

    suspend fun countLocalMedia(accountId: String, type: String): Int = withContext(Dispatchers.IO) {
        try {
            mediaDao.countByAccountAndType(accountId, type)
        } catch (_: Exception) {
            0
        }
    }

    suspend fun countLocalCategories(accountId: String, type: MediaType): Int = withContext(Dispatchers.IO) {
        try {
            mediaDao.countCategoriesByAccountAndType(accountId, type.name)
        } catch (_: Exception) {
            0
        }
    }

    /**
     * Performs a safe, incremental diff-based synchronization into Room:
     * - Never wipes existing cached data before fetching succeeds.
     * - Preserves previously enriched TMDb metadata (`plot`, `backdropUrl`, `posterUrl`, `genre`,
     *   `cast`, `director`, `tmdbId`, `rating`, `year`) and richer detected real stream `quality`
     *   whenever the provider payload lacks those details.
     * - Writes ONLY new or modified rows to SQLite to minimize disk I/O and prevent UI flicker.
     * - Prunes removed rows ONLY after a complete non-empty fetch succeeds when [pruneRemoved] is true.
     */
    suspend fun syncMediaIncremental(
        accountId: String,
        type: String,
        incoming: List<MediaItemEntity>,
        pruneRemoved: Boolean = true
    ): IncrementalMediaSyncResult = withContext(Dispatchers.IO) {
        if (incoming.isEmpty()) {
            return@withContext IncrementalMediaSyncResult(
                totalIncoming = 0,
                upsertedCount = 0,
                deletedCount = 0,
                unchangedCount = 0
            )
        }

        val existingList = mediaDao.getEntitiesByAccountAndType(accountId, type)
        val existingById = existingList.associateBy { it.id }

        val needsOrderComputation = incoming.size > 1 && incoming.all { it.serverOrder == 0 && it.groupOrder == 0 }
        val tracker = if (needsOrderComputation) ChannelNameNormalizer.ChannelGroupingTracker() else null

        val toUpsert = ArrayList<MediaItemEntity>()
        val incomingIds = HashSet<String>(incoming.size)
        var unchangedCount = 0

        for (rawItem in incoming) {
            val item = if (rawItem.accountId == accountId) rawItem else rawItem.copy(accountId = accountId)
            if (!incomingIds.add(item.id)) continue

            val canonicalQuality = MediaItemEntity.computeCanonicalQuality(
                name = item.name,
                categoryName = item.categoryName,
                explicitQuality = item.quality,
                explicitResolution = item.resolution
            )

            val existing = existingById[item.id]
            val mergedQuality = if (existing != null) {
                val existingParsed = QualityDetector.parseStoredQuality(existing.quality)
                val incomingParsed = QualityDetector.parseStoredQuality(canonicalQuality)
                // Preserve richer playback-verified quality specs (e.g. HEVC / 60FPS / 5.1)
                if (existingParsed.extraTags.size > incomingParsed.extraTags.size ||
                    (existing.quality.isNotBlank() && canonicalQuality.isBlank())
                ) {
                    existing.quality
                } else {
                    canonicalQuality
                }
            } else {
                canonicalQuality
            }

            val ordered = when {
                tracker != null -> {
                    val info = tracker.nextChannel(item.name)
                    item.copy(
                        groupKey = info.groupKey,
                        seq = info.seq,
                        groupOrder = info.groupOrder,
                        serverOrder = info.serverOrder
                    )
                }
                item.groupKey.isEmpty() -> {
                    val norm = ChannelNameNormalizer.normalize(item.name)
                    item.copy(groupKey = norm.groupKey, seq = norm.seq)
                }
                else -> item
            }

            val merged = if (existing != null) {
                ordered.copy(
                    posterUrl = ordered.posterUrl.ifBlank { existing.posterUrl },
                    backdropUrl = if (ordered.backdropUrl.isNotBlank() && ordered.backdropUrl != ordered.posterUrl) {
                        ordered.backdropUrl
                    } else {
                        existing.backdropUrl.ifBlank { ordered.backdropUrl }
                    },
                    plot = ordered.plot.ifBlank { existing.plot },
                    genre = ordered.genre.ifBlank { existing.genre },
                    cast = ordered.cast.ifBlank { existing.cast },
                    director = ordered.director.ifBlank { existing.director },
                    tmdbId = if (ordered.tmdbId > 0) ordered.tmdbId else existing.tmdbId,
                    year = ordered.year.ifBlank { existing.year },
                    rating = if (existing.tmdbId > 0 && existing.rating > 0.0) existing.rating else ordered.rating,
                    quality = mergedQuality,
                    resolution = mergedQuality,
                    addedTimestamp = when {
                        ordered.addedTimestamp > 0L -> ordered.addedTimestamp
                        existing.addedTimestamp > 0L -> existing.addedTimestamp
                        else -> System.currentTimeMillis()
                    }
                )
            } else {
                ordered.copy(
                    quality = mergedQuality,
                    resolution = mergedQuality,
                    addedTimestamp = if (ordered.addedTimestamp > 0L) ordered.addedTimestamp else System.currentTimeMillis()
                )
            }

            if (existing == null || !isEquivalentForIncrementalSync(existing, merged)) {
                toUpsert.add(merged)
            } else {
                unchangedCount++
            }
        }

        toUpsert.chunked(500).forEach { chunk ->
            mediaDao.insertAll(chunk)
        }

        var deletedCount = 0
        if (pruneRemoved && existingById.isNotEmpty()) {
            val removedIds = existingById.keys.filterNot { it in incomingIds }
            if (removedIds.isNotEmpty()) {
                removedIds.chunked(500).forEach { chunk ->
                    mediaDao.deleteByIds(accountId, type, chunk)
                }
                deletedCount = removedIds.size
            }
        }

        IncrementalMediaSyncResult(
            totalIncoming = incomingIds.size,
            upsertedCount = toUpsert.size,
            deletedCount = deletedCount,
            unchangedCount = unchangedCount
        )
    }

    private fun isEquivalentForIncrementalSync(a: MediaItemEntity, b: MediaItemEntity): Boolean {
        return a.name == b.name &&
            a.title == b.title &&
            a.posterUrl == b.posterUrl &&
            a.backdropUrl == b.backdropUrl &&
            a.categoryId == b.categoryId &&
            a.categoryName == b.categoryName &&
            a.rating == b.rating &&
            a.year == b.year &&
            a.quality == b.quality &&
            a.streamUrl == b.streamUrl &&
            a.containerExtension == b.containerExtension &&
            a.groupKey == b.groupKey &&
            a.seq == b.seq &&
            a.groupOrder == b.groupOrder &&
            a.serverOrder == b.serverOrder &&
            a.plot == b.plot &&
            a.genre == b.genre &&
            a.cast == b.cast &&
            a.director == b.director &&
            a.tmdbId == b.tmdbId
    }

    suspend fun getLiveChannelsForEpg(accountId: String, limit: Int = 35): List<MediaItem> = withContext(Dispatchers.IO) {
        try {
            val recent = getRecentLiveChannels()
            val favIds = getFavoritesRaw(accountId).filter { it.type == MediaType.LIVE }.map { it.mediaId }
            val favItems = if (favIds.isNotEmpty()) {
                mediaDao.getItemsByIds(favIds).filter { it.accountId == accountId }.map { it.toMediaItem() }
            } else emptyList()
            val topLive = mediaDao.queryLiveSmartPaged(accountId, "all", "", limit, 0).map { it.toMediaItem() }
            (recent + favItems + topLive)
                .filter { it.streamId > 0 }
                .distinctBy { it.id }
                .take(limit)
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun updateLiveChannelEpgPlots(
        accountId: String,
        epgByMediaId: Map<String, String>
    ): Int = withContext(Dispatchers.IO) {
        if (epgByMediaId.isEmpty()) return@withContext 0
        var updated = 0
        for ((mediaId, epgSummary) in epgByMediaId) {
            if (epgSummary.isBlank()) continue
            val existing = mediaDao.getItemById(mediaId)
            if (existing != null && existing.accountId == accountId && existing.plot != epgSummary) {
                mediaDao.updatePlotForAccountItem(accountId, mediaId, epgSummary)
                updated++
            }
        }
        updated
    }

    data class IncrementalMediaSyncResult(
        val totalIncoming: Int,
        val upsertedCount: Int,
        val deletedCount: Int,
        val unchangedCount: Int
    )

    fun clearCache() {
        prefs.edit().remove("watch_history")
            .remove("cached_movies")
            .remove("cached_series")
            .remove("cached_live")
            .remove("cached_movie_cats")
            .remove("cached_series_cats")
            .remove("cached_live_cats")
            .apply()
        runBlocking(Dispatchers.IO) {
            try {
                mediaDao.clearAll()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    // --- Compatibility Methods (Backed by Room without giant JSON strings) ---

    fun cacheMediaList(key: String, items: List<MediaItem>) {
        val account = getActiveAccount()
        val type = when {
            key.contains("movie", ignoreCase = true) -> MediaType.MOVIE
            key.contains("series", ignoreCase = true) -> MediaType.SERIES
            else -> MediaType.LIVE
        }
        val normalizedItems = items.map { it.copy(type = type) }
        val entities = MediaItemEntity.fromMediaItemList(normalizedItems, account.id)
        runBlocking(Dispatchers.IO) {
            try {
                mediaDao.deleteByAccountAndType(account.id, type.name)
                mediaDao.insertAll(entities)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun getCachedMediaList(key: String): List<MediaItem> {
        val account = getActiveAccount()
        val type = when {
            key.contains("movie", ignoreCase = true) -> "MOVIE"
            key.contains("series", ignoreCase = true) -> "SERIES"
            else -> "LIVE"
        }
        return runBlocking(Dispatchers.IO) {
            try {
                if (type == "LIVE") {
                    queryMediaPaged(account.id, "LIVE", "all", "", 0.0, "All", 200, 0)
                } else {
                    mediaDao.getTopRated(account.id, type, 50).map { it.toMediaItem() }
                }
            } catch (e: Exception) {
                emptyList()
            }
        }
    }

    fun cacheCategories(key: String, categories: List<Category>) {
        val account = getActiveAccount()
        val type = when {
            key.contains("movie", ignoreCase = true) -> MediaType.MOVIE
            key.contains("series", ignoreCase = true) -> MediaType.SERIES
            else -> MediaType.LIVE
        }
        val entities = categories.map { CategoryEntity.fromCategory(it, account.id) }
        runBlocking(Dispatchers.IO) {
            try {
                mediaDao.deleteCategoriesByAccountAndType(account.id, type.name)
                mediaDao.insertCategories(entities)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun getCachedCategories(key: String): List<Category> {
        val account = getActiveAccount()
        val type = when {
            key.contains("movie", ignoreCase = true) -> "MOVIE"
            key.contains("series", ignoreCase = true) -> "SERIES"
            else -> "LIVE"
        }
        return runBlocking(Dispatchers.IO) {
            try {
                mediaDao.getCategories(account.id, type).map { it.toCategory() }
            } catch (e: Exception) {
                emptyList()
            }
        }
    }
}
