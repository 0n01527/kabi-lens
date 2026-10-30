# Sign Swipe (간판 스와이프)

한국을 방문했거나 방문할 외국인이 **실제 한국 간판을 읽으며** 한국어 읽기에 익숙해지도록 돕는 Android 앱이에요.
- 간판 카드를 보고 읽을 수 있으면 오른쪽, 모르겠으면 왼쪽으로 스와이프해요.
- 모르는 간판은 음절 분해·발음·뜻과 함께 바로 배우고, 나중에 다시 나와요(Leitner 복습).

| 항목 | 내용 |
|---|---|
| 버전 | 1.11.0 (versionCode 17) |
| 플랫폼 | Android 8.0(API 26) ~ 15(API 35), Kotlin + Jetpack Compose, 학습은 오프라인(카메라는 간판 읽기용, 인터넷은 선택 기능 "Ask AI"만 HTTPS로) |
| 구조 | 경량 헥사고날: `:core`(순수 Kotlin 도메인·포트·유스케이스) / `:app`(어댑터·UI·DI) |
| 언어 | 영어, 일본어, 중국어(간체, v1.4). 언어마다 테마 색(v1.6: 서울 하늘·사쿠라·등롱 빨강). UI 문구는 `content/strings.json` 한 곳, 간판 설명은 `content/signs.json`의 `l10n` |
| 테스트 | JUnit + Robolectric + Compose UI Test, 563개. 커버리지(v1.0 측정): core 줄 96.9%, app 줄 94.0% |

## 문서

- [PRD + SRS v1.11](docs/PRD_SRS.md)
- [기능 명세서(디자이너용)](docs/FUNCTIONAL_SPEC.md)
- [구현 설계서](docs/DESIGN.md)
- [v2 디자인 명세 (Instagram·KakaoTalk·Woori 참고, v1.8부터 앱에 적용)](docs/REDESIGN_V2.md)
- [구현 계획서(30 Phase)](docs/IMPLEMENTATION_PLAN.md)
- [Phase별·버전별 코드 리뷰 기록](docs/CODE_REVIEW_LOG.md)
- [요구사항 추적 매트릭스](docs/TRACEABILITY.md)
- [HTML 대조 체크리스트](docs/HTML_PARITY.md)
- 디자인 기준: [인터랙티브 프로토타입](design/prototype.html)(v1.10 기능·v1.8 디자인 반영, 카메라·AI는 표본으로 흉내. v1.11 전문가 검토 반영은 안드로이드 앱 먼저 — [차이 목록](docs/HTML_PARITY.md)). 시각 디자인 기준은 [REDESIGN_V2](docs/REDESIGN_V2.md)예요.

## 아이폰·브라우저용 웹앱 (v1.10.2)

안드로이드 앱과 같은 학습 기능을 Safari·Chrome에서 쓰는 웹앱이에요. 아이폰에서는 링크를 열고 **공유 › 홈 화면에 추가**를 누르면 앱처럼 전체 화면으로 열려요. 학습 기록은 그 기기에 저장돼요.

```bash
python tools/build_prototype.py --bundle signswipe_webapp.html --webapp --icon <180px PNG>
```

- 들어가는 것: 간판 181장 학습, 음절 분해, Gemini 음성, TOP 10 코스, 연령대 추천, 저장함, 진도, 3개 언어와 테마
- 다른 점: 브라우저에서는 폰 OCR을 돌릴 수 없어 카메라 읽기·AI는 예시 사진으로 체험해요.

## 실행하기 (Android Studio)

Android Studio 하나면 돼요. SDK, 에뮬레이터, JDK가 모두 들어 있어요.

1. 이 폴더를 **Open** → Gradle Sync. 필요한 SDK(API 35)는 자동으로 받아요.
2. 기기를 고르고 **Run 'app'**을 눌러요.
   - **에뮬레이터:** Device Manager → Create Virtual Device → Pixel 7, API 34/35(x86_64, Google APIs)
   - **실제 휴대폰:** 개발자 옵션 → USB 디버깅 ON → USB 연결 → "허용"
     - 무선으로 연결하려면 Device Manager → Pair Devices Using Wi‑Fi를 써요.
3. debug 빌드에서는 설정의 **Version을 길게 누르면** 개발 메뉴가 열려요(다음 날로 이동, 샘플 진도). release 빌드에는 들어 있지 않아요.

## 명령줄

```bash
./gradlew :core:test :app:testDebugUnitTest   # 모든 테스트
./gradlew :app:testDebugUnitTest --tests '*Shots*'   # 화면 캡처 → build/shots/ (en, ja, 글자 130%, 의사 로캘)
./gradlew koverXmlReport koverLog              # 커버리지
./gradlew :app:assembleRelease                 # R8 릴리스 APK(서명 설정이 없으면 unsigned)
python tools/gen_android_strings.py            # content/strings.json → res/values*/strings.xml
```

## 릴리스 서명 (키는 저장소 밖에)

1. 키 만들기 (한 번만). 키 파일은 저장소 **밖**에 보관하세요.
   ```bash
   keytool -genkey -v -keystore C:\keys\signswipe.jks -alias signswipe -keyalg RSA -keysize 2048 -validity 10000
   ```
2. 프로젝트 루트에 `key.properties`를 만들어요. 이 파일은 `.gitignore`에 있어 커밋되지 않아요.
   ```properties
   storeFile=C:/keys/signswipe.jks
   storePassword=비밀번호
   keyAlias=signswipe
   keyPassword=비밀번호
   ```
3. `./gradlew :app:bundleRelease`를 실행하면 Play Console에 올릴 `.aab`가 나와요. `assembleRelease`는 서명된 APK를 만들어요.
- 키 파일이나 비밀번호를 잃어버리면 같은 앱으로 업데이트할 수 없으니 따로 백업해 두세요.
- Play 앱 서명을 쓰면 위 키는 "업로드 키"가 돼요.

## 콘텐츠

- **간판 사진:** 7개 주제마다 20장에 지역 간판 40장과 명소 간판(우도)을 더해 모두 181장이에요(`assets/signs/`).
  - **v1.3 외국인 방문 TOP 10 지역 코스:** 2025 외래관광객조사(4분기 잠정치) 시도별 방문율 순위 1~10위(서울·부산·경기·제주·인천·강원·경북·경남·대구·울산)마다 특산·명소 간판과 그 지역에서 자주 보게 될 공통 간판을 묶었어요(`content/courses.json`).
  - 외국인 방문 통계 상위 장소와 가게(명동, 경복궁, 광장시장, 올리브영, 다이소 등)를 골랐어요.
  - 음식 주제는 음식 이름이 아니라 간판에 쓰이는 음식점 이름(분식집, 고깃집, 횟집 등)이에요.
  - 간판이 작게 찍힌 사진은 고해상도 원본에서 간판 쪽을 확대해 잘랐어요.
  - 위키미디어 공용·플리커의 CC 라이선스 실사 사진을 썼어요. 출처·작가·라이선스는 앱의 Credits 화면과 `content/signs.json`에 있어요.
  - 간판 글자가 없는 사진은 한글 안내판 패널을 더했고, 경복궁은 광화문 한자 현판 아래에 한글 현판을 더했어요.
  - 이렇게 고친 사진은 원본이 CC BY-SA이면 같은 BY-SA 조건으로 배포해야 해요.
- **발음 음성:** Typecast 성우 **필재**, Gemini TTS **Kore**, 기기 TTS 중에서 골라요.
  - Typecast와 Gemini 음성은 개발자 PC에서 **한 번만 내려받아** 앱에 넣어요.
  - 음성 재생에는 네트워크를 쓰지 않아요.
  - **명소 TOP 10(v1.7):** 같은 조사의 '가장 좋았던 방문지' 1~10위(명동·경복궁·홍대·성수동·강남·우도·해운대·부산 시내·동대문·N서울타워)마다 그곳에서 보게 될 간판을 묶었어요. 장소 이름은 읽는 사람의 언어로, 한글은 배우는 간판에만 써요.
  - **카메라(v1.5):** 진짜 간판을 찍거나 사진을 고르면 폰 안에서 한국어 OCR(ML Kit, 모델 내장)로 읽고 181장 중 같은 간판을 찾아 줘요. 없는 간판은 음절 분해와 발음을 보여 줘요. 사진은 저장하지 않아요.
  - **연령대 추천(v1.9):** 온보딩·설정에서 연령대(10대·20대·30~40대·50대 이상)를 고르면 그 연령대에 맞는 간판이 먼저 나오고 홈에 추천 코스가 생겨요. 생년월일은 받지 않고 연령대만 폰에 저장해요(`content/age_profiles.json`).
  - **AI로 사진 읽기(v1.10):** 폰 OCR로 181장 중 못 찾은 간판만 "Ask AI"로 Google Gemini(flash-lite)에게 물어요. 하루 5회, 같은 간판은 저장된 답(차감 없음), 실제로 답한 요청만 차감. 키는 사용자가 설정에서 입력하고 Android Keystore로 암호화해요(앱·저장소에 키 없음). HTTPS 전용, ML Kit 사용 기록 업로더 제거(SEC-05·06).
  - **보안(v1.3):** 내려받은 음성마다 SHA-256을 manifest에 기록하고, 앱이 재생 전에 확인해요. 끊기거나 바뀐 파일은 재생하지 않고 기기 음성으로 대신해요. `SecurityAuditTest`가 INTERNET 권한·외부 노출 화면·저장소 속 API 키를 검사해요.
  - 해당 음성 파일이 없으면 기기 TTS로 읽어요.

## Typecast 음성 내려받기 (한 번만)

한 번 내려받은 음성은 해시 기준으로 캐시되어, 다시 실행해도 API를 호출하지 않습니다(크레딧 0).

Windows에서는 `tools\download_voices.bat`을 더블클릭하고 API 키를 붙여넣으면 됩니다(키는 저장되지 않음).

```bash
python tools/typecast_tts.py --dry-run   # 받을 개수와 예상 크레딧만 확인 (API 호출 없음)
set TYPECAST_API_KEY=발급받은_키           # Windows (cmd). 키는 절대 커밋하지 마세요
python tools/typecast_tts.py             # 없는 파일만 내려받기 → voice_cache/typecast/
```

- 이 프로젝트는 **개인 학습용(비상업)** 입니다. Typecast 무료 플랜은 이 경우 출처 표기("Voice: Typecast")를 조건으로 사용을 허용합니다. 판매·공개 배포를 하게 되면 라이선스를 다시 확인하세요.
- `voice_cache/typecast/`는 `.gitignore`에 있어 GitHub에 올라가지 않습니다(Gemini 음성 `voice_cache/gemini/`만 저장소에 포함). 프로토타입은 `voice_cache/typecast/manifest.js`가 있으면 그 음성을 재생합니다.

## Gemini 음성 (선택)

Gemini Flash TTS(Kore 목소리)로도 같은 단어를 **한 번만** 내려받아 `voice_cache/gemini/`에 둡니다. 앱의 음성 스위치에서 Typecast / Gemini / Phone을 고를 수 있습니다.

```bash
set GEMINI_API_KEY=발급받은_키                  # 절대 커밋하지 마세요
python tools/gemini_tts.py --dry-run           # 요청 수만 확인
python tools/gemini_tts.py --batch 20          # 여러 단어를 한 요청으로 읽힌 뒤 무음 구간에서 잘라 저장 (187개, 이미 받은 것은 건너뜀)
```

무료 등급은 모델별로 하루 약 10회 요청 제한이 있어 묶어서 요청합니다.

## 프로토타입 빌드

```bash
python tools/build_prototype.py                       # content/*.json → design/prototype.html
python tools/build_prototype.py --bundle share.html   # 사진까지 한 파일에 넣은 공유용 사본
```

디자인을 고칠 때는 `design/prototype.template.html`을 수정한 뒤 빌드하세요.
