#!/usr/bin/env python3
"""v1.12: build the Traditional Chinese (Taiwan) texts from the Simplified Chinese ones.

    pip install opencc-python-reimplemented
    python tools/gen_zh_tw.py

OpenCC "s2twp" converts characters AND common Taiwan phrasing (計程車, 手機, 網咖 ...). TW_PHRASES then fixes the
words a Taiwanese reader would still find mainland-sounding (便利店 → 便利商店, 公交 → 公車, 充值 → 儲值 ...), and
quotation marks become 「」 as in Taiwan. The Simplified text stays the single source: edit zh, then re-run this.

Writes the "zh-TW" entries of content/strings.json (text-level, so the file keeps its formatting), the l10n
"zh-TW" blocks of signs.json and courses.json, and the "zh-TW" readings of hangul_chart.json.
Keys listed in OWN are written by hand and never overwritten.
"""
import json
import re
from pathlib import Path

from opencc import OpenCC

ROOT = Path(__file__).resolve().parent.parent
CC = OpenCC("s2twp")
TW = "zh-TW"
TW_PHRASES = [
    ("便利店", "便利商店"), ("公交車站", "公車站"), ("公交車", "公車"), ("公交", "公車"), ("充值", "儲值"), ("換乘", "轉乘"),
    ("電子屏", "電子看板"), ("網上時裝平臺", "網路服飾平台"), ("網上", "網路上"), ("收銀臺", "結帳櫃檯"), ("寄存", "寄放"),
    ("網紅", "網美"), ("外賣", "外送"), ("土豆", "馬鈴薯"), ("紫菜包飯", "韓式飯捲"), ("創可貼", "OK繃"), ("平臺", "平台"),
    # QA Q-09 (device check): mainland words that only changed script
    ("年齡段", "年齡層"), ("高亮", "標示"), ("羅馬音", "羅馬拼音"), ("教程", "教學"), ("重置", "重設"), ("應用裡", "App 裡"), ("應用語言", "App 語言"),
    ("炒碼面", "炒碼麵"), ("藥店", "藥局"), ("大巴", "巴士"), ("和應用圖示", "和 App 圖示"), ("應用圖示", "App 圖示"), ("“", "「"), ("”", "」"), ("‘", "『"), ("’", "』"),
]
# strings written by hand for zh-TW (names of the languages and themes)
OWN = {"lang.zh": "简体中文", "lang.zhTW": "繁體中文", "theme.jade": "翡翠綠"}  # QA Q-08: language names stay in their own script


def tw(text: str) -> str:
    out = CC.convert(text)
    for a, b in TW_PHRASES:
        out = out.replace(a, b)
    # an apostrophe inside a Latin name (Paik’s) is not a quotation mark
    return re.sub(r"(?<=[A-Za-z])』(?=[A-Za-z])", "’", out)


def conv(v):
    return tw(v) if isinstance(v, str) else {k: tw(x) for k, x in v.items()}


def strings():
    p = ROOT / "content" / "strings.json"
    raw = p.read_text(encoding="utf-8")
    data = json.loads(raw)
    zh = data["zh"]
    lines = [f'    {json.dumps(k, ensure_ascii=False)}: {json.dumps(OWN.get(k, conv(v)), ensure_ascii=False)}' for k, v in zh.items()]
    block = '  "zh-TW": {\n' + ",\n".join(lines) + "\n  }"
    start = raw.find('\n  "zh-TW": {')
    if start >= 0:
        # replace the block in place, so language blocks after it (e.g. the developer "ko") are kept
        end = raw.index("\n  }", start) + len("\n  }")
        raw = raw[:start + 1] + block + raw[end:]
    else:
        raw = raw.rstrip()
        assert raw.endswith("}")
        raw = raw[:-1].rstrip() + ",\n" + block + "\n}\n"
    json.loads(raw)
    p.write_text(raw, encoding="utf-8")


def l10n_file(name: str, indent: int):
    p = ROOT / "content" / name
    data = json.loads(p.read_text(encoding="utf-8"))
    for item in data:
        z = item["l10n"].get("zh")
        if z:
            item["l10n"][TW] = {k: (v if k == "reading" else tw(v)) for k, v in z.items()}
    p.write_text(json.dumps(data, ensure_ascii=False, indent=indent) + "\n", encoding="utf-8")


def chart():
    p = ROOT / "content" / "hangul_chart.json"
    data = json.loads(p.read_text(encoding="utf-8"))
    for key in ("consonants", "vowels"):
        for c in data[key]:
            if "zh" in c["reading"]:
                c["reading"][TW] = c["reading"]["zh"]  # romanization, same as Simplified Chinese
    p.write_text(json.dumps(data, ensure_ascii=False, indent=1), encoding="utf-8")


if __name__ == "__main__":
    strings()
    l10n_file("signs.json", 2)
    l10n_file("courses.json", 2)
    chart()
    print("zh-TW written")
