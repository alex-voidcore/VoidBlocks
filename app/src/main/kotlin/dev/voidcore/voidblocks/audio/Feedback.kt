package dev.voidcore.voidblocks.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import dev.voidcore.voidblocks.data.Settings
import dev.voidcore.voidblocks.engine.Move
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread
import kotlin.math.min
import kotlin.math.pow

/** Sound, music and vibration. Each follows its own switch in [settings]. */
class Feedback(private val context: Context, settings: Settings) {
    private enum class Sound(val make: () -> ShortArray) {
        PICK(Synth::pick), PLACE(Synth::place), CLEAR(Synth::clear), COMBO(Synth::combo), UNDO(Synth::undo), OVER(Synth::over)
    }

    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()
    private val pool = SoundPool.Builder().setMaxStreams(6).setAudioAttributes(attributes).build()
    private val ids = ConcurrentHashMap<Sound, Int>()
    private var song: Song? = null
    private var visible = false

    var settings: Settings = settings
        set(value) {
            field = value
            updateMusic()
        }

    init {
        thread(name = "sounds", isDaemon = true) {
            try {
                for (sound in Sound.entries) {
                    val file = File(context.cacheDir, "${sound.name.lowercase()}.wav")
                    file.writeBytes(Synth.wav(sound.make()))
                    ids[sound] = pool.load(file.path, 1)
                }
            } catch (_: java.io.IOException) {
                // Storage is full: the game is still playable without sound.
            }
        }
    }

    private fun play(sound: Sound, enabled: Boolean, rate: Float = 1f) {
        if (!settings.sounds || !enabled) return
        val id = ids[sound] ?: return
        pool.play(id, settings.soundVolume, settings.soundVolume, 1, 0, rate)
    }

    fun picked() {
        play(Sound.PICK, settings.placeSounds)
        vibrate(VibrationEffect.createOneShot(8, 50))
    }

    fun undone() {
        play(Sound.UNDO, settings.undoSounds)
        vibrate(VibrationEffect.createOneShot(12, 70))
    }

    fun moved(move: Move) {
        val combo = move.after.combo
        when {
            move.linesCleared == 0 -> {
                play(Sound.PLACE, settings.placeSounds)
                vibrate(VibrationEffect.createOneShot(14, 90))
            }
            else -> {
                play(Sound.CLEAR, settings.clearSounds)
                if (combo >= 2) {
                    // Climbs a major scale as the combo grows.
                    val step = SCALE[min(combo - 2, SCALE.lastIndex)]
                    play(Sound.COMBO, settings.comboSounds, 2f.pow(step / 12f))
                }
                val strength = min(255, 120 + 35 * move.linesCleared)
                vibrate(VibrationEffect.createWaveform(longArrayOf(0, 25, 40, 35), intArrayOf(0, strength, 0, strength), -1))
            }
        }
        if (move.after.isOver) play(Sound.OVER, true)
    }

    /** A sample for the volume slider and switches in settings. */
    fun preview() = play(Sound.CLEAR, true)

    fun vibratePreview() = vibrate(VibrationEffect.createOneShot(30, 150))

    private fun vibrate(effect: VibrationEffect) {
        if (!settings.vibration) return
        val vibrator = if (Build.VERSION.SDK_INT >= 31) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        vibrator?.vibrate(effect)
    }

    fun setVisible(value: Boolean) {
        visible = value
        updateMusic()
    }

    private fun updateMusic() {
        if (visible && settings.music) {
            val s = song ?: Song(attributes).also { song = it }
            s.volume = settings.musicVolume
        } else {
            song?.stop()
            song = null
        }
    }

    fun release() {
        setVisible(false)
        pool.release()
    }

    private class Song(attributes: AudioAttributes) {
        @Volatile var volume = 0f
        @Volatile private var running = true

        init {
            thread(name = "music", isDaemon = true) {
                val format = AudioFormat.Builder()
                    .setSampleRate(Synth.RATE)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
                val chunk = Synth.RATE / 10
                val minimum = AudioTrack.getMinBufferSize(
                    Synth.RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT,
                )
                val track = AudioTrack.Builder()
                    .setAudioAttributes(attributes)
                    .setAudioFormat(format)
                    .setBufferSizeInBytes(maxOf(minimum, chunk * 4))
                    .build()
                try {
                    track.setVolume(0f)
                    track.play()
                    var at = 0
                    var level = 0f
                    while (running) {
                        level += (volume * 0.6f - level) * 0.15f
                        track.setVolume(level)
                        val wrote = track.write(pcm, at, min(chunk, pcm.size - at))
                        if (wrote < 0) break
                        at = (at + wrote) % pcm.size
                    }
                    track.pause()
                    track.flush()
                } finally {
                    track.release()
                }
            }
        }

        fun stop() {
            running = false
        }
    }

    private companion object {
        val SCALE = intArrayOf(0, 2, 4, 5, 7, 9, 11, 12)
        val pcm: ShortArray by lazy { Synth.music() }
    }
}
