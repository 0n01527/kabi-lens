#!/usr/bin/env python3
"""Generate pronunciation audio for Sign Swipe with the Typecast API.

Voice: 필재 (Piljae), model ssfm-v30, emotion preset "normal".
Reads content/signs.json and content/hangul_chart.json and writes MP3 files to
assets/audio/ plus assets/audio/manifest.json (Korean text -> file name).

Usage:
    export TYPECAST_API_KEY=...        # never commit the key
    python tools/typecast_tts.py               # generate missing files only
    python tools/typecast_tts.py --force       # regenerate everything
    python tools/typecast_tts.py --only s15    # one sign

Docs: https://typecast.ai/docs
"""
import argparse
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
AUDIO_TEMPO = 1.0  # the app slows audio down on playback (Settings > Speech speed)

# Typecast attribution (kept in code and sent with every request).
TYPECAST_ATTRIBUTION = {"source": "api-page", "generated_by": "claude"}
USER_AGENT = "sign-swipe-tts/0.1 (source={source}; generated_by={generated_by})".format(**TYPECAST_ATTRIBUTION)

ROOT = Path(__file__).resolve().parent.parent
OUT_DIR = ROOT / "assets" / "audio"


def items():
    """Yield (file_stem, korean_text) for every clip the app needs."""
    signs = json.loads((ROOT / "content" / "signs.json").read_text(encoding="utf-8"))
    for s in signs:
        yield s["id"], s["text"]
    chart = json.loads((ROOT / "content" / "hangul_chart.json").read_text(encoding="utf-8"))
    for group, prefix in (("consonants", "c"), ("vowels", "v"), ("finals", "f")):
        for i, row in enumerate(chart[group], 1):
            yield f"jamo_{prefix}{i:02d}", row[2]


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
    for attempt in range(4):
        try:
            with urllib.request.urlopen(req, timeout=60) as r:
                return r.read()
        except urllib.error.HTTPError as e:
            if e.code == 429 and attempt < 3:
                time.sleep(2 ** attempt * 2)
                continue
            raise RuntimeError(f"Typecast {e.code}: {e.read().decode('utf-8', 'replace')[:300]}") from None
    raise RuntimeError("Typecast: too many retries")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--force", action="store_true", help="regenerate existing files")
    ap.add_argument("--only", help="generate a single file stem, e.g. s15")
    args = ap.parse_args()

    key = os.environ.get("TYPECAST_API_KEY")
    if not key:
        sys.exit("Set TYPECAST_API_KEY first (do not commit it).")

    OUT_DIR.mkdir(parents=True, exist_ok=True)
    manifest = {}
    for stem, text in items():
        fname = f"{stem}.mp3"
        manifest[text] = fname
        if args.only and stem != args.only:
            continue
        path = OUT_DIR / fname
        if path.exists() and not args.force:
            continue
        audio = synthesize(text, key)
        path.write_bytes(audio)
        print(f"{fname:16} {text}  ({len(audio)//1024} KB)")
        time.sleep(0.3)

    meta = {
        "voice": VOICE_NAME,
        "voice_id": VOICE_ID,
        "model": MODEL,
        "emotion_preset": EMOTION_PRESET,
        "generated_with": "Typecast API (https://typecast.ai)",
        "attribution": TYPECAST_ATTRIBUTION,
        "files": manifest,
    }
    (OUT_DIR / "manifest.json").write_text(json.dumps(meta, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"manifest: {len(manifest)} entries")


if __name__ == "__main__":
    main()
