package com.example.data.extractor

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URLEncoder

data class SponsorSegment(
    val uuid: String,
    val startSeconds: Double,
    val endSeconds: Double,
    val category: String
) {
    val label: String
        get() = when (category.lowercase()) {
            "sponsor" -> "Sponsor"
            "intro" -> "Intro"
            "outro" -> "Outro"
            "selfpromo" -> "Self-Promo"
            "interaction" -> "Reminder"
            else -> "Segment"
        }
}

class SponsorBlockService {

    suspend fun fetchSkipSegments(videoId: String): List<SponsorSegment> = withContext(Dispatchers.IO) {
        if (videoId.isBlank()) return@withContext emptyList()
        runCatching {
            val categories = URLEncoder.encode(
                """["sponsor","intro","outro","selfpromo","interaction"]""",
                "UTF-8"
            )
            val url = "https://sponsor.ajay.app/api/skipSegments?videoID=$videoId&categories=$categories"
            val request = okhttp3.Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("User-Agent", DownloaderImpl.USER_AGENT)
                .build()

            DownloaderImpl.getFallbackHttpClient().newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use emptyList()
                val body = response.body?.string().orEmpty()
                if (body.isBlank() || !body.trimStart().startsWith("[")) return@use emptyList()
                parseSegmentsJson(body)
            }
        }.getOrDefault(emptyList())
    }

    companion object {
        private val jsonParser = Json { ignoreUnknownKeys = true }

        fun parseSegmentsJson(jsonBody: String): List<SponsorSegment> {
            val array = runCatching { jsonParser.parseToJsonElement(jsonBody).jsonArray }
                .getOrNull() ?: return emptyList()
            val result = mutableListOf<SponsorSegment>()
            array.forEachIndexed { index, element ->
                val obj = runCatching { element.jsonObject }.getOrNull() ?: return@forEachIndexed
                val segmentArr = runCatching { obj["segment"]?.jsonArray }.getOrNull() ?: return@forEachIndexed
                if (segmentArr.size < 2) return@forEachIndexed
                val start = segmentArr[0].jsonPrimitive.doubleOrNull ?: -1.0
                val end = segmentArr[1].jsonPrimitive.doubleOrNull ?: -1.0
                if (start >= 0.0 && end > start + 1.0) {
                    result += SponsorSegment(
                        uuid = obj["UUID"]?.jsonPrimitive?.content ?: "sb_$index",
                        startSeconds = start,
                        endSeconds = end,
                        category = obj["category"]?.jsonPrimitive?.content ?: "sponsor"
                    )
                }
            }
            return result.sortedBy { it.startSeconds }
        }
    }
}
