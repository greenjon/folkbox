#!/usr/bin/env python3
# Tests the engine's output rates with sb_cli: files at their own rate come out sample for sample, and
# a change of rate between tracks loses nothing. Needs ffmpeg and numpy. Run with "make -C host test".
# SPDX-License-Identifier: GPL-2.0-or-later
import os, subprocess, sys, tempfile
from concurrent.futures import ThreadPoolExecutor
import numpy as np

CLI = os.path.join(os.path.dirname(os.path.abspath(__file__)), "sb_cli")
FREQUENCY = "40"  # SB_SET_PLAY_FREQUENCY in engine/sb_settings.h
CROSSFADE = ["-X", "5:0:2:0:2:0"]  # always, 2 s in and out
tmp = tempfile.TemporaryDirectory()
D = tmp.name

def tone(name, rate, hz, seconds=6):
    """A FLAC and what's in it. Rockbox's decoder takes blocks up to 8192 samples; ffmpeg's own choice is
    larger at high rates."""
    t = np.arange(int(rate * seconds)) / rate
    pcm = np.stack([np.sin(2 * np.pi * hz * t), np.sin(2 * np.pi * hz * 1.5 * t)], 1)
    pcm = np.round(pcm * 12000).astype("<i2")
    fn = f"{D}/{name}.flac"
    subprocess.run(["ffmpeg", "-v", "error", "-f", "s16le", "-ar", str(rate), "-ac", "2", "-i", "-",
                    "-frame_size", "4096", fn],
                   input=pcm.tobytes(), check=True)
    return fn, pcm

def wav(fn):
    b = open(fn, "rb").read()
    return int.from_bytes(b[24:28], "little"), np.frombuffer(b[44:], "<i2").reshape(-1, 2)

def play(case, files, *opts):
    """[(rate, samples)] of each part sb_cli wrote, and its messages."""
    out = f"{D}/{case}.wav"
    r = subprocess.run([CLI, *opts, *files, out], capture_output=True, text=True, timeout=40)
    assert r.returncode == 0, r.stderr
    parts = [wav(out)]
    while os.path.exists(f"{out}.{len(parts) + 1}.wav"):
        parts.append(wav(f"{out}.{len(parts) + 1}.wav"))
    return parts, r.stderr

def same(a, b):
    assert a.shape == b.shape, f"{len(a)} frames, not {len(b)}"
    assert (a == b).all(), f"differs, first at frame {np.argmax((a != b).any(1))}"

RATES = [44100, 48000, 88200, 96000, 176400, 192000]
T = {r: tone(f"t{r}", r, 440) for r in RATES}
U = {r: tone(f"u{r}", r, 660) for r in (44100, 96000)}
LOW = {r: tone(f"t{r}", r, 440) for r in (8000, 22050, 32000)}

def own_rate(r):
    [(rate, pcm)], _ = play(f"own{r}", [T[r][0]])
    assert rate == r, rate
    same(pcm, T[r][1])

def raised(r, want):
    [(rate, pcm)], _ = play(f"low{r}", [LOW[r][0]])
    assert rate == want, rate
    assert abs(len(pcm) - 6 * want) < 50, len(pcm)

def gapless():
    [(rate, pcm)], _ = play("gapless", [T[96000][0], U[96000][0]])
    assert rate == 96000
    same(pcm, np.concatenate([T[96000][1], U[96000][1]]))

def change(case, *opts):
    parts, _ = play(case, [T[44100][0], U[96000][0], U[44100][0]], *opts)
    assert [p[0] for p in parts] == [44100, 96000, 44100], [p[0] for p in parts]
    for (_, pcm), (_, src) in zip(parts, [T[44100], U[96000], U[44100]]):
        same(pcm, src)

def crossfade_same_rate():
    [(rate, pcm)], _ = play("xfsame", [T[96000][0], U[96000][0]], *CROSSFADE)
    assert rate == 96000
    assert abs(len(pcm) - 10 * 96000) < 2000, len(pcm) / 96000

def fixed(hz):
    [(rate, pcm)], _ = play(f"fixed{hz}", [T[44100][0], U[96000][0]], "-o", f"{FREQUENCY}={hz}")
    assert rate == hz, rate
    assert abs(len(pcm) - 12 * hz) < 100, len(pcm)

def skip():
    # A manual skip to another rate cuts at once.
    parts, _ = play("skip", [T[44100][0], U[96000][0]], "-M", "2000")
    assert [p[0] for p in parts] == [44100, 96000]
    assert 1.9 < len(parts[0][1]) / 44100 < 2.6, len(parts[0][1]) / 44100
    same(parts[1][1], U[96000][1])

def skip_while_playing_out():
    # With crossfade on, the decoder is done 3 s early and waits to change rate. A skip then drops that
    # track and goes on to the one after it.
    parts, _ = play("skipwait", [T[44100][0], T[96000][0], U[44100][0]], *CROSSFADE, "-M", "4500")
    assert [p[0] for p in parts] == [44100], [p[0] for p in parts]
    assert 10 < len(parts[0][1]) / 44100 < 11.5, len(parts[0][1]) / 44100

def seek_while_playing_out():
    # A seek stored during that wait belongs to the waiting track (the app starts the heard one again).
    parts, err = play("seekwait", [T[44100][0], U[96000][0]], *CROSSFADE, "-P", "4500:3000")
    assert [p[0] for p in parts] == [44100, 96000], [p[0] for p in parts]
    assert 2.9 < len(parts[1][1]) / 96000 < 3.2, len(parts[1][1]) / 96000

cases = [(f"own rate {r}", lambda r=r: own_rate(r)) for r in RATES]
cases += [(f"{r} raised to {w}", lambda r=r, w=w: raised(r, w)) for r, w in ((8000, 48000), (22050, 44100), (32000, 48000))]
cases += [("gapless at 96 kHz", gapless), ("rate changes", lambda: change("change")),
          ("rate changes with crossfade on", lambda: change("changexf", *CROSSFADE)),
          ("crossfade at one rate", crossfade_same_rate), ("fixed 48 kHz", lambda: fixed(48000)),
          ("fixed 192 kHz", lambda: fixed(192000)), ("skip to another rate", skip),
          ("skip while playing out", skip_while_playing_out), ("seek while playing out", seek_while_playing_out)]

def run(case):
    try:
        case[1]()
        return None
    except Exception as e:
        return f"{type(e).__name__}: {e}"

failed = 0
with ThreadPoolExecutor(min(4, os.cpu_count() or 1)) as pool:
    for (name, _), err in zip(cases, pool.map(run, cases)):
        print(f"{'FAIL' if err else 'ok  '} {name}{': ' + err if err else ''}")
        failed += err is not None
sys.exit(1 if failed else 0)
