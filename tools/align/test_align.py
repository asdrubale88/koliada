"""Self-test without any model: letters placed at known times must be found again, repeats included."""
import pathlib

import numpy as np

import align

SONGS = pathlib.Path(__file__).parents[2] / "app/src/main/kotlin/it/koliada/app/data/Songs.kt"


def synth(lines, order, rng, V, hold=6):
    ids, truth = [0] * 200, []
    for li in order:
        starts = []
        for w in lines[li]:
            starts.append(len(ids))
            for t in w:
                ids += [t] * rng.integers(1, hold) + [0] * rng.integers(1, hold)
        truth.append((li, starts))
        ids += [0] * int(rng.integers(0, 80))
    logits = rng.normal(0, 1, (len(ids), V))
    logits[np.arange(len(ids)), ids] += 5
    return logits - np.log(np.exp(logits).sum(1, keepdims=True)), truth


def main():
    rng = np.random.default_rng(1)
    songs = align.read_songs(SONGS)
    assert len(songs) == 11
    vocab = {c: i + 1 for i, c in enumerate("абвгґдеєжзиіїйклмнопрстуфхцчшщьюя")}
    for s in songs:
        lines = [[align.encode(w, vocab, False) for w in l] for l in s.lines]
        assert all(w for l in lines for w in l), s.id
        order = [m[1] for m in s.marks if m[2] <= 0] or [i for i in range(len(lines)) for _ in (0,)] + [2, 3]
        logp, truth = synth(lines, order, rng, len(vocab) + 1)
        got = align.viterbi(logp, lines)
        assert [g[0] for g in got] == order, (s.id, order, [g[0] for g in got])
        err = [abs(a - b) for g, t in zip(got, truth) for a, b in zip(g[1], t[1])]
        print(f"{s.id:18} passes {len(got):3}  word error, frames: median {np.median(err):.0f}, max {max(err)}")


main()
