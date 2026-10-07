#!/usr/bin/env python3
"""Build design/prototype.html from design/prototype.template.html + content/*.json.

    python tools/build_prototype.py                    # design/prototype.html (loads ../assets/)
    python tools/build_prototype.py --bundle out.html  # single self-contained file (images inlined)
"""
import argparse
import base64
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent


def build(bundle: bool) -> str:
    tpl = (ROOT / "design" / "prototype.template.html").read_text(encoding="utf-8")
    signs = json.loads((ROOT / "content" / "signs.json").read_text(encoding="utf-8"))
    chart = json.loads((ROOT / "content" / "hangul_chart.json").read_text(encoding="utf-8"))
    html = tpl.replace("/*SIGNS_JSON*/[]", json.dumps(signs, ensure_ascii=False)).replace(
        "/*CHART_JSON*/{}", json.dumps(chart, ensure_ascii=False))
    if bundle:
        def inline(m):
            p = ROOT / "assets" / m.group(1)
            data = base64.b64encode(p.read_bytes()).decode()
            return f'"image": "data:image/webp;base64,{data}"'
        html = re.sub(r'"image": "(signs/[^"]+\.webp)"', inline, html)
        html = html.replace("const IMG_DIR='../assets/'", "const IMG_DIR=''")
    return html


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--bundle", help="write a self-contained copy to this path")
    a = ap.parse_args()
    if a.bundle:
        Path(a.bundle).write_text(build(True), encoding="utf-8")
        print("bundle ->", a.bundle)
    else:
        out = ROOT / "design" / "prototype.html"
        out.write_text(build(False), encoding="utf-8")
        print("built ->", out)


if __name__ == "__main__":
    main()
