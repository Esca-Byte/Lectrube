package com.example

import com.example.data.extractor.DownloaderImpl
import com.example.data.extractor.SponsorBlockService
import com.example.data.extractor.YouTubeDeepLinkTarget
import com.example.data.extractor.YouTubeExtractorService
import com.example.domain.StudyTracksCatalog
import com.example.ui.components.formatDurationSeconds
import com.example.ui.components.formatMinuteOfDay
import com.example.ui.components.formatTimestampSeconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun extractVideoId_parsesWatchAndShortUrls() {
        assertEquals(
            "dQw4w9WgXcQ",
            YouTubeExtractorService.extractVideoId("https://www.youtube.com/watch?v=dQw4w9WgXcQ")
        )
        assertEquals(
            "abcDEF12345",
            YouTubeExtractorService.extractVideoId("https://youtu.be/abcDEF12345")
        )
    }

    @Test
    fun starterChannels_coversTracksCategoriesAndLanguageFiltering() {
        assertEquals(17, StudyTracksCatalog.allTracks.size)
        assertEquals(3, StudyTracksCatalog.trackCategories.size)
        assertTrue(StudyTracksCatalog.languageOptions.size >= 10)

        val dsaHindi = StudyTracksCatalog.curatedChannelsFor(
            selectedTracks = setOf("DSA & C/C++"),
            preferredLanguage = "Hindi-English"
        )
        assertTrue(dsaHindi.isNotEmpty())
        assertTrue(dsaHindi.all { it.language == "Hindi-English" })

        val allFieldChannels = StudyTracksCatalog.curatedChannelsFor(
            selectedTracks = setOf("DSA & C/C++"),
            preferredLanguage = "All Languages",
            includeAllFields = true
        )
        assertTrue(allFieldChannels.any { it.topicTag == "System Design" })
        assertTrue(allFieldChannels.any { it.topicTag == "DevOps" })
        assertTrue(allFieldChannels.any { it.topicTag == "Security" })
        assertTrue(allFieldChannels.any { it.topicTag == "UI/UX" })
        assertTrue(allFieldChannels.any { it.topicTag == "Math" })
        assertTrue(allFieldChannels.any { it.topicTag == "Science" })
    }

    @Test
    fun inferTopicTag_infersMatchingFieldOrGeneralFallback() {
        assertEquals("System Design", StudyTracksCatalog.inferTopicTag("ByteByteGo Distributed Systems"))
        assertEquals("DevOps", StudyTracksCatalog.inferTopicTag("Kubernetes and Docker tutorial"))
        assertEquals("General", StudyTracksCatalog.inferTopicTag("Random Creator Name"))
    }

    @Test
    fun timeFormatters_formatDurationAndMinutesCorrectly() {
        assertEquals("05:09", formatDurationSeconds(309))
        assertEquals("1:02:03", formatDurationSeconds(3723))
        assertEquals("--:--", formatDurationSeconds(0))
        assertEquals("LIVE", formatDurationSeconds(0, isLive = true))
        assertEquals("00:00", formatTimestampSeconds(0))
        assertEquals("00:00", formatTimestampSeconds(-12))
        assertEquals("05:09", formatTimestampSeconds(309))
        assertEquals("1:02:03", formatTimestampSeconds(3723))
        assertEquals("8:30 AM", formatMinuteOfDay(8 * 60 + 30))
        assertEquals("5:45 PM", formatMinuteOfDay(17 * 60 + 45))
    }

    @Test
    fun sponsorBlockParser_parsesAndSortsValidSegments() {
        val json = """
            [
              {"UUID":"u2","category":"sponsor","segment":[120.5, 165.0]},
              {"UUID":"u1","category":"intro","segment":[0.0, 12.25]},
              {"UUID":"bad","category":"sponsor","segment":[50.0, 40.0]}
            ]
        """.trimIndent()
        val segments = SponsorBlockService.parseSegmentsJson(json)
        assertEquals(2, segments.size)
        assertEquals("intro", segments[0].category)
        assertEquals(0.0, segments[0].startSeconds, 0.001)
        assertEquals(12.25, segments[0].endSeconds, 0.001)
        assertEquals("sponsor", segments[1].category)
        assertEquals(120.5, segments[1].startSeconds, 0.001)
        assertEquals(165.0, segments[1].endSeconds, 0.001)
    }

    @Test
    fun descriptionChapterParser_extractsTimestamps() {
        val description = """
            Full Python Course
            00:00 Introduction & Setup
            04:15 - Variables and Data Types
            1:02:30 Object Oriented Programming
        """.trimIndent()
        val chapters = YouTubeExtractorService.parseDescriptionChapters(description)
        assertEquals(3, chapters.size)
        assertEquals("Introduction & Setup", chapters[0].title)
        assertEquals(0L, chapters[0].startSeconds)
        assertEquals("Variables and Data Types", chapters[1].title)
        assertEquals(255L, chapters[1].startSeconds)
        assertEquals("Object Oriented Programming", chapters[2].title)
        assertEquals(3750L, chapters[2].startSeconds)
    }

    @Test
    fun parseYouTubeDeepLink_handlesShareTextTimestampsChannelsAndPlaylists() {
        val sharedWatch = YouTubeExtractorService.parseYouTubeDeepLink(
            "Check out this lecture: https://youtu.be/dQw4w9WgXcQ?t=2m15s"
        )
        assertTrue(sharedWatch is YouTubeDeepLinkTarget.Video)
        val watch = sharedWatch as YouTubeDeepLinkTarget.Video
        assertEquals("dQw4w9WgXcQ", watch.videoId)
        assertEquals(135L, watch.seekSeconds)

        val liveLink = YouTubeExtractorService.parseYouTubeDeepLink(
            "https://www.youtube.com/live/abcDEF12345"
        ) as YouTubeDeepLinkTarget.Video
        assertEquals("abcDEF12345", liveLink.videoId)

        val channelLink = YouTubeExtractorService.parseYouTubeDeepLink(
            "https://www.youtube.com/@NeetCode"
        ) as YouTubeDeepLinkTarget.Channel
        assertEquals("https://www.youtube.com/@NeetCode", channelLink.channelUrl)
        assertEquals("NeetCode", channelLink.nameHint)

        val playlistLink = YouTubeExtractorService.parseYouTubeDeepLink(
            "https://www.youtube.com/playlist?list=PLgUwDviBIf0oF6QL8m22w1hIDC1vJ_BHz"
        ) as YouTubeDeepLinkTarget.Playlist
        assertTrue(playlistLink.playlistUrl.contains("PLgUwDviBIf0oF6QL8m22w1hIDC1vJ_BHz"))

        assertNull(YouTubeExtractorService.parseYouTubeDeepLink("https://example.com/not-youtube"))
    }

    @Test
    fun enhanceStreamUrl_appendsRatebypassAndCpnOnlyForGoogleVideo() {
        val raw = "https://rr3---sn-abc.googlevideo.com/videoplayback?expire=12345&itag=140"
        val enhanced = DownloaderImpl.enhanceStreamUrl(raw)
        assertTrue(enhanced.contains("ratebypass=yes"))
        assertTrue(enhanced.contains("cpn="))

        // Calling again should not duplicate ratebypass or cpn
        val twice = DownloaderImpl.enhanceStreamUrl(enhanced)
        assertEquals(enhanced, twice)

        // Non-googlevideo URL remains untouched
        val external = "https://invidious.f5.si/latest_version?id=123"
        assertEquals(external, DownloaderImpl.enhanceStreamUrl(external))
        assertFalse(external.contains("cpn="))
    }

    @Test
    fun formatCompactCount_formatsMetricSuffixes() {
        assertEquals("1.5K views", YouTubeExtractorService.formatCompactCount(1500L, "views"))
        assertEquals("2.4M", YouTubeExtractorService.formatCompactCount(2_400_000L))
        assertEquals("", YouTubeExtractorService.formatCompactCount(-1L))
    }
}
