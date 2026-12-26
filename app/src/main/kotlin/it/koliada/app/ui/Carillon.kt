package it.koliada.app.ui

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

/** The small bells of the houses, made here and played over whatever is on, at the volume of the music. */
internal class Carillon {
    // Making a sound and starting it may take some milliseconds: never on the thread that draws.
    private val hands = Executors.newSingleThreadExecutor { Thread(it, "carillon").apply { isDaemon = true } }
    private val sounds = HashMap<Int, ShortArray>()
    /** So many can ring together: with one more, the oldest stops. */
    private val voices = arrayOfNulls<AudioTrack>(8)
    private var next = 0

    init { hands.execute { for (pitch in 67..84) sound(pitch) } }

    /** [pitch] is a MIDI number, [loud] is 1 at full volume. */
    fun ring(pitch: Int, loud: Float = 1f) {
        if (loud > 0 && !hands.isShutdown) hands.execute {
            runCatching {
                val sound = sound(pitch)
                val i = next++ % voices.size
                val v = voices[i]?.also { it.stop() } ?: voice().also { voices[i] = it }
                v.write(sound, 0, sound.size)
                v.reloadStaticData()
                v.setVolume(loud)
                v.play()
            }
        }
    }

    fun release() { hands.execute { voices.forEach { it?.release() }; voices.fill(null) }; hands.shutdown() }

    private fun sound(pitch: Int) = sounds.getOrPut(pitch) { bellSound(pitch) }

    private fun voice() = AudioTrack.Builder()
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
        .setAudioFormat(AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
        .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(LENGTH * 2).build()

    internal companion object {
        const val RATE = 22_050
        private const val SECONDS = 1.5f
        private const val LENGTH = (RATE * SECONDS).toInt()

        /** A tone and two higher ones that die out sooner, as in a small bell. */
        fun bellSound(pitch: Int): ShortArray {
            val turn = 2 * PI * 440 * 2.0.pow((pitch - 69) / 12.0) / RATE
            return ShortArray(LENGTH) { n ->
                val t = n.toFloat() / RATE
                fun tone(times: Double, loud: Float, seconds: Float) = loud * exp(-6.9f * t / seconds) * sin(turn * times * n).toFloat()
                // Two milliseconds to rise and the last fifty to fall, or it would click.
                val edge = minOf(1f, t / .002f, (SECONDS - t) / .05f)
                ((tone(1.0, .3f, 1.5f) + tone(2.01, .13f, .8f) + tone(3.9, .05f, .35f)) * edge * Short.MAX_VALUE).toInt().toShort()
            }
        }
    }
}
