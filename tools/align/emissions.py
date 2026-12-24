#!/usr/bin/env python3
"""Audio file -> letter probabilities every 20 ms, from three models (run once per recording).

usage: emissions.py OUT_DIR AUDIO...
Writes OUT_DIR/<video>.npz with `mms` (Meta's multilingual aligner, Latin letters), `uk` and `uk2` (two Ukrainian
recognisers, Cyrillic letters), all computed on the voice alone, separated from the instruments with Demucs.
"""
import json
import os
import pathlib
import subprocess
import sys

import numpy as np
import torch
import torchaudio
from demucs.apply import apply_model
from demucs.pretrained import get_model
from huggingface_hub import hf_hub_download
from transformers import Wav2Vec2ForCTC

UK = os.environ.get("UK_MODEL", "robinhad/wav2vec2-xls-r-300m-uk")
UK2 = os.environ.get("UK2_MODEL", "arampacha/wav2vec2-large-xlsr-ukrainian")
CHUNK, PAD = 30, 3  # seconds


def load(path, rate, channels):
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", path, "-f", "f32le", "-ac", str(channels), "-ar", str(rate), "-"],
                         check=True, capture_output=True).stdout
    return torch.from_numpy(np.frombuffer(raw, np.float32).copy().reshape(-1, channels).T)


def voice(path, model):
    """The singing alone, mono, 16 kHz."""
    x = load(path, model.samplerate, 2)
    mean, std = x.mean(), x.std()
    out = apply_model(model, ((x - mean) / std)[None], overlap=0.1, shifts=0, split=True)[0]
    v = (out[model.sources.index("vocals")] * std).mean(0)
    return torchaudio.functional.resample(v, model.samplerate, 16000)


def run(net, x):
    """Overlapping windows, so that long recordings fit in memory; only the middle of each window is kept."""
    out, size, pad = [], CHUNK * 16000, PAD * 16000
    frames = len(x) // 320
    for a in range(0, len(x), size):
        lo, hi = max(0, a - pad), min(len(x), a + size + pad)
        piece = x[lo:hi]
        piece = torch.nn.functional.pad((piece - piece.mean()) / (piece.std() + 1e-5), (0, 400))
        skip = (a - lo) // 320
        out.append(net(piece[None])[0][skip:skip + size // 320])
    return torch.cat(out)[:frames].log_softmax(-1).numpy().astype(np.float32)


def recogniser(name):
    """A Ukrainian recogniser: its network, its letters, its blank. `name` is on Hugging Face, or a local folder."""
    net = Wav2Vec2ForCTC.from_pretrained(name).eval()
    vocab = os.path.join(name, "vocab.json")
    vocab = json.load(open(vocab if os.path.exists(vocab) else hf_hub_download(name, "vocab.json"), encoding="utf-8"))
    return lambda x: net(x).logits, vocab, net.config.pad_token_id


def aligner():
    bundle = torchaudio.pipelines.MMS_FA
    net = bundle.get_model(with_star=False).eval()
    return lambda x: net(x)[0], bundle.get_dict(star=None), 0


MODELS = {"mms": aligner, "uk": lambda: recogniser(UK), "uk2": lambda: recogniser(UK2)}


def main(out_dir, files):
    """One step at a time, so that only one network is in memory. What an earlier run left is kept."""
    out = {f: pathlib.Path(out_dir) / (pathlib.Path(f).stem + ".npz") for f in files}
    have = {f: dict(np.load(p)) if p.exists() else {} for f, p in out.items()}
    with torch.inference_mode():
        todo = [f for f in files if "voice" not in have[f]]
        demucs = get_model("htdemucs").eval() if todo else None
        for f in todo:
            have[f]["voice"] = (voice(f, demucs) * 32767).clamp(-32768, 32767).short().numpy()
            np.savez(out[f], **have[f])
            print(f, "voice", flush=True)
        for name, make in MODELS.items():
            todo = [f for f in files if name not in have[f]]
            net, vocab, blank = make() if todo else (None, None, None)
            for f in todo:
                have[f][name] = run(net, torch.from_numpy(have[f]["voice"].astype(np.float32) / 32767))
                have[f][name + "_vocab"] = json.dumps(dict(vocab, blank=blank))
                np.savez(out[f], **have[f])
                print(f, name, flush=True)


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2:])
