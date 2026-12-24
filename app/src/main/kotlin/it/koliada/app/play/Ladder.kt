package it.koliada.app.play

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy

/**
 * What to try next when the address of a video does not play.
 * YouTube sometimes refuses (403) every address it handed out together, whatever the format, and accepts the next ones:
 * after a refusal new addresses come first, the other formats later.
 */
class Ladder {
    enum class Step { NEW_ADDRESS, NEXT_FORMAT, MIRROR, NEXT_VIDEO }

    private var renewed = 0
    private var mirrored = false

    /** [refused]: the server answered with an error, instead of not answering or sending something unplayable. */
    fun next(refused: Boolean, formatsLeft: Boolean): Step = when {
        refused && !mirrored && renewed < MAX_RENEWALS -> { renewed++; Step.NEW_ADDRESS }
        formatsLeft -> Step.NEXT_FORMAT
        renewed == 0 -> { renewed++; Step.NEW_ADDRESS }
        !mirrored -> { mirrored = true; Step.MIRROR }
        else -> Step.NEXT_VIDEO
    }

    private companion object { const val MAX_RENEWALS = 2 }
}

/** Asking again for a refused address never helps: by default the player does it three more times, for 3 s and more. */
@OptIn(UnstableApi::class)
class RefusalPolicy : DefaultLoadErrorHandlingPolicy() {
    override fun getRetryDelayMsFor(info: LoadErrorHandlingPolicy.LoadErrorInfo): Long {
        val refused = generateSequence<Throwable>(info.exception) { it.cause }
            .any { it is HttpDataSource.InvalidResponseCodeException && it.responseCode in setOf(403, 404, 410) }
        return if (refused) C.TIME_UNSET else super.getRetryDelayMsFor(info)
    }
}
