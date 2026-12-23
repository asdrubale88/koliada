package it.koliada.app

import it.koliada.app.data.Mark
import it.koliada.app.data.activeWord
import it.koliada.app.data.applyWordMark
import it.koliada.app.data.copyToRepeats
import it.koliada.app.data.lineStarts
import it.koliada.app.data.nearestPass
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

class RefineTest {
    private val seq = listOf(Mark(1000, 0), Mark(5000, 1), Mark(9000, 0))

    @Test fun exactWordMarksBeatTheEstimate() {
        val marks = listOf(Mark(1000, 0, 0), Mark(1100, 0, 1), Mark(4000, 0, 2), Mark(5000, 1))
        val w = listOf(5, 5, 5)
        assertEquals(1, activeWord(marks, 2000, w))
        assertEquals(2, activeWord(marks, 4500, w))
    }

    @Test fun firstWordReplacesTheOldPass() {
        val marks = listOf(Mark(1000, 0), Mark(5000, 1), Mark(9000, 0))
        val (after, removed) = applyWordMark(marks, lineStarts(marks), 0, Mark(1300, 0, 0))
        assertEquals(listOf(Mark(1300, 0, 0), Mark(5000, 1), Mark(9000, 0)), after)
        assertEquals(listOf(Mark(1000, 0)), removed)
        val (again, none) = applyWordMark(after, seq, 0, Mark(2000, 0, 1))
        assertEquals(Mark(2000, 0, 1), again[1]); assertEquals(emptyList<Mark>(), none)
    }

    @Test fun correctingOneWordLeavesTheOthers() {
        val marks = listOf(Mark(1000, 0, 0), Mark(1800, 0, 1), Mark(3000, 0, 2), Mark(5000, 1))
        val seq = lineStarts(marks)
        val (after, removed) = applyWordMark(marks, seq, 0, Mark(2000, 0, 1))
        assertEquals(listOf(Mark(1000, 0, 0), Mark(2000, 0, 1), Mark(3000, 0, 2), Mark(5000, 1)), after)
        assertEquals(listOf(Mark(1800, 0, 1)), removed)
    }

    @Test fun nearestPassPicksTheClosestRepeat() {
        val seq = listOf(Mark(1000, 3), Mark(5000, 4), Mark(9000, 3))
        assertEquals(0, nearestPass(seq, 3, 2000))
        assertEquals(2, nearestPass(seq, 3, 8000))
        assertEquals(-1, nearestPass(seq, 7, 8000))
    }

    @Test fun copiesWordTimingToOtherPasses() {
        val marks = listOf(Mark(1000, 0, 0), Mark(1800, 0, 1), Mark(3000, 0, 2), Mark(5000, 1), Mark(9000, 0))
        val out = copyToRepeats(marks, lineStarts(marks), 0, 3)
        assertEquals(listOf(Mark(9000, 0, 0), Mark(9800, 0, 1), Mark(11000, 0, 2)), out.filter { it.t >= 9000 })
        assertEquals(3, out.count { it.t < 5000 })
    }
}
