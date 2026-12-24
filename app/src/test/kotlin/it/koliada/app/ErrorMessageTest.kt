package it.koliada.app

import it.koliada.app.net.YouTubeBlocked
import it.koliada.app.play.BLOCKED_MESSAGE
import it.koliada.app.play.NO_AUDIO_MESSAGE
import it.koliada.app.play.OFFLINE_MESSAGE
import it.koliada.app.play.errorMessage
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException
import java.net.UnknownHostException

class ErrorMessageTest {
    @Test fun theLibrariesTextIsNeverShown() {
        val offline = UnknownHostException("Unable to resolve host \"www.youtube.com\": No address associated with hostname")
        assertEquals(OFFLINE_MESSAGE, errorMessage(offline))
        assertEquals(OFFLINE_MESSAGE, errorMessage(RuntimeException("wrapped", offline)))
        assertEquals(BLOCKED_MESSAGE, errorMessage(YouTubeBlocked()))
        assertEquals(NO_AUDIO_MESSAGE, errorMessage(IOException("unexpected end of stream")))
    }
}
