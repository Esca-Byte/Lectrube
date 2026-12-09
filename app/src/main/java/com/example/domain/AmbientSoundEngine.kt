package com.example.domain

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.data.local.AmbientSound
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Generates seamless 100% offline ambient focus audio via AudioTrack PCM synthesis.
 */
class AmbientSoundEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var playbackJob: Job? = null
    private var currentSound: AmbientSound = AmbientSound.SILENT

    fun play(sound: AmbientSound) {
        if (sound == currentSound && playbackJob?.isActive == true) return
        stop()
        currentSound = sound
        if (sound == AmbientSound.SILENT) return

        playbackJob = scope.launch {
            val sampleRate = 22050
            val minBufferBytes = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBufferBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            val buffer = ShortArray(minBufferBytes / 2)
            var brownState = 0.0
            var lowPassState = 0.0
            var phase = 0L

            try {
                track.play()
                while (isActive) {
                    when (sound) {
                        AmbientSound.WHITE_NOISE -> {
                            for (i in buffer.indices) {
                                val white = (Random.nextDouble() * 2.0 - 1.0)
                                lowPassState = 0.72 * lowPassState + 0.28 * white
                                buffer[i] = (lowPassState * 2200.0).toInt().toShort()
                            }
                        }
                        AmbientSound.RAIN -> {
                            for (i in buffer.indices) {
                                val white = (Random.nextDouble() * 2.0 - 1.0)
                                brownState = (brownState + 0.03 * white).coerceIn(-1.0, 1.0)
                                val swell = 0.75 + 0.25 * sin(2.0 * PI * (phase + i) / (sampleRate * 6.0))
                                val droplet = if (Random.nextInt(900) == 0) 0.25 else 0.0
                                val sample = ((brownState * 0.85 + white * 0.14 + droplet) * swell)
                                buffer[i] = (sample.coerceIn(-1.0, 1.0) * 4200.0).toInt().toShort()
                            }
                        }
                        AmbientSound.LOFI -> {
                            // Warm Amaj7-inspired drone pad with gentle breathing LFO & vinyl warmth
                            val f1 = 220.0
                            val f2 = 277.18
                            val f3 = 329.63
                            val f4 = 415.30
                            for (i in buffer.indices) {
                                val t = (phase + i).toDouble() / sampleRate
                                val lfo = 0.65 + 0.35 * sin(2.0 * PI * 0.12 * t)
                                val pad = (
                                    0.38 * sin(2.0 * PI * f1 * t) +
                                        0.24 * sin(2.0 * PI * f2 * t) +
                                        0.22 * sin(2.0 * PI * f3 * t) +
                                        0.16 * sin(2.0 * PI * f4 * t)
                                    ) * lfo
                                val vinyl = (Random.nextDouble() * 2.0 - 1.0) * 0.03
                                val crackle = if (Random.nextInt(4500) == 0) 0.12 else 0.0
                                val sample = (pad * 0.55 + vinyl + crackle).coerceIn(-1.0, 1.0)
                                buffer[i] = (sample * 3400.0).toInt().toShort()
                            }
                        }
                        AmbientSound.SILENT -> break
                    }
                    phase += buffer.size
                    track.write(buffer, 0, buffer.size)
                }
            } finally {
                runCatching {
                    track.pause()
                    track.flush()
                    track.stop()
                    track.release()
                }
            }
        }
    }

    fun stop() {
        playbackJob?.cancel()
        playbackJob = null
        currentSound = AmbientSound.SILENT
    }
}
