package com.example.data.download

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.data.extractor.DownloaderImpl
import com.example.data.extractor.ExtractedPlaybackStreams
import com.example.data.extractor.StreamSourceType
import com.example.data.extractor.VideoQualityOption
import com.example.data.local.dao.DownloadedLectureDao
import com.example.data.local.entity.DownloadStatus
import com.example.data.local.entity.DownloadedLectureEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * FluxTube-inspired offline lecture downloader:
 * - Zero storage permissions required (uses app-private storage + optional MediaStore "Save to Device").
 * - Parallel 512 KB HTTP Range chunk downloading + `ratebypass=yes` & `cpn` anti-throttle headers.
 * - Merges adaptive HD MP4 video + M4A audio natively via [NativeMediaMuxer] with zero FFmpeg bloat.
 */
class LectureDownloadManager(
    private val appContext: Context,
    private val downloadDao: DownloadedLectureDao
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()

    val allDownloads: Flow<List<DownloadedLectureEntity>> = downloadDao.observeAllDownloads()

    fun observeDownload(videoId: String): Flow<DownloadedLectureEntity?> =
        downloadDao.observeDownloadById(videoId)

    suspend fun getCompletedLocalFile(videoId: String): DownloadedLectureEntity? {
        val entity = downloadDao.getDownloadByIdSync(videoId) ?: return null
        if (entity.status != DownloadStatus.COMPLETED.name) return null
        val file = File(entity.filePath)
        return if (file.exists() && file.length() > 1024L) entity else null
    }

    private fun downloadsDir(): File {
        return File(appContext.filesDir, "offline_lectures").apply { mkdirs() }
    }

    fun startLectureDownload(
        streams: ExtractedPlaybackStreams,
        chosenQuality: VideoQualityOption?,
        audioOnly: Boolean
    ) {
        val videoId = streams.videoId
        if (videoId.isBlank()) return
        if (activeJobs[videoId]?.isActive == true) return

        val extension = if (audioOnly) "m4a" else "mp4"
        val outFile = File(downloadsDir(), "lecture_${videoId}.$extension")
        val qualityLabel = if (audioOnly) {
            "Audio (M4A)"
        } else {
            chosenQuality?.label ?: streams.selectedQualityLabel
        }

        val job = scope.launch {
            val initial = DownloadedLectureEntity(
                videoId = videoId,
                title = streams.title,
                channelName = streams.channelName,
                thumbnailUrl = streams.thumbnailUrl,
                durationSeconds = streams.durationSeconds,
                qualityLabel = qualityLabel,
                isAudioOnly = audioOnly,
                filePath = outFile.absolutePath,
                status = DownloadStatus.DOWNLOADING.name,
                progressPercent = 1
            )
            downloadDao.upsertDownload(initial)

            val tempVideo = File(downloadsDir(), "tmp_v_$videoId.mp4")
            val tempAudio = File(downloadsDir(), "tmp_a_$videoId.m4a")

            try {
                val cpn = DownloaderImpl.generateContentPlaybackNonce()
                if (audioOnly) {
                    val mp4AudioTrack = streams.audioTrackOptions.firstOrNull {
                        it.mimeType.contains("mp4", true) || it.mimeType.contains("m4a", true)
                    } ?: streams.audioTrackOptions.firstOrNull()
                    val rawAudioUrl = mp4AudioTrack?.url ?: streams.audioOnlyUrl
                        ?: error("No downloadable audio stream available")
                    val audioUrl = DownloaderImpl.enhanceStreamUrl(rawAudioUrl, cpn)

                    downloadUrlChunked(
                        url = audioUrl,
                        destFile = outFile,
                        onProgress = { pct, bytes ->
                            scope.launch {
                                downloadDao.updateDownloadProgress(
                                    videoId = videoId,
                                    status = DownloadStatus.DOWNLOADING.name,
                                    progressPercent = pct.coerceIn(1, 99),
                                    fileSizeBytes = bytes
                                )
                            }
                        }
                    )
                } else {
                    // Pick hardware-compatible MP4 quality option (prefer H.264/avc1 over AV1) so MediaMuxer succeeds reliably
                    val downloadableQualities = streams.qualityOptions
                        .filter {
                            (it.sourceType == StreamSourceType.PROGRESSIVE || it.sourceType == StreamSourceType.MERGING) &&
                                it.mimeType.contains("mp4", ignoreCase = true)
                        }
                        .sortedByDescending { it.isHardwareSafe }
                    val targetOpt = when {
                        chosenQuality != null &&
                            (chosenQuality.sourceType == StreamSourceType.PROGRESSIVE || chosenQuality.sourceType == StreamSourceType.MERGING) &&
                            chosenQuality.mimeType.contains("mp4", true) -> chosenQuality
                        chosenQuality != null -> downloadableQualities.firstOrNull { it.height <= chosenQuality.height }
                            ?: downloadableQualities.firstOrNull()
                        else -> downloadableQualities.firstOrNull { it.height <= 720 }
                            ?: downloadableQualities.firstOrNull()
                    } ?: error("Direct MP4 download unavailable on this stream")

                    val videoUrl = DownloaderImpl.enhanceStreamUrl(targetOpt.videoUrl, cpn)
                    if (targetOpt.isMuxed || targetOpt.audioUrl.isNullOrBlank()) {
                        downloadUrlChunked(
                            url = videoUrl,
                            destFile = outFile,
                            onProgress = { pct, bytes ->
                                scope.launch {
                                    downloadDao.updateDownloadProgress(
                                        videoId = videoId,
                                        status = DownloadStatus.DOWNLOADING.name,
                                        progressPercent = pct.coerceIn(1, 99),
                                        fileSizeBytes = bytes
                                    )
                                }
                            }
                        )
                    } else {
                        val mp4AudioUrl = streams.audioTrackOptions
                            .firstOrNull { it.mimeType.contains("mp4", true) || it.mimeType.contains("m4a", true) }
                            ?.url ?: targetOpt.audioUrl
                        val audioUrl = DownloaderImpl.enhanceStreamUrl(mp4AudioUrl, cpn)

                        downloadUrlChunked(
                            url = videoUrl,
                            destFile = tempVideo,
                            onProgress = { pct, bytes ->
                                val scaled = (pct * 0.78f).toInt().coerceIn(1, 78)
                                scope.launch {
                                    downloadDao.updateDownloadProgress(
                                        videoId = videoId,
                                        status = DownloadStatus.DOWNLOADING.name,
                                        progressPercent = scaled,
                                        fileSizeBytes = bytes
                                    )
                                }
                            }
                        )

                        downloadUrlChunked(
                            url = audioUrl,
                            destFile = tempAudio,
                            onProgress = { pct, bytes ->
                                val scaled = (78 + pct * 0.16f).toInt().coerceIn(78, 94)
                                scope.launch {
                                    downloadDao.updateDownloadProgress(
                                        videoId = videoId,
                                        status = DownloadStatus.DOWNLOADING.name,
                                        progressPercent = scaled,
                                        fileSizeBytes = tempVideo.length() + bytes
                                    )
                                }
                            }
                        )

                        downloadDao.updateDownloadProgress(
                            videoId = videoId,
                            status = DownloadStatus.MUXING.name,
                            progressPercent = 96,
                            fileSizeBytes = tempVideo.length() + tempAudio.length()
                        )

                        val muxOk = NativeMediaMuxer.muxMp4VideoAndM4aAudio(
                            videoPath = tempVideo.absolutePath,
                            audioPath = tempAudio.absolutePath,
                            outputPath = outFile.absolutePath
                        )
                        if (!muxOk) {
                            error("Native MP4 muxing failed")
                        }
                    }
                }

                val finalBytes = outFile.length()
                require(outFile.exists() && finalBytes > 1024L) { "Downloaded file was empty" }
                downloadDao.updateDownloadProgress(
                    videoId = videoId,
                    status = DownloadStatus.COMPLETED.name,
                    progressPercent = 100,
                    fileSizeBytes = finalBytes,
                    errorMessage = null
                )
            } catch (e: Exception) {
                runCatching { outFile.delete() }
                downloadDao.updateDownloadProgress(
                    videoId = videoId,
                    status = DownloadStatus.FAILED.name,
                    progressPercent = 0,
                    fileSizeBytes = 0L,
                    errorMessage = e.message ?: "Download failed"
                )
            } finally {
                runCatching { tempVideo.delete() }
                runCatching { tempAudio.delete() }
                activeJobs.remove(videoId)
            }
        }
        activeJobs[videoId] = job
    }

    fun cancelOrDeleteDownload(videoId: String) {
        activeJobs.remove(videoId)?.cancel()
        scope.launch {
            val existing = downloadDao.getDownloadByIdSync(videoId)
            if (existing != null) {
                runCatching { File(existing.filePath).delete() }
                downloadDao.deleteDownloadById(videoId)
            }
            runCatching { File(downloadsDir(), "tmp_v_$videoId.mp4").delete() }
            runCatching { File(downloadsDir(), "tmp_a_$videoId.m4a").delete() }
        }
    }

    /**
     * FluxTube "Save to Device": exports an app-private offline lecture to public Movies/Lectrube or Music/Lectrube
     * via MediaStore without requiring legacy storage permissions on modern Android.
     */
    suspend fun exportDownloadToPublicMedia(videoId: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val entity = downloadDao.getDownloadByIdSync(videoId)
                ?: error("Offline lecture not found")
            val source = File(entity.filePath)
            require(source.exists()) { "Downloaded file missing on disk" }

            val safeTitle = entity.title
                .replace(Regex("""[^\w\s-]"""), "")
                .trim()
                .take(55)
                .ifBlank { "Lectrube_${entity.videoId}" }
            val ext = if (entity.isAudioOnly) "m4a" else "mp4"
            val mime = if (entity.isAudioOnly) "audio/mp4" else "video/mp4"
            val displayName = "$safeTitle.$ext"

            val resolver = appContext.contentResolver
            val collection = if (entity.isAudioOnly) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                }
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                }
            }

            val folder = if (entity.isAudioOnly) {
                "${Environment.DIRECTORY_MUSIC}/Lectrube"
            } else {
                "${Environment.DIRECTORY_MOVIES}/Lectrube"
            }

            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.MediaColumns.RELATIVE_PATH, folder)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
            }

            val uri = resolver.insert(collection, values)
                ?: error("Could not create MediaStore entry")

            resolver.openOutputStream(uri)?.use { out ->
                source.inputStream().use { input ->
                    input.copyTo(out, bufferSize = 256 * 1024)
                }
            } ?: error("Could not open MediaStore output stream")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val doneValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                resolver.update(uri, doneValues, null, null)
            }
            "$folder/$displayName"
        }
    }

    private suspend fun downloadUrlChunked(
        url: String,
        destFile: File,
        onProgress: (percent: Int, downloadedBytes: Long) -> Unit
    ) = coroutineScope {
        val client = DownloaderImpl.getDownloadHttpClient()
        destFile.parentFile?.mkdirs()
        if (destFile.exists()) destFile.delete()

        // Probe content length via small 0-0 Range request (reliable on googlevideo.com)
        val totalBytes = runCatching {
            val probeReq = okhttp3.Request.Builder()
                .url(url)
                .header("User-Agent", DownloaderImpl.DOWNLOAD_USER_AGENT)
                .header("Range", "bytes=0-0")
                .build()
            client.newCall(probeReq).execute().use { resp ->
                val contentRange = resp.header("Content-Range").orEmpty()
                contentRange.substringAfter("/", "").toLongOrNull()
                    ?: resp.header("Content-Length")?.toLongOrNull()
                    ?: -1L
            }
        }.getOrDefault(-1L)

        // Parallel 512 KB chunked Range download (3 workers, matching FluxTube DownloadImpl)
        if (totalBytes > CHUNK_SIZE_BYTES * 2) {
            RandomAccessFile(destFile, "rw").use { raf ->
                raf.setLength(totalBytes)
            }
            val ranges = mutableListOf<LongRange>()
            var offset = 0L
            while (offset < totalBytes) {
                val end = (offset + CHUNK_SIZE_BYTES - 1L).coerceAtMost(totalBytes - 1L)
                ranges += offset..end
                offset = end + 1L
            }

            val nextRangeIndex = java.util.concurrent.atomic.AtomicInteger(0)
            val downloadedCounter = AtomicLong(0L)
            var lastReportedPct = -1

            val workers = (0 until PARALLEL_WORKERS).map {
                async(Dispatchers.IO) {
                    val buf = ByteArray(32 * 1024)
                    while (isActive) {
                        val idx = nextRangeIndex.getAndIncrement()
                        if (idx >= ranges.size) break
                        val range = ranges[idx]
                        val req = okhttp3.Request.Builder()
                            .url(url)
                            .header("User-Agent", DownloaderImpl.DOWNLOAD_USER_AGENT)
                            .header("Range", "bytes=${range.first}-${range.last}")
                            .build()
                        client.newCall(req).execute().use { resp ->
                            if (!resp.isSuccessful && resp.code != 206) {
                                error("Chunk HTTP ${resp.code}")
                            }
                            val stream = resp.body?.byteStream() ?: error("Empty chunk body")
                            RandomAccessFile(destFile, "rw").use { raf ->
                                raf.seek(range.first)
                                while (isActive) {
                                    val read = stream.read(buf)
                                    if (read == -1) break
                                    raf.write(buf, 0, read)
                                    val totalDone = downloadedCounter.addAndGet(read.toLong())
                                    val pct = ((totalDone * 100L) / totalBytes).toInt().coerceIn(1, 99)
                                    if (pct != lastReportedPct) {
                                        lastReportedPct = pct
                                        onProgress(pct, totalDone)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            workers.awaitAll()
        } else {
            // Single-stream fallback when Content-Length is unknown
            val req = okhttp3.Request.Builder()
                .url(url)
                .header("User-Agent", DownloaderImpl.DOWNLOAD_USER_AGENT)
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("Download HTTP ${resp.code}")
                val body = resp.body ?: error("Empty response body")
                val expected = body.contentLength()
                var written = 0L
                var lastPct = -1
                val buf = ByteArray(32 * 1024)
                FileOutputStream(destFile).use { out ->
                    body.byteStream().use { input ->
                        while (isActive) {
                            val read = input.read(buf)
                            if (read == -1) break
                            out.write(buf, 0, read)
                            written += read
                            val pct = if (expected > 0L) {
                                ((written * 100L) / expected).toInt().coerceIn(1, 99)
                            } else {
                                (written / (256 * 1024L)).toInt().coerceIn(5, 90)
                            }
                            if (pct != lastPct) {
                                lastPct = pct
                                onProgress(pct, written)
                            }
                        }
                    }
                }
            }
        }
    }

    companion object {
        private const val CHUNK_SIZE_BYTES = 512L * 1024L // 512 KB chunks (FluxTube pattern)
        private const val PARALLEL_WORKERS = 3
    }
}
