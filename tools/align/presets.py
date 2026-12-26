#!/usr/bin/env python3
"""Line and word times for every song, as Kotlin for `presetMarks`, with a report on how sure they are.

usage: presets.py EMISSIONS_DIR SONG_ID...

The order of the lines is what the Ukrainian recogniser hears. Each of the three models then places every word on its
own; the median is kept, so one model may be wrong without harm. SPREAD is how far apart the models are.
"""
import json
import pathlib
import sys

import numpy as np

import align

SONGS = pathlib.Path(__file__).parents[2] / "app/src/main/kotlin/it/koliada/app/data/Songs.kt"
# The models hear a letter when it is already recognisable, about 80 ms after the voice starts on it
# (measured where the voice comes back after a silence).
LEAD_MS = 80
# Words that are sung in the recording and are not in the app's text: found, so that they do not
# attract the words around them, and then left out.
EXTRA = {"oj-khto-khto": ["Миколаю"]}
# The last minute of «Бог ся рождає» is a verse that the app does not have; only its line 14 comes back in it.
# «В неділю рано» ends with one line sung four times, very slowly and by several voices.
# In «Ой хто, хто…» an "extra" between lines 3 and 4 is too long-drawn to be found without help.
ORDER = {"oj-khto-khto": [0, 1, 2, 3, 12, 2, 3, 12, 4, 5, 6, 7, 12, 6, 7, 12, 8, 9, 10, 11, 12, 10, 11, 12, 0, 1, 2, 3, 12, 2, 3, 12],
         "boh-sia-rozhdaie": [0, 1, 2, 3, 4, 5, 6, 7, 2, 3, 4, 5, 8, 9, 2, 3, 4, 5, 10, 11, 2, 3, 4, 5, 12, 13, 14, 14],
         "v-nediliu-rano": [*range(25), 17, 17, 17, 17]}
# «тут же, тут же…»: nine equal syllables are sung and the text has seven, so the models count them differently every
# time. The syllables are the same in every refrain: these are the first seven, in ms from the start of the line.
# The «в» of the slow end of «В неділю рано» is hardly heard: the word after it starts at 100.3 s, «рано» at 108.9.
OFFSETS = {("boh-sia-rozhdaie", 5): [0, 620, 1280, 1880, 2520, 2820, 3140], ("v-nediliu-rano", 24): [480, 560, 9160]}
MODELS = ("mms", "uk", "uk2")


def find(song, video, folder):
    """(order of the lines, model -> passes)"""
    d = np.load(pathlib.Path(folder) / f"{video}.npz")
    vocab = {m: json.loads(str(d[m + "_vocab"])) for m in MODELS}
    text = song.lines + [e.split() for e in EXTRA.get(song.id, [])]
    lines = {m: [[align.encode(w, vocab[m], m == "mms") for w in l] for l in text] for m in MODELS}
    order = ORDER.get(song.id) or [p[0] for p in align.viterbi(d["uk"], lines["uk"], vocab["uk"]["blank"])]
    first = align.align_order(d["uk"], lines["uk"], order, vocab["uk"]["blank"])
    # The others look within three seconds of it: a verse that is not in our text would lead them away.
    return order, {m: first if m == "uk" else align.align_order(d[m], lines[m], order, vocab[m]["blank"], near=first) for m in MODELS}


def times(song, passes):
    """[(line, [ms of every word], [distance between the two closest models], [distance between all])]"""
    out = []
    for group in zip(*passes.values()):
        t = np.sort(np.array([p[1] for p in group]) * align.FRAME_MS, axis=0)
        close = np.minimum(t[1] - t[0], t[2] - t[1])
        line, ms = group[0][0], t[1] - LEAD_MS
        if (song.id, line) in OFFSETS:
            ms = ms[0] + np.array(OFFSETS[song.id, line])
        if line < len(song.lines):
            out.append((line, ms, close, t[2] - t[0]))
    return out


def kotlin(found):
    rows, last = [], -1
    for line, ms, *_ in found:
        marks = []
        for w, t in enumerate(ms):
            last = max(int(t), last + 20)
            marks.append(f"Mark({last}, {line}, {w})")
        rows.append("            " + ", ".join(marks) + ",")
    return "\n".join(rows)


def main(folder, ids):
    songs = {s.id: s for s in align.read_songs(SONGS)}
    for i in ids:
        s = songs[i]
        order, passes = find(s, s.video, folder)
        found = times(s, passes)
        close, spread = (np.concatenate([f[k] for f in found]) for k in (2, 3))
        print(f"// {i}: {len(found)} lines, {len(spread)} words; two models within 100 ms on {np.mean(close <= 100):.0%} of words, "
              f"all three on {np.mean(spread <= 100):.0%}")
        for k, (line, ms, c, sp) in enumerate(found):
            for w in np.flatnonzero(c > 200):
                print(f"//   check pass {k} line {line} word {w} at {ms[w] / 1000:.2f} s: models {c[w]} ms apart")
        print(kotlin(found))


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2:])
