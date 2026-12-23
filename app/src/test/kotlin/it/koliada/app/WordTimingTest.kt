package it.koliada.app

import it.koliada.app.data.Mark
import it.koliada.app.data.activeWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WordTimingTest {
    private val marks = listOf(Mark(1000, 0), Mark(4400, 1), Mark(20000, 2))
    private val w = listOf(6, 5, 4) // Добрий вечір тобі

    @Test fun beforeFirstMarkNothingIsActive() = assertNull(activeWord(marks, 500, w))

    @Test fun wordsAdvanceInProportionToTheirLength() {
        assertEquals(0, activeWord(marks, 1100, w))
        assertEquals(1, activeWord(marks, 1000 + 1700, w)) // 3400ms line: first word takes ~1360ms
        assertEquals(2, activeWord(marks, 1000 + 3300, w))
    }

    @Test fun aLongGapDoesNotStretchTheLine() {
        // last mark at 20s, 5 letters -> capped at 1.5s: afterwards we stay on the last word
        assertEquals(0, activeWord(marks, 20100, listOf(2, 3)))
        assertEquals(1, activeWord(marks, 25000, listOf(2, 3)))
    }

    @Test fun leadMovesTheHighlightEarlier() {
        // 3400ms line, weights 6/5/4: second word starts at ~1360ms; with 700ms lead it starts at ~660ms
        assertEquals(0, activeWord(marks, 1000 + 500, w))
        assertEquals(1, activeWord(marks, 1000 + 800, w, leadMs = 700))
    }
}
