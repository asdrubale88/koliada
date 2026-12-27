package it.koliada.app.play

import it.koliada.app.data.Song
import it.koliada.app.net.Candidate

/**
 * The versions of a song: [first], then the synced one, then what YouTube [found].
 * Those two are there even if the search misses them or there is no network; [known] tells what they are called.
 */
fun versionsOf(song: Song, first: String?, found: List<Candidate>, known: List<Candidate> = emptyList()): List<Candidate> {
    val fixed = listOfNotNull(first, song.videoId).distinct()
    return fixed.map { id ->
        (found + known).firstOrNull { it.videoId == id && it.title.isNotBlank() }
            ?: Candidate(id, "", "", if (id == song.videoId) song.seconds?.toLong() ?: 0 else 0)
    } + found.filter { it.videoId !in fixed }.distinctBy { it.videoId }
}

/** The version to try when others did not play: the synced one before any other. */
fun nextToTry(song: Song, versions: List<Candidate>, tried: Set<String>): Int? =
    versions.indices.filter { versions[it].videoId !in tried }.let { left -> left.firstOrNull { versions[it].videoId == song.videoId } ?: left.firstOrNull() }
