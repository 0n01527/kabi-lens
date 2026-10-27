#!/usr/bin/env python3
"""Download pronunciation audio from Google Gemini TTS ONCE and reuse it (no streaming at runtime).

Model: Gemini Flash TTS (default gemini-3.1-flash-tts-preview), prebuilt voice "Kore".

Saving requests: up to --batch words (default 10) are read in ONE request, separated by pauses,
and the audio is cut at the silences into one clip per word. 67 clips = 7 requests.
(The free tier allows only about 10 TTS requests per model per day.)

Same rules as tools/typecast_tts.py:
  * Every clip is cached by a hash of (model, voice, text). Existing files are never requested again.
  * --dry-run lists what is missing without calling the API.
  * Only rate-limit errors (429, which cost nothing) are retried after a pause; other errors stop the run.
  * Requests are paced (~8 per minute) to stay under free-tier rate limits.

Output: voice_cache/gemini/*.mp3 (or .wav when ffmpeg is not installed) + manifest.json / manifest.js
(git-ignored). The prototype plays these files when the "Gemini" voice is selected.

Usage
    set GEMINI_API_KEY=...            (Windows)  /  export GEMINI_API_KEY=...  (macOS/Linux)
    python tools/gemini_tts.py --dry-run
    python tools/gemini_tts.py
"""
import argparse
import base64
import hashlib
import json
import os
import shutil
import subprocess
import sys
import time
import urllib.error
import urllib.request
from pathlib import Path

API = "https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent"
MODEL = "gemini-3.1-flash-tts-preview"  # override with --model (e.g. gemini-3.8-flash-tts)
VOICE = "Kore"
SAMPLE_RATE = 24000  # Gemini TTS returns 24 kHz, 16-bit, mono

ROOT = Path(__file__).resolve().parent.parent
OUT_DIR = ROOT / "voice_cache" / "gemini"
MANIFEST = OUT_DIR / "manifest.json"


def texts():
    seen = []
    signs = json.loads((ROOT / "content" / "signs.json").read_text(encoding="utf-8"))
    chart = json.loads((ROOT / "content" / "hangul_chart.json").read_text(encoding="utf-8"))
    for t in [s["text"] for s in signs] + [r["say"] for g in ("consonants", "vowels", "finals") for r in chart[g]]:
        if t not in seen:
            seen.append(t)
    return seen


def cache_key(text):
    return hashlib.sha1("|".join([MODEL, VOICE, text]).encode("utf-8")).hexdigest()[:16]


def synthesize(words, key):
    # Plain text only (an instruction sentence would be read aloud too); one word per line -> clear pauses.
    body = {
        "contents": [{"parts": [{"text": "\n".join(w + "." for w in words)}]}],
        "generationConfig": {
            "responseModalities": ["AUDIO"],
            "speechConfig": {"voiceConfig": {"prebuiltVoiceConfig": {"voiceName": VOICE}}},
        },
    }
    req = urllib.request.Request(API.format(model=MODEL), data=json.dumps(body).encode("utf-8"),
                                 headers={"x-goog-api-key": key, "Content-Type": "application/json"}, method="POST")
    for attempt in range(6):
        try:
            with urllib.request.urlopen(req, timeout=90) as r:
                d = json.load(r)
            break
        except urllib.error.HTTPError as e:
            if e.code == 429 and attempt < 5:
                print("    rate limited, waiting 40 s ...", flush=True)
                time.sleep(40)
                continue
            raise RuntimeError(f"Gemini {e.code}: {e.read().decode('utf-8', 'replace')[:300]}") from None
    part = d["candidates"][0]["content"]["parts"][0]["inlineData"]
    return base64.b64decode(part["data"])


def to_pcm(raw):
    if raw[:4] == b"RIFF":
        i = raw.find(b"data")
        return raw[i + 8:]
    return raw


def speech_spans(pcm):
    """[(start, end)] seconds of speech, found from silences longer than 0.25 s."""
    r = subprocess.run(["ffmpeg", "-nostats", "-f", "s16le", "-ar", str(SAMPLE_RATE), "-ac", "1", "-i", "pipe:0",
                        "-af", "silencedetect=noise=-40dB:d=0.25", "-f", "null", "-"], input=pcm, capture_output=True)
    import re
    total = len(pcm) / 2 / SAMPLE_RATE
    starts = [float(x) for x in re.findall(r"silence_start: ([0-9.]+)", r.stderr.decode())]
    ends = [float(x) for x in re.findall(r"silence_end: ([0-9.]+)", r.stderr.decode())]
    sil = list(zip(starts, ends + [total] * (len(starts) - len(ends))))
    spans, t = [], 0.0
    for a, b in sil:
        if a - t > 0.12:
            spans.append((t, a))
        t = b
    if total - t > 0.12:
        spans.append((t, total))
    return spans


def save_audio(raw, stem):
    """Gemini returns 24 kHz 16-bit mono audio. Save as mp3 when ffmpeg exists, else wav."""
    if raw[:4] != b"RIFF":  # raw PCM -> add a WAV header
        import struct
        n = len(raw)
        raw = b"RIFF" + struct.pack("<I", 36 + n) + b"WAVEfmt " + struct.pack("<IHHIIHH", 16, 1, 1, SAMPLE_RATE, SAMPLE_RATE * 2, 2, 16) + b"data" + struct.pack("<I", n) + raw
    wav = OUT_DIR / f"{stem}.wav"
    wav.write_bytes(raw)
    if shutil.which("ffmpeg"):
        mp3 = OUT_DIR / f"{stem}.mp3"
        # trim leading/trailing silence, normalise loudness, 64 kbps mono mp3
        subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", str(wav), "-af",
                        "silenceremove=start_periods=1:start_threshold=-45dB,areverse,silenceremove=start_periods=1:start_threshold=-45dB,areverse,adelay=60,apad=pad_dur=0.12,loudnorm=I=-16:TP=-1.5",
                        "-ac", "1", "-b:a", "64k", str(mp3)], check=True)
        wav.unlink()
        return mp3.name
    return wav.name


def write_manifest(m):
    # Security: record each clip's SHA-256 so the app refuses a truncated or swapped file (e.g. a download
    # cut off on a slow network) and falls back to the phone's TTS instead of playing it.
    import hashlib
    m["sha256"] = {f: hashlib.sha256((OUT_DIR / f).read_bytes()).hexdigest()
                   for f in sorted(set(m.get("files", {}).values())) if (OUT_DIR / f).exists()}
    MANIFEST.write_text(json.dumps(m, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    (OUT_DIR / "manifest.js").write_text(
        "window.GEMINI_VOICE=" + json.dumps({"voice": VOICE, "model": MODEL, "files": m.get("files", {})}, ensure_ascii=False) + ";\n",
        encoding="utf-8")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--dry-run", action="store_true")
    ap.add_argument("--only")
    ap.add_argument("--batch", type=int, default=10, help="words per request (1 = one request per word)")
    ap.add_argument("--model", default=None, help="Gemini TTS model id")
    a = ap.parse_args()
    global MODEL
    if a.model:
        MODEL = a.model
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    m = json.loads(MANIFEST.read_text(encoding="utf-8")) if MANIFEST.exists() else {"files": {}}
    files = m.get("files", {})
    todo = []
    for t in texts():
        if a.only and t != a.only:
            continue
        stem = cache_key(t)
        have = files.get(t)
        if have and (OUT_DIR / have).exists() and have.startswith(stem):
            continue
        found = [p for p in (OUT_DIR / f"{stem}.mp3", OUT_DIR / f"{stem}.wav") if p.exists()]
        if found:  # downloaded earlier but manifest not yet written
            files[t] = found[0].name
            continue
        todo.append((t, stem))
    print(f"model: {MODEL}  cached: {len(texts()) - len(todo)}  to download: {len(todo)}  (~{-(-len(todo) // max(1, a.batch))} requests)")
    m["files"] = files
    if files and not a.dry_run:
        write_manifest(m)
    if a.dry_run or not todo:
        return
    key = os.environ.get("GEMINI_API_KEY")
    if not key:
        sys.exit("Set GEMINI_API_KEY first (never commit it).")
    if not shutil.which("ffmpeg"):
        a.batch = 1  # cutting needs ffmpeg; fall back to one request per word
    queue = [todo[i:i + a.batch] for i in range(0, len(todo), a.batch)]
    while queue:
        group = queue.pop(0)
        raw = synthesize([t for t, _ in group], key)
        if len(group) == 1:
            files[group[0][0]] = save_audio(raw, group[0][1])
        else:
            pcm = to_pcm(raw)
            spans = speech_spans(pcm)
            if len(spans) != len(group):  # could not cut cleanly -> split the group and try again
                print(f"    {len(spans)} pieces for {len(group)} words, retrying in halves", flush=True)
                h = len(group) // 2
                queue[:0] = [group[:h], group[h:]]
                time.sleep(7)
                continue
            for (t, stem), (st, en) in zip(group, spans):
                a0 = max(0, int((st - 0.06) * SAMPLE_RATE)) * 2
                a1 = min(len(pcm), int((en + 0.15) * SAMPLE_RATE) * 2)
                files[t] = save_audio(pcm[a0:a1], stem)
        for t, _ in group:
            print(f"  {files[t]}  {t}", flush=True)
        m["files"] = files
        write_manifest(m)  # save progress after every request
        time.sleep(7)
    m.update({"voice": VOICE, "model": MODEL, "generated_with": "Google Gemini API TTS", "files": files})
    write_manifest(m)
    print("manifest updated")


if __name__ == "__main__":
    main()
