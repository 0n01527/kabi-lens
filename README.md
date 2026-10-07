# Sign Swipe (간판 스와이프)

한국을 방문했거나 방문할 외국인이 **실제 한국 간판을 읽으며** 한국어 읽기에 익숙해지도록 돕는 모바일 앱입니다.
간판 카드를 보고 읽을 수 있으면 오른쪽, 모르겠으면 왼쪽으로 스와이프합니다.

- 대상: 한글 자모는 대략 아는(천천히 읽을 수 있는) 외국인
- 플랫폼: Flutter (Android / iOS)
- 문서: [PRD + SRS](docs/PRD_SRS.md)
- 디자인: [인터랙티브 프로토타입](design/prototype.html) — 브라우저로 열면 모든 화면을 직접 눌러 볼 수 있습니다. Duolingo·Tinder·Drops의 검증된 UX 패턴을 참고했습니다.
- 간판 사진: 실제 한국 거리 사진 17장(CC0 / CC BY / CC BY-SA, `assets/signs/`). 출처는 `content/signs.json`의 `image_credit`과 앱 Credits 화면에 있습니다.
- 발음 음성: 앱은 기기 TTS(ko-KR)를 사용합니다. Typecast 음성(성우 필재)은 라이선스 확인 전까지 앱에 넣지 않고, 개발자 PC의 `voice_cache/`에만 한 번 내려받아 둡니다.

## Typecast 음성 내려받기 (선택, 앱에는 포함하지 않음)

한 번 내려받은 음성은 해시 기준으로 캐시되어, 다시 실행해도 API를 호출하지 않습니다(크레딧 0).

```bash
python tools/typecast_tts.py --dry-run   # 받을 개수와 예상 크레딧만 확인 (API 호출 없음)
set TYPECAST_API_KEY=발급받은_키           # Windows (cmd). 키는 절대 커밋하지 마세요
python tools/typecast_tts.py             # 없는 파일만 내려받기 → voice_cache/typecast/
```

- 무료 플랜 음성은 **비상업적 용도만** 가능하고 **"Typecast로 제작" 출처 표기가 필요**합니다.
- `voice_cache/`는 `.gitignore`에 있어 저장소와 앱에 들어가지 않습니다.

## 프로토타입 빌드

```bash
python tools/build_prototype.py                       # content/*.json → design/prototype.html
python tools/build_prototype.py --bundle share.html   # 사진까지 한 파일에 넣은 공유용 사본
```

디자인을 고칠 때는 `design/prototype.template.html`을 수정한 뒤 빌드하세요.
