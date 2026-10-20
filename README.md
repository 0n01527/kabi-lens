# Sign Swipe (간판 스와이프)

한국을 방문했거나 방문할 외국인이 **실제 한국 간판을 읽으며** 한국어 읽기에 익숙해지도록 돕는 모바일 앱입니다.
간판 카드를 보고 읽을 수 있으면 오른쪽, 모르겠으면 왼쪽으로 스와이프합니다.

- 대상: 한글 자모는 대략 아는(천천히 읽을 수 있는) 외국인
- 플랫폼: Android 네이티브 (Kotlin, Jetpack Compose)
- 지원 언어: 영어, 일본어 (UI 문구는 `content/strings.json`, 간판 설명은 `content/signs.json`의 `l10n`)
- 문서: [PRD + SRS v1.0](docs/PRD_SRS.md) · [구현 설계서](docs/DESIGN.md) · [구현 계획서](docs/IMPLEMENTATION_PLAN.md)
- 디자인: [인터랙티브 프로토타입 v1.0](design/prototype.html) — 앱은 이 HTML대로 만든다. — 브라우저로 열면 모든 화면을 직접 눌러 볼 수 있습니다. Duolingo·Tinder·Drops의 검증된 UX 패턴을 참고했습니다.
- 간판 사진: 외국인이 많이 찾는 장소 20곳(명동역, 광장시장, 경복궁, 찜질방, 포장마차 등)의 거리 장면. 프로토타입용 AI 생성 이미지에 정확한 한글 간판 글자를 합성했습니다(`assets/signs/`).
- 발음 음성: Typecast 성우 **필재** 음성을 개발자 PC에 **한 번만 내려받아** 재사용합니다(개인 학습용·비상업). 받아 둔 음성이 없으면 기기 TTS로 읽습니다.

## Typecast 음성 내려받기 (한 번만)

한 번 내려받은 음성은 해시 기준으로 캐시되어, 다시 실행해도 API를 호출하지 않습니다(크레딧 0).

Windows에서는 `tools\download_voices.bat`을 더블클릭하고 API 키를 붙여넣으면 됩니다(키는 저장되지 않음).

```bash
python tools/typecast_tts.py --dry-run   # 받을 개수와 예상 크레딧만 확인 (API 호출 없음)
set TYPECAST_API_KEY=발급받은_키           # Windows (cmd). 키는 절대 커밋하지 마세요
python tools/typecast_tts.py             # 없는 파일만 내려받기 → voice_cache/typecast/
```

- 이 프로젝트는 **개인 학습용(비상업)** 입니다. Typecast 무료 플랜은 이 경우 출처 표기("Voice: Typecast")를 조건으로 사용을 허용합니다. 판매·공개 배포를 하게 되면 라이선스를 다시 확인하세요.
- `voice_cache/`는 `.gitignore`에 있어 GitHub에 올라가지 않습니다. 프로토타입은 `voice_cache/typecast/manifest.js`가 있으면 그 음성을 재생합니다.

## Gemini 음성 (선택)

Gemini Flash TTS(Kore 목소리)로도 같은 단어를 **한 번만** 내려받아 `voice_cache/gemini/`에 둡니다. 앱의 음성 스위치에서 Typecast / Gemini / Phone을 고를 수 있습니다.

```bash
set GEMINI_API_KEY=발급받은_키                  # 절대 커밋하지 마세요
python tools/gemini_tts.py --dry-run           # 요청 수만 확인
python tools/gemini_tts.py                     # 10단어씩 한 요청으로 읽힌 뒤 무음 구간에서 잘라 저장 (67개 = 7회 요청)
```

무료 등급은 모델별로 하루 약 10회 요청 제한이 있어 묶어서 요청합니다.

## 프로토타입 빌드

```bash
python tools/build_prototype.py                       # content/*.json → design/prototype.html
python tools/build_prototype.py --bundle share.html   # 사진까지 한 파일에 넣은 공유용 사본
```

디자인을 고칠 때는 `design/prototype.template.html`을 수정한 뒤 빌드하세요.
