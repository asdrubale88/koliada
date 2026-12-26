package it.koliada.app.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import androidx.annotation.RawRes
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReferenceArray
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tanh

/** Whoever gives the town its voices. */
internal interface TownVoices {
    /** Whether the town may be heard now. When it may not, what is playing fades out quickly. */
    fun allow(on: Boolean)
    /** How loud each [Bed] must be, and from which side. */
    fun set(loud: FloatArray, sides: FloatArray)
    /** [loud] is 1 at full volume. */
    fun say(what: Say, side: Float, loud: Float = 1f)
    /** How loud the choir is singing, from 0 to 1, or -1 when it is not heard. */
    val choir: Float
    /** Forgets the sounds, which take some memory, until they are wanted again. */
    fun rest()

    object None : TownVoices {
        override fun allow(on: Boolean) {}
        override fun set(loud: FloatArray, sides: FloatArray) {}
        override fun say(what: Say, side: Float, loud: Float) {}
        override val choir get() = -1f
        override fun rest() {}
    }
}

/** Puts the sounds together. The beds go round and round, each at its own strength, and never jump: they get there little by little. */
internal class TownMix {
    private class Channel { var at = 0; var left = 0f; var right = 0f; var wantLeft = 0f; var wantRight = 0f; val silent get() = left < .0005f && right < .0005f && wantLeft == 0f && wantRight == 0f }
    private class Voice(val sound: ShortArray, val left: Float, val right: Float) { var at = 0; var gain = 1f; var over = false }

    private val beds = List(Bed.entries.size) { Channel() }
    private val voices = mutableListOf<Voice>()
    private var sum = FloatArray(0)
    private var envelope = 0f
    /** See [TownVoices.choir]. */
    var choir = -1f; private set

    fun set(b: Bed, loud: Float, side: Float) = beds[b.ordinal].run { wantLeft = BEDS * loud * left(side); wantRight = BEDS * loud * right(side) }

    fun say(sound: ShortArray, side: Float, loud: Float = 1f) { voices += Voice(sound, VOICES * loud * left(side), VOICES * loud * right(side)) }

    /** Lets what is being said go down with the rest. */
    fun hush() { for (b in beds) { b.wantLeft = 0f; b.wantRight = 0f }; voices.forEach { it.over = true } }

    val silent get() = voices.isEmpty() && beds.all { it.silent }

    /** The next moments, left and right in turn. A bed whose [sound] is not ready yet waits at its beginning. */
    fun fill(out: ShortArray, sound: (Bed) -> ShortArray?) {
        val n = out.size / 2
        if (sum.size != out.size) sum = FloatArray(out.size)
        sum.fill(0f)
        var singing = false
        for (b in Bed.entries) {
            val c = beds[b.ordinal]
            if (c.silent) { c.at = 0; c.left = 0f; c.right = 0f; continue }
            val s = sound(b)
            if (s == null) { if (c.wantLeft == 0f && c.wantRight == 0f) { c.left = 0f; c.right = 0f }; continue }
            val choral = b == Bed.CHOIR || b == Bed.FAR_CHOIR && !singing
            if (choral) singing = true
            for (i in 0 until n) {
                c.left += (c.wantLeft - c.left) * GLIDE
                c.right += (c.wantRight - c.right) * GLIDE
                val x = s[c.at].toFloat()
                if (++c.at == s.size) c.at = 0
                sum[2 * i] += x * c.left
                sum[2 * i + 1] += x * c.right
                if (choral) envelope += (abs(x) - envelope) * if (abs(x) > envelope) .01f else .0006f
            }
        }
        choir = if (singing) (envelope / 9000f - .15f).coerceIn(0f, 1f) else -1f
        for (v in voices) {
            val m = minOf(n, v.sound.size - v.at)
            for (i in 0 until m) { if (v.over) v.gain -= v.gain * GLIDE * 3; val x = v.sound[v.at++] * v.gain; sum[2 * i] += x * v.left; sum[2 * i + 1] += x * v.right }
        }
        voices.removeAll { it.at >= it.sound.size || it.gain < .001f }
        // Many together may be too loud: they are rounded off instead of cut.
        for (i in out.indices) out[i] = (tanh(sum[i] / 32768f) * 32767f).toInt().toShort()
    }

    private fun left(side: Float) = cos((side + 1) * PI.toFloat() / 4)
    private fun right(side: Float) = sin((side + 1) * PI.toFloat() / 4)

    internal companion object {
        const val RATE = 32_000
        /** As loud as the bells of the houses, or on the speaker of a phone they would be lost. */
        private const val BEDS = 2.1f
        private const val VOICES = 1.6f
        /** About a fifth of a second to get to a new strength. */
        private const val GLIDE = 1f / (RATE * .2f)
    }
}

/**
 * Plays the town, at the volume of the music, whatever the ringer does. It never speaks over anything: it is silent during a
 * call and while something else is playing, and it stops as soon as another app wants to be heard.
 */
internal class TownSound(context: Context) : TownVoices {
    private val context = context.applicationContext
    private val audio = this.context.getSystemService(AudioManager::class.java)
    private val loader = Executors.newSingleThreadExecutor { Thread(it, "town-loader").apply { isDaemon = true } }
    private val beds = AtomicReferenceArray<ShortArray>(Bed.entries.size)
    private val said = AtomicReferenceArray<ShortArray>(Say.entries.size)
    private val asked = HashSet<Int>()
    /** Guards [mix] and [player]. */
    private val lock = Object()
    private val mix = TownMix()
    private var player: Thread? = null
    @Volatile private var allowed = false
    /** Another app has taken over: silent until the town is allowed again. */
    @Volatile private var taken = false
    /** Bumped by [rest], so that a sound still being read then is not kept. */
    @Volatile private var turn = 0
    private var asks = 0
    private var refused = false
    @Volatile override var choir = -1f; private set

    private val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setAudioAttributes(attributes)
        .setOnAudioFocusChangeListener { if (it == AudioManager.AUDIOFOCUS_LOSS) taken = true else if (it < 0) { refused = true; asks = 1 - RETRY }; if (it < 0) { synchronized(lock) { mix.hush() } } }.build()

    override fun allow(on: Boolean) {
        if (on) { taken = false; asks = 0 }
        allowed = on
        if (!on) synchronized(lock) { mix.hush() }
    }

    override fun set(loud: FloatArray, sides: FloatArray) {
        if (!allowed || taken) return
        // Asking the phone costs something: once a second is enough.
        if (asks++ % 20 == 0 && asks > 0) refused = calling() || loud.any { it > 0 } && !begin()
        if (refused) return synchronized(lock) { mix.hush() }
        if (synchronized(lock) { player == null } && (loud.all { it == 0f } || !begin())) return
        for (b in Bed.entries) if (loud[b.ordinal] > 0) load(b.sound, beds, b.ordinal)
        synchronized(lock) { for (b in Bed.entries) mix.set(b, loud[b.ordinal], sides[b.ordinal]) }
    }

    override fun say(what: Say, side: Float, loud: Float) {
        if (loud <= 0 || !allowed || taken || calling() || !begin()) return
        load(what.sound, said, what.ordinal)
        val now = turn
        loader.execute { said[what.ordinal]?.let { if (allowed && !taken && now == turn) synchronized(lock) { mix.say(it, side, loud); keepPlaying() } } }
    }

    override fun rest() {
        turn++
        asked.clear()
        loader.execute { for (i in 0 until beds.length()) beds[i] = null; for (i in 0 until said.length()) said[i] = null }
    }

    private fun calling() = audio.mode != AudioManager.MODE_NORMAL

    /** Starts the player if it is not already going. False if something else is on. */
    private fun begin(): Boolean {
        if (synchronized(lock) { player != null }) return true
        if (audio.isMusicActive || audio.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return false
        synchronized(lock) { keepPlaying() }
        return true
    }

    private fun keepPlaying() { if (player == null) player = Thread(::play, "town-sound").apply { isDaemon = true; start() } }

    private fun play() {
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO)
        val track = runCatching {
            val format = AudioFormat.Builder().setSampleRate(TownMix.RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build()
            val least = AudioTrack.getMinBufferSize(TownMix.RATE, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT)
            AudioTrack.Builder().setAudioAttributes(attributes).setAudioFormat(format).setBufferSizeInBytes(maxOf(least, BLOCK * 4 * 5)).build().also { it.play() }
        }.getOrNull()
        val block = ShortArray(BLOCK * 2)
        // A sound that is being read may take a moment: only after a second of nothing the player goes away.
        var nothing = 0
        while (true) {
            val over = synchronized(lock) {
                nothing = if (mix.silent) nothing + 1 else 0
                mix.fill(block) { beds[it.ordinal] }
                choir = mix.choir
                (track == null || nothing > TownMix.RATE / BLOCK).also { if (it) { player = null; mix.hush() } }
            }
            if (over || track!!.write(block, 0, block.size) < 0) break
        }
        choir = -1f
        synchronized(lock) { if (player === Thread.currentThread()) player = null }
        runCatching { track?.stop(); track?.release() }
        if (synchronized(lock) { player == null }) audio.abandonAudioFocusRequest(focus)
    }

    private fun load(@RawRes id: Int, into: AtomicReferenceArray<ShortArray>, i: Int) {
        if (!asked.add(id)) return
        val now = turn
        loader.execute { runCatching { decode(id) }.getOrNull()?.let { if (now == turn) into[i] = it } }
    }

    /** The whole sound in memory: they are short, at [TownMix.RATE] and with one channel. */
    private fun decode(@RawRes id: Int): ShortArray {
        val from = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            context.resources.openRawResourceFd(id).use { from.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            val format = from.getTrackFormat(0)
            from.selectTrack(0)
            codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!).apply { configure(format, null, null, 0); start() }
            var sound = ShortArray((format.getLong(MediaFormat.KEY_DURATION) * TownMix.RATE / 1_000_000).toInt() + 4096)
            var size = 0
            val info = MediaCodec.BufferInfo()
            var fed = false
            while (true) {
                if (!fed) codec.dequeueInputBuffer(5_000).takeIf { it >= 0 }?.let { i ->
                    val n = from.readSampleData(codec.getInputBuffer(i)!!, 0)
                    fed = n < 0
                    codec.queueInputBuffer(i, 0, maxOf(n, 0), maxOf(from.sampleTime, 0), if (fed) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0)
                    from.advance()
                }
                val o = codec.dequeueOutputBuffer(info, 5_000)
                if (o < 0) continue
                val pcm = codec.getOutputBuffer(o)!!.apply { position(info.offset); limit(info.offset + info.size) }.order(java.nio.ByteOrder.nativeOrder()).asShortBuffer()
                val n = pcm.remaining()
                if (size + n > sound.size) sound = sound.copyOf(maxOf(size + n, sound.size * 3 / 2))
                pcm.get(sound, size, n)
                size += n
                codec.releaseOutputBuffer(o, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return sound.copyOf(size)
            }
        } finally {
            codec?.release()
            from.release()
        }
    }

    /** A fiftieth of a second. */
    private companion object {
        const val BLOCK = TownMix.RATE / 50
        /** After somebody has spoken over it, five seconds, in twentieths. */
        const val RETRY = 100
    }
}
