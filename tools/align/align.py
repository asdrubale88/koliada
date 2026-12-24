#!/usr/bin/env python3
"""Forced alignment of the lyrics in Songs.kt with a recording.

A CTC acoustic model says, every 20 ms, how likely each letter is. A Viterbi search over all the lines of a song
then finds the best path through the audio: lines normally follow one another, but any line may come next (at a
cost), so repeats and refrains are discovered from the sound and not assumed. Output: the start of every word sung.
"""
import re
from dataclasses import dataclass

import numpy as np

FRAME_MS = 20
SONG = re.compile(r'\bid = "([^"]+)"')


@dataclass
class Song:
    id: str
    video: str | None
    lines: list  # list of lists of Cyrillic words
    marks: list  # (ms, line, word or -1)


def read_songs(path):
    src = open(path, encoding="utf-8").read()
    songs = []
    for block in re.split(r"\n    private fun ", src)[1:]:
        m = SONG.search(block)
        lines = [[t.split("=")[0] for t in s.split()] for s in re.findall(r'^\s*line\("([^"]*)"', block, re.M)]
        video = re.search(r'videoId = "([^"]+)"', block)
        marks = [(int(a), int(b), int(c) if c else -1) for a, b, c in re.findall(r"Mark\((\d+), (\d+)(?:, (\d+))?\)", block)]
        songs.append(Song(m[1], video[1] if video else None, lines, marks))
    return songs


def letters(word):
    """Only the letters that are sung: no punctuation, one kind of apostrophe left out."""
    return re.sub(r"[^а-щьюяєіїґ]", "", word.lower())


UROMAN = dict(zip("абвгґдеєжзиіїйклмнопрстуфхцчшщьюя",
                  "a b v h g d e ye zh z y i yi y k l m n o p r s t u f kh ts ch sh shch - yu ya".split()))
UROMAN["ь"] = ""


def encode(word, vocab, roman):
    s = letters(word)
    if roman:
        s = "".join(UROMAN[c] for c in s)
    return [vocab[c] for c in s if c in vocab]


def viterbi(logp, lines, blank=0, jump=12.0, gap=-5.0, complete=False, windows=None):
    """logp: frames x tokens. lines: per line, per word, token ids.

    Returns passes [(line, [word start frames], end frame, mean log-probability of its letters)].
    jump: cost of going to a line other than the next one. gap: score per frame of music without words.
    windows: per line, the frames (from, to) outside which it cannot be sung.
    complete: the path must reach the end of the last line.
    """
    tok, line_of, word_of, first, last = [], [], [], [], []
    for li, words in enumerate(lines):
        first.append(len(tok))
        for wi, w in enumerate(words):
            for t in w:
                tok += [t, blank]
                line_of += [li, li]
                word_of += [wi, wi]
        last.append(len(tok) - 1)
    tok, line_of, word_of = map(np.array, (tok, line_of, word_of))
    first, last = np.array(first), np.array(last)
    n, L, T = len(tok), len(lines), len(logp)
    is_letter = np.arange(n) % 2 == 0
    # The blank may be skipped between two different letters of the same line.
    skip = np.zeros(n, bool)
    skip[2:] = is_letter[2:] & (tok[2:] != tok[:-2]) & (line_of[2:] == line_of[:-2])
    step = np.ones(n, bool)
    step[first] = False
    # One waiting state per line ("this line was the last one sung"), plus one for the beginning.
    cost = np.full((L + 1, L), jump)
    cost[np.arange(L - 1), np.arange(1, L)] = 0
    cost[L, :] = jump
    cost[L, 0] = 0
    v = np.full(n, -np.inf)
    w = np.full(L + 1, -np.inf)
    w[L] = 0.0
    back = np.zeros((T, n), np.int32)      # previous state; >= n means waiting state (value - n)
    back_w = np.zeros((T, L + 1), np.int32)
    idx = np.arange(n)
    lo, hi = (np.array(x)[line_of] for x in zip(*windows)) if windows else (np.zeros(n), np.full(n, T))
    for t in range(T):
        rest = max(logp[t, blank], gap)
        best, src = v.copy(), idx.copy()
        a = np.where(step, np.roll(v, 1), -np.inf)
        m = a > best
        best[m], src[m] = a[m], idx[m] - 1
        a = np.where(skip, np.roll(v, 2), -np.inf)
        m = a > best
        best[m], src[m] = a[m], idx[m] - 2
        enter = w[:, None] - cost
        k = enter.argmax(0)
        e = enter[k, np.arange(L)]
        m = e > best[first]
        best[first[m]], src[first[m]] = e[m], n + k[m]
        # A line ends on its last letter or on the blank after it.
        ends = np.stack([v[last - 1], v[last]])
        which = ends.argmax(0)
        ev = ends[which, np.arange(L)]
        nw, sw = w.copy(), n + np.arange(L + 1)
        m = ev > nw[:L]
        nw[:L][m] = ev[m]
        sw[:L][m] = (last - 1 + which)[m]
        w = nw + rest
        v = np.where((lo <= t) & (t <= hi), best + logp[t, tok], -np.inf)
        back[t], back_w[t] = src, sw
    if complete:
        w[:L - 1] = w[L] = -np.inf
        v[:first[-1]] = -np.inf
    s = n + int(w.argmax()) if w.max() >= v[last].max() else int(last[v[last].argmax()])
    path = np.empty(T, np.int64)
    for t in range(T - 1, -1, -1):
        path[t] = s
        s = back[t, s] if s < n else back_w[t, s - n]
    passes, prev = [], -1
    for t, s in enumerate(path):
        if s < n:
            if prev >= n or prev < 0 or line_of[prev] != line_of[s] or s < prev:
                passes.append(dict(line=int(line_of[s]), words={}, end=t, p=[]))
            cur = passes[-1]
            if is_letter[s]:
                cur["words"].setdefault(int(word_of[s]), t)
                cur["p"].append(logp[t, tok[s]])
                cur["end"] = t + 1
        prev = s
    return [(p["line"], [p["words"][k] for k in sorted(p["words"])], p["end"], float(np.mean(p["p"]))) for p in passes]


def align_order(logp, lines, order, blank=0, near=None, slack=150):
    """The same search when the order of the lines is already known: every pass in `order` must be found.

    near: passes already found by another model; every line stays within `slack` frames of them.
    """
    windows = near and [(p[1][0] - slack, p[2] + slack) for p in near]
    got = viterbi(logp, [lines[i] for i in order], blank, jump=1e9, complete=True, windows=windows)
    return [(order[g[0]], *g[1:]) for g in got]
