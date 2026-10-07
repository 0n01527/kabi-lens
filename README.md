# Sign Swipe (간판 스와이프)

한국을 방문했거나 방문할 외국인이 **실제 한국 간판을 읽으며** 한국어 읽기에 익숙해지도록 돕는 모바일 앱입니다.
간판 카드를 보고 읽을 수 있으면 오른쪽, 모르겠으면 왼쪽으로 스와이프합니다.

- 대상: 한글 자모는 대략 아는(천천히 읽을 수 있는) 외국인
- 플랫폼: Flutter (Android / iOS)
- 문서: [PRD + SRS](docs/PRD_SRS.md)
- 디자인: [인터랙티브 프로토타입](design/prototype.html) — 브라우저로 열면 모든 화면을 직접 눌러 볼 수 있습니다. 간판 이미지는 프로토타입용 SVG 일러스트이며 실제 사진으로 교체 예정입니다.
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
