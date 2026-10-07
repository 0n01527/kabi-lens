# Sign Swipe (간판 스와이프)

한국을 방문했거나 방문할 외국인이 **실제 한국 간판을 읽으며** 한국어 읽기에 익숙해지도록 돕는 모바일 앱입니다.
간판 카드를 보고 읽을 수 있으면 오른쪽, 모르겠으면 왼쪽으로 스와이프합니다.

- 대상: 한글 자모는 대략 아는(천천히 읽을 수 있는) 외국인
- 플랫폼: Flutter (Android / iOS)
- 문서: [PRD + SRS](docs/PRD_SRS.md)
- 디자인: [인터랙티브 프로토타입](design/prototype.html) — 브라우저로 열면 모든 화면을 직접 눌러 볼 수 있습니다. Duolingo·Tinder·Drops의 검증된 UX 패턴을 참고했습니다.
- 간판 사진: 실제 한국 거리 사진 17장(CC0 / CC BY / CC BY-SA, `assets/signs/`). 출처는 `content/signs.json`의 `image_credit`과 앱 Credits 화면에 있습니다.
- 발음 음성: [Typecast](https://typecast.ai) 성우 **필재**(ssfm-v30)로 미리 생성한 MP3 — `assets/audio/`

## 발음 음성 만들기

```bash
# API 키는 절대 커밋하지 마세요 (.env는 .gitignore에 포함)
set TYPECAST_API_KEY=발급받은_키        # Windows (cmd)
export TYPECAST_API_KEY=발급받은_키     # macOS / Linux
python tools/typecast_tts.py            # 없는 파일만 생성
python tools/typecast_tts.py --force    # 전부 다시 생성
```

`content/signs.json`(간판 30개)과 `content/hangul_chart.json`(자모 47개)을 읽어 `assets/audio/`에 MP3와 `manifest.json`을 만듭니다.

## 프로토타입 빌드

```bash
python tools/build_prototype.py                       # content/*.json → design/prototype.html
python tools/build_prototype.py --bundle share.html   # 사진까지 한 파일에 넣은 공유용 사본
```

디자인을 고칠 때는 `design/prototype.template.html`을 수정한 뒤 빌드하세요.
