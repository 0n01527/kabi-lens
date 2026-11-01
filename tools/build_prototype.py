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
    strings = json.loads((ROOT / "content" / "strings.json").read_text(encoding="utf-8"))
    strings.pop("_comment", None)
    html = tpl.replace("/*SIGNS_JSON*/[]", json.dumps(signs, ensure_ascii=False)).replace(
        "/*CHART_JSON*/{}", json.dumps(chart, ensure_ascii=False)).replace(
        "/*STRINGS_JSON*/{}", json.dumps(strings, ensure_ascii=False)).replace(
        "/*COURSES_JSON*/[]", json.dumps(json.loads((ROOT / "content" / "courses.json").read_text(encoding="utf-8")), ensure_ascii=False)).replace(
        "/*AGES_JSON*/[]", json.dumps(json.loads((ROOT / "content" / "age_profiles.json").read_text(encoding="utf-8")), ensure_ascii=False)).replace(
        "/*KABI_JSON*/{}", json.dumps({m: (ROOT / "design" / "kabi" / f"kkabi_{m}.svg").read_text(encoding="utf-8") for m in ("default", "reading", "happy", "confused")}, ensure_ascii=False)).replace(
        "/*KABI_SEASON_JSON*/{}", json.dumps({k: (ROOT / "design" / "kabi" / "season" / f"kkabi_season_{k}.svg").read_text(encoding="utf-8") for k in ("spring", "summer", "autumn", "winter")}, ensure_ascii=False)).replace(
        "/*SEASONS_JSON*/{}", json.dumps({k: v for k, v in json.loads((ROOT / "content" / "seasons.json").read_text(encoding="utf-8")).items() if not k.startswith("_")}, ensure_ascii=False))
    if bundle:
        def inline(m):
            p = ROOT / "assets" / m.group(1)
            data = base64.b64encode(p.read_bytes()).decode()
            return f'"image": "data:image/webp;base64,{data}"'
        html = re.sub(r'"image": "(signs/[^"]+\.webp)"', inline, html)
        html = html.replace("const IMG_DIR='../assets/'", "const IMG_DIR=''")
        # Voices downloaded once into voice_cache/ (Typecast, Gemini) -> inline them so the share copy plays them too
        for name, var, dirvar in (("typecast", "TYPECAST_VOICE", "VOICE_DIR"), ("gemini", "GEMINI_VOICE", "GEMINI_DIR")):
            man = ROOT / "voice_cache" / name / "manifest.json"
            if not man.exists():
                continue
            m = json.loads(man.read_text(encoding="utf-8"))
            files = {}
            for text, fname in m.get("files", {}).items():
                f = man.parent / fname
                if f.exists():
                    mime = "audio/wav" if fname.endswith(".wav") else "audio/mpeg"
                    files[text] = f"data:{mime};base64," + base64.b64encode(f.read_bytes()).decode()
            voice = json.dumps({"voice": m.get("voice", name), "model": m.get("model", ""), "files": files}, ensure_ascii=False)
            html = re.sub(r'<script src="\.\./voice_cache/' + name + r'/manifest\.js"[^>]*></script>',
                          lambda _: f"<script>window.{var}=" + voice + ";</script>", html)
            html = re.sub(r"const " + dirvar + r"='\.\./voice_cache/" + name + "/'", f"const {dirvar}=''", html)
            print(f"inlined {len(files)} {name} clips")
    return html


WEBAPP_HEAD = """<meta name="apple-mobile-web-app-capable" content="yes">
<meta name="mobile-web-app-capable" content="yes">
<meta name="apple-mobile-web-app-status-bar-style" content="default">
<meta name="apple-mobile-web-app-title" content="KL">
<meta name="theme-color" content="#FFFFFF">
"""

WEBAPP_CSS = """
/* v1.10.2 web app (iPhone / any phone browser): the app fills the screen — no prototype panel, no fake status bar */
body.webapp{background:#fff;overflow:hidden}
body.webapp .layout{padding:0;display:block;height:100dvh}
body.webapp .panel,body.webapp .panel-fab,body.webapp .scr-id,body.webapp .statusbar{display:none!important}
body.webapp .stage{height:100dvh;display:block}
body.webapp .phone-wrap{transform:none!important;margin:0!important;width:100%;height:100%}
body.webapp .phone{width:100%;height:100%;max-width:520px;margin:0 auto;border-radius:0;box-shadow:none}
body.webapp .tabs{padding-bottom:env(safe-area-inset-bottom);height:calc(64px + env(safe-area-inset-bottom))}
"""

WEBAPP_JS = """
/* v1.10.2 web app: keep learning on this phone (progress, settings, saved signs). Storage can be off (private mode) -> app still works. */
(function(){document.body.classList.add('webapp');const KEY='signswipe.v1';
  try{const raw=localStorage.getItem(KEY);if(raw){const o=JSON.parse(raw);const f=freshState();S=Object.assign(f,o,{settings:Object.assign(f.settings,o.settings||{}),scan:f.scan,screen:o.onboardingDone?'home':'splash'})}}catch(e){}
  const save=()=>{try{const {scan,...keep}=S;localStorage.setItem(KEY,JSON.stringify(keep))}catch(e){}};
  const r0=render;render=function(){const out=r0.apply(this,arguments);save();return out};
  addEventListener('pagehide',save);document.addEventListener('visibilitychange',()=>{if(document.hidden)save()});
  if(innerWidth>760)fit=function(){};
  render();setLang(S.settings.lang);})();
"""


def webapp(html: str, icon: str | None) -> str:
    head = WEBAPP_HEAD + (f'<link rel="apple-touch-icon" href="{icon}">\n<link rel="icon" href="{icon}">\n' if icon else "")
    html = html.replace("<title>Kabi Lens Prototype</title>", "<title>Kabi Lens</title>", 1)  # v1.13: the app's own name
    html = html.replace("<title>", head + "<title>", 1)
    html = html.replace("</style>", WEBAPP_CSS + "</style>", 1)
    i = html.rindex("</script>")
    return html[:i] + WEBAPP_JS + html[i:]


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--bundle", help="write a self-contained copy to this path")
    ap.add_argument("--webapp", action="store_true", help="with --bundle: full-screen web app for iPhone/any browser (no prototype panel)")
    ap.add_argument("--icon", help="PNG used as the home-screen icon (web app)")
    a = ap.parse_args()
    if a.bundle:
        html = build(True)
        if a.webapp:
            icon = None
            if a.icon:
                icon = "data:image/png;base64," + base64.b64encode(Path(a.icon).read_bytes()).decode()
            html = webapp(html, icon)
        Path(a.bundle).write_text(html, encoding="utf-8")
        print("bundle ->", a.bundle)
    else:
        out = ROOT / "design" / "prototype.html"
        out.write_text(build(False), encoding="utf-8")
        print("built ->", out)


if __name__ == "__main__":
    main()
