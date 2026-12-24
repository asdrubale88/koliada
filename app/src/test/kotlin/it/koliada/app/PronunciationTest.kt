package it.koliada.app

import it.koliada.app.data.Songs
import java.text.Normalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Italian-style pronunciation keeps to the rules written at the top of Songs.kt. */
class PronunciationTest {
    private val vowels = "аеєиіїоуюя"
    private val words = Songs.all.flatMap { s -> s.lines.flatMap { it.words } }

    @Test fun oneStressOnEveryLongWord() = words.forEach { w ->
        // The two halves of «Царя-Бога» are words of their own.
        w.cy.split("-").zip(w.tr.split("-")).forEach { (cy, tr) ->
            val stresses = Normalizer.normalize(tr, Normalizer.Form.NFD).count { it == '\u0300' }
            val syllables = cy.lowercase().count { it in vowels }
            if (syllables > 1) assertEquals("${w.cy} = ${w.tr}", 1, stresses)
            else assertTrue("${w.cy} = ${w.tr}", stresses <= 1)
        }
    }

    @Test fun oldSpellingsAreGone() = (words.map { it.tr } + Songs.all.map { it.titleTr }).forEach { tr ->
        assertFalse(tr, Regex("j|tch|shch|yi\\b|(?<!c)'", RegexOption.IGNORE_CASE).containsMatchIn(tr))
    }

    @Test fun marksPointToExistingLinesAndWords() = Songs.all.forEach { s ->
        s.presetMarks.forEach { m ->
            assertTrue("${s.id} $m", m.line in s.lines.indices && m.word in -1..s.lines[m.line].words.lastIndex)
        }
    }
}
