#!/usr/bin/env python3
"""Download pronunciation audio from Typecast ONCE and reuse it (no real-time API calls).

Voice: 필재 (Piljae), model ssfm-v30, emotion preset "normal".

How it saves credits
  * Every clip is cached by a hash of (voice, model, emotion, tempo, text).
    If the file already exists, no API call is made — re-running costs 0 credits.
  * Identical texts are generated only once.
  * --dry-run shows how many characters (= credits, 1 credit per character) a run would use.
  * --max-chars stops before going over a budget (default 2000 per run).

Where files go
  voice_cache/typecast/  (git-ignored, never pushed).
  This project is for PERSONAL, NON-COMMERCIAL learning, which the Typecast free plan allows
  as long as the audio is credited ("Voice: Typecast"). The personal build of the app/prototype
  plays these cached files; nothing is published or sold. Re-check the licence before any public release.

Usage
    set TYPECAST_API_KEY=...                  (Windows)   /  export TYPECAST_API_KEY=...  (macOS/Linux)
    python tools/typecast_tts.py --dry-run    # cost check, no API call
    python tools/typecast_tts.py              # download only what is missing
    python tools/typecast_tts.py --only 약국   # one text

Docs: https://typecast.ai/docs
"""
import argparse
import hashlib
import json
import os
import sys
import time
import urllib.error
import urllib.request
from pathlib import Path

# --- Typecast settings -------------------------------------------------------
API_BASE = "https://api.typecast.ai"
VOICE_ID = "tc_68257f68bc6e3c161ab5078d"  # 필재 (Piljae), male, ssfm-v30
VOICE_NAME = "필재 (Piljae)"
MODEL = "ssfm-v30"
LANGUAGE = "kor"
EMOTION_PRESET = "normal"
AUDIO_TEMPO = 1.0  # playback speed is changed in the player, so one file serves every speed

# Typecast attribution (kept in code and sent with every request).
TYPECAST_ATTRIBUTION = {"source": "api-page", "generated_by": "claude"}
USER_AGENT = "sign-swipe-tts/0.2 (source={source}; generated_by={generated_by})".format(**TYPECAST_ATTRIBUTION)

ROOT = Path(__file__).resolve().parent.parent
OUT_DIR = ROOT / "voice_cache" / "typecast"
MANIFEST = OUT_DIR / "manifest.json"


def texts():
    """Unique Korean texts the app may pronounce (signs + Hangul chart)."""
    seen = []
    signs = json.loads((ROOT / "content" / "signs.json").read_text(encoding="utf-8"))
    chart = json.loads((ROOT / "content" / "hangul_chart.json").read_text(encoding="utf-8"))
    for t in [s["text"] for s in signs] + [r["say"] for g in ("consonants", "vowels", "finals") for r in chart[g]]:
        if t not in seen:
            seen.append(t)
    return seen


def cache_key(text: str) -> str:
    raw = "|".join([VOICE_ID, MODEL, EMOTION_PRESET, str(AUDIO_TEMPO), text])
    return hashlib.sha1(raw.encode("utf-8")).hexdigest()[:16]


def synthesize(text: str, key: str) -> bytes:
    body = {
        "voice_id": VOICE_ID,
        "text": text,
        "model": MODEL,
        "language": LANGUAGE,
        "prompt": {"emotion_type": "preset", "emotion_preset": EMOTION_PRESET, "emotion_intensity": 1.0},
        "output": {"audio_format": "mp3", "audio_tempo": AUDIO_TEMPO, "target_lufs": -16},
    }
    req = urllib.request.Request(
        f"{API_BASE}/v1/text-to-speech",
        data=json.dumps(body).encode("utf-8"),
        headers={"X-API-KEY": key, "Content-Type": "application/json", "User-Agent": USER_AGENT},
        method="POST",
    )
    try:
        with urllib.request.urlopen(req, timeout=60) as r:
            return r.read()
    except urllib.error.HTTPError as e:
        # No automatic retries: a failed call should never silently burn more credits.
        raise RuntimeError(f"Typecast {e.code}: {e.read().decode('utf-8', 'replace')[:300]}") from None


def write_manifest(manifest):
    # v1.7.1: same integrity list as the Gemini voice, so the app's SHA-256 check (NFR-10) covers Typecast too.
    manifest["sha256"] = {f: hashlib.sha256((OUT_DIR / f).read_bytes()).hexdigest()
                          for f in manifest.get("files", {}).values() if (OUT_DIR / f).exists()}
    MANIFEST.write_text(json.dumps(manifest, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    # manifest.js lets the HTML prototype find the cached files even when opened from file://
    (OUT_DIR / "manifest.js").write_text(
        "window.TYPECAST_VOICE=" + json.dumps({"voice": VOICE_NAME, "files": manifest.get("files", {})}, ensure_ascii=False) + ";\n",
        encoding="utf-8")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--dry-run", action="store_true", help="only report what would be downloaded")
    ap.add_argument("--only", help="a single Korean text, e.g. 약국")
    ap.add_argument("--max-chars", type=int, default=2000, help="credit budget for this run (1 credit = 1 char)")
    args = ap.parse_args()

    OUT_DIR.mkdir(parents=True, exist_ok=True)
    manifest = json.loads(MANIFEST.read_text(encoding="utf-8")) if MANIFEST.exists() else {"files": {}}
    files = manifest.get("files", {})

    todo = []
    for t in texts():
        if args.only and t != args.only:
            continue
        fname = f"{cache_key(t)}.mp3"
        files[t] = fname
        if not (OUT_DIR / fname).exists():
            todo.append((t, fname))

    chars = sum(len(t) for t, _ in todo)
    if not todo and files:
        write_manifest({**manifest, "files": files})  # keep manifest.js in sync, no API call
    print(f"cached: {len(files) - len(todo)}  to download: {len(todo)}  (~{chars} credits)")
    if args.dry_run or not todo:
        return
    if chars > args.max_chars:
        sys.exit(f"Stopped: {chars} chars is over --max-chars {args.max_chars}.")

    key = os.environ.get("TYPECAST_API_KEY")
    if not key:
        sys.exit("Set TYPECAST_API_KEY first (never commit it).")

    meta = {
        "voice": "필재", "voice_name": VOICE_NAME, "voice_id": VOICE_ID, "model": MODEL, "emotion_preset": EMOTION_PRESET,
        "generated_with": "Typecast API (https://typecast.ai)", "attribution": TYPECAST_ATTRIBUTION,
        "licence_note": "Personal, non-commercial learning use (Typecast free plan). Credit: Voice by Typecast (필재).",
    }
    done = {t: f for t, f in files.items() if (OUT_DIR / f).exists()}
    try:
        for t, fname in todo:
            audio = synthesize(t, key)
            (OUT_DIR / fname).write_bytes(audio)
            done[t] = fname
            print(f"  {fname}  {t}  ({len(audio)//1024} KB)")
            time.sleep(0.5)
    finally:
        # v1.7.1: keep what was downloaded even if the API stops half-way (e.g. 403), so a re-run costs only the rest.
        # Only files that really exist go into the manifest; the app never sees a name without a clip.
        manifest.update({**meta, "files": done})
        write_manifest(manifest)
        print(f"manifest updated: {len(done)} clips")


if __name__ == "__main__":
    main()
