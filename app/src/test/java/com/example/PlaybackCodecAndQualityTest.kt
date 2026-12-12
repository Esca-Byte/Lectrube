package com.example

import com.example.data.extractor.StreamSourceType
import com.example.data.extractor.VideoQualityOption
import com.example.data.extractor.YouTubeExtractorService
import com.example.data.local.VideoQualityPref
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackCodecAndQualityTest {

    private val extractor = YouTubeExtractorService()

    @Test
    fun `auto quality prefers hardware-safe 720p H264 over 1080p VP9 or AV1`() {
        val hls = VideoQualityOption(
            label = "Adaptive (HLS)",
            height = 1081,
            videoUrl = "https://manifest.googlevideo.com/index.m3u8",
            audioUrl = null,
            isMuxed = true,
            sourceType = StreamSourceType.HLS,
            mimeType = "application/x-mpegURL",
            codec = "hls",
            isHardwareSafe = true
        )
        val vp91080 = VideoQualityOption(
            label = "1080p (VP9)",
            height = 1080,
            videoUrl = "https://example.com/1080_vp9.webm",
            audioUrl = "https://example.com/audio.m4a",
            isMuxed = false,
            sourceType = StreamSourceType.MERGING,
            mimeType = "video/webm",
            codec = "vp9",
            isHardwareSafe = extractor.isHardwareSafeVideoCodec("vp9", "video/webm")
        )
        val avc720 = VideoQualityOption(
            label = "720p",
            height = 720,
            videoUrl = "https://example.com/720_avc1.mp4",
            audioUrl = "https://example.com/audio.m4a",
            isMuxed = false,
            sourceType = StreamSourceType.MERGING,
            mimeType = "video/mp4",
            codec = "avc1.4D401F",
            isHardwareSafe = extractor.isHardwareSafeVideoCodec("avc1.4D401F", "video/mp4")
        )

        val chosenAuto = extractor.pickQualityOption(
            options = listOf(hls, vp91080, avc720),
            preferredQuality = VideoQualityPref.AUTO,
            isLive = false
        )
        assertEquals("720p", chosenAuto?.label)
        assertFalse(vp91080.isHardwareSafe)
        assertTrue(avc720.isHardwareSafe)
    }

    @Test
    fun `auto quality falls back to HLS when only non-H264 direct streams exist`() {
        val hls = VideoQualityOption(
            label = "Adaptive (HLS)",
            height = 1081,
            videoUrl = "https://manifest.googlevideo.com/index.m3u8",
            audioUrl = null,
            isMuxed = true,
            sourceType = StreamSourceType.HLS,
            mimeType = "application/x-mpegURL",
            codec = "hls",
            isHardwareSafe = true
        )
        val av1_1080 = VideoQualityOption(
            label = "1080p (AV1)",
            height = 1080,
            videoUrl = "https://example.com/1080_av01.mp4",
            audioUrl = "https://example.com/audio.m4a",
            isMuxed = false,
            sourceType = StreamSourceType.MERGING,
            mimeType = "video/mp4",
            codec = "av01.0.08M.08",
            isHardwareSafe = extractor.isHardwareSafeVideoCodec("av01.0.08M.08", "video/mp4")
        )

        val chosenAuto = extractor.pickQualityOption(
            options = listOf(hls, av1_1080),
            preferredQuality = VideoQualityPref.AUTO,
            isLive = false
        )
        assertEquals(StreamSourceType.HLS, chosenAuto?.sourceType)
        assertFalse(av1_1080.isHardwareSafe)
    }

    @Test
    fun `codecRank strictly prioritizes avc1 above vp9 above av01`() {
        val avcRank = extractor.codecRank("avc1.4D401F", "video/mp4")
        val vp9Rank = extractor.codecRank("vp9", "video/webm")
        val av1Rank = extractor.codecRank("av01.0.08M.08", "video/mp4")
        assertTrue(avcRank > vp9Rank)
        assertTrue(vp9Rank > av1Rank)
    }
}
