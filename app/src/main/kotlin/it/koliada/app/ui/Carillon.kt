package it.koliada.app.ui

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/** Six small bells, one for each house, made here and played over whatever is on, at the volume of the music. */
internal class Carillon {
    // Making a note and starting it may take some milliseconds: never on the thread that draws.
    private val hands = Executors.newSingleThreadExecutor { Thread(it, "carillon").apply { isDaemon = true } }
    private val bells = arrayOfNulls<AudioTrack>(PITCHES.size)

    fun ring(i: Int) { if (!hands.isShutdown) hands.execute { runCatching { val b = bells[i] ?: make(i).also { bells[i] = it }; if (b.playState == AudioTrack.PLAYSTATE_PLAYING) b.stop(); b.reloadStaticData(); b.play() } } }

    fun release() { hands.execute { bells.forEach { it?.release() }; bells.fill(null) }; hands.shutdown() }

    private fun make(i: Int): AudioTrack {
        val sound = bellSound(PITCHES[i])
        return AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(sound.size * 2).build()
            .also { it.write(sound, 0, sound.size) }
    }

    internal companion object {
        const val RATE = 22_050
        /** G, A, B flat, C, D, F: with the first three begins «Щедрик». */
        val PITCHES = floatArrayOf(392f, 440f, 466.16f, 523.25f, 587.33f, 698.46f)

        /** A tone and two higher ones that die out sooner, as in a small bell. */
        fun bellSound(pitch: Float) = ShortArray((RATE * 1.5f).toInt()) { n ->
            val t = n.toFloat() / RATE
            fun tone(times: Float, loud: Float, seconds: Float) = loud * exp(-6.9f * t / seconds) * sin(2 * PI * pitch * times * t).toFloat()
            // Two milliseconds to rise and the last fifty to fall, or it would click.
            val edge = minOf(1f, t / .002f, (1.5f - t) / .05f)
            ((tone(1f, .3f, 1.5f) + tone(2.01f, .13f, .8f) + tone(3.9f, .05f, .35f)) * edge * Short.MAX_VALUE).toInt().toShort()
        }
    }
}
