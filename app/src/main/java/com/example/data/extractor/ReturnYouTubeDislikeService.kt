package com.example.data.extractor

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class ReturnYouTubeDislikeVotes(
    val videoId: String,
    val likes: Long,
    val dislikes: Long,
    val viewCount: Long,
    val rating: Double
)

/**
 * FluxTube-inspired ReturnYouTubeDislike client with bounded LRU memoization.
 * Failed lookups are not cached so subsequent opens automatically retry.
 */
class ReturnYouTubeDislikeService {

    private val cache = object : LinkedHashMap<String, ReturnYouTubeDislikeVotes>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ReturnYouTubeDislikeVotes>?): Boolean {
            return size > 100
        }
    }

    suspend fun fetchVotes(videoId: String): ReturnYouTubeDislikeVotes? = withContext(Dispatchers.IO) {
        if (videoId.isBlank()) return@withContext null
        synchronized(cache) {
            cache[videoId]?.let { return@withContext it }
        }

        runCatching {
            val request = okhttp3.Request.Builder()
                .url("https://returnyoutubedislikeapi.com/votes?videoId=$videoId")
                .header("Accept", "application/json")
                .header("User-Agent", DownloaderImpl.USER_AGENT)
                .build()

            DownloaderImpl.getFallbackHttpClient().newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                if (body.isBlank() || !body.trimStart().startsWith("{")) return@use null
                val json = JSONObject(body)
                val votes = ReturnYouTubeDislikeVotes(
                    videoId = videoId,
                    likes = json.optLong("likes", -1L),
                    dislikes = json.optLong("dislikes", -1L),
                    viewCount = json.optLong("viewCount", -1L),
                    rating = json.optDouble("rating", 0.0)
                )
                synchronized(cache) {
                    cache[videoId] = votes
                }
                votes
            }
        }.getOrNull()
    }
}
