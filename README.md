# Kabi Lens (KL) — 한국 간판 읽기

> 홈 화면 이름은 **KL**, 앱 안 이름은 **Kabi Lens**, 마스코트는 까치 **까비**(Kabi, your magpie buddy)예요. v1.12까지의 이름은 Sign Swipe(간판 스와이프)였고, 업데이트 설치가 이어지도록 패키지 이름 `com.signswipe.app`은 그대로예요.

한국을 방문했거나 방문할 외국인이 **실제 한국 간판을 읽으며** 한국어 읽기에 익숙해지도록 돕는 Android 앱이에요.
- 간판 카드를 보고 읽을 수 있으면 오른쪽, 모르겠으면 왼쪽으로 스와이프해요.
- 모르는 간판은 음절 분해·발음·뜻과 함께 바로 배우고, 나중에 다시 나와요(Leitner 복습).

| 항목 | 내용 |
|---|---|
| 버전 | 저장소 코드 1.17.3 (versionCode 28) · 발표·최종 APK 1.19.6 (아래 '알려 두는 점') |
| 플랫폼 | Android 8.0(API 26) ~ 15(API 35), Kotlin + Jetpack Compose, 학습은 오프라인(카메라는 간판 읽기용, 인터넷은 선택 기능 "Ask AI"만 HTTPS로) |
| 구조 | 경량 헥사고날: `:core`(순수 Kotlin 도메인·포트·유스케이스) / `:app`(어댑터·UI·DI) |
| 언어 | 영어, 일본어, 중국어 간체(v1.4), 중국어 번체(대만식, v1.12), 한국어 (개발자 버전, v1.14.1 — UI만 한국어, 간판 설명은 영어). 언어마다 테마 색(v1.6: 서울 하늘·사쿠라·등롱 빨강, v1.12: 비취). UI 문구는 `content/strings.json` 한 곳, 간판 설명은 `content/signs.json`의 `l10n` |
| 테스트 | JUnit + Robolectric + Compose UI Test. 이 저장소 코드(v1.17.3) 기준 685개, 발표에서 말한 732개는 최종 v1.19.6 기준. 커버리지(v1.0 측정): core 줄 96.9%, app 줄 94.0% |

## 중간 프로젝트 제출 자료 (2026.11.11 발표)

| 자료 | 링크 |
|---|---|
| 중간 발표 자료 PDF | [presentation/KabiLens_중간발표.pdf](presentation/KabiLens_중간발표.pdf) |
| 개발 과정 기록 (타임라인·개발 방식) | [docs/DEV_JOURNEY.md](docs/DEV_JOURNEY.md) |
| 버전별 전체 수정 내역 (모든 커밋) | [docs/VERSION_HISTORY.md](docs/VERSION_HISTORY.md) |
| v1.17.4~v1.19.6 버전별 기록 | [docs/versions/](docs/versions) |
| 발표 전후 과정 (실기기 검사·발표 준비·예상 질문·GitHub 공개) | [docs/process/](docs/process) |
| 발표 PPT · 대본 · 슬라이드 이미지 | [presentation/](presentation) |
| 실기기 시연 영상 (갤럭시 S25 Ultra) | [demo/KabiLens_시연영상.mp4](demo/KabiLens_시연영상.mp4) |
| 최종 앱 APK v1.19.6 | [release/](release) |
| 버전별 코드 리뷰 기록 (v1.19.6까지) | [docs/CODE_REVIEW_LOG.md](docs/CODE_REVIEW_LOG.md) |

> 이 저장소의 코드는 v1.17.3까지예요. v1.17.4 ~ v1.19.6은 작업 공간 초기화로 코드가 남지 않아, 변경 내용은 버전별 기록 브랜치(`record/<버전>`)와 코드 리뷰 기록으로, 동작은 최종 APK와 시연 영상으로 확인할 수 있어요. 자세한 내용은 [개발 과정 기록](docs/DEV_JOURNEY.md#알려-두는-점-v118--v1196-코드)에 있어요.

## 문서

- [PRD + SRS v1.17](docs/PRD_SRS.md)
- [기능 명세서(디자이너용)](docs/FUNCTIONAL_SPEC.md)
- [구현 설계서](docs/DESIGN.md)
- [v2 디자인 명세 (Instagram·KakaoTalk·Woori 참고, v1.8부터 앱에 적용)](docs/REDESIGN_V2.md)
- [구현 계획서(30 Phase)](docs/IMPLEMENTATION_PLAN.md)
- [개발 과정 기록](docs/DEV_JOURNEY.md)
- [버전별 전체 수정 내역](docs/VERSION_HISTORY.md)
- [Phase별·버전별 코드 리뷰 기록](docs/CODE_REVIEW_LOG.md)
- [요구사항 추적 매트릭스](docs/TRACEABILITY.md)
- [HTML 대조 체크리스트](docs/HTML_PARITY.md)
- 디자인 기준: [인터랙티브 프로토타입](design/prototype.html)(v1.13 기능·화면 반영, 카메라·AI는 표본으로 흉내). 시각 디자인 기준은 [REDESIGN_V2](docs/REDESIGN_V2.md)예요.

## 아이폰·브라우저용 웹앱 (v1.10.2, v1.13 화면)

안드로이드 앱과 같은 학습 기능을 Safari·Chrome에서 쓰는 웹앱이에요. 아이폰에서는 링크를 열고 **공유 › 홈 화면에 추가**를 누르면 앱처럼 전체 화면으로 열려요. 학습 기록은 그 기기에 저장돼요.

```bash
python tools/build_prototype.py --bundle kabilens_webapp.html --webapp --icon <180px 까비 아이콘 PNG>
```

- 들어가는 것: 간판 106장 학습, 음절 분해, Gemini 음성, TOP 10 코스, 연령대 추천, 저장함, 진도, 4개 언어(간체·번체 포함)와 테마, 까비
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
python tools/gen_zh_tw.py                     # 간체(zh) → 번체(zh-TW) 문구·간판·코스·자모표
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

## 주요 기능 (1.16.0)

- **스와이프 학습:** 실사 간판 106장을 읽으면 오른쪽, 모르면 왼쪽. 탭하면 정답 엿보기, 모르는 간판은 음절 분해·발음·뜻을 배우고 Leitner 간격으로 다시 나와요.
- **처음 실행(v1.11):** 튜토리얼 3장(짧은 줄로 나눈 설명) → 1단계 나이 → 2단계 주제 → 바로 첫 세션.
- **홈:** 인사말 바로 아래 진도 칸(Mastered·Learning·New), 오늘의 거리, 카메라, 연령대 추천, TOP 10 지역·명소(사진 + 장소), 주제 8개.
- **TOP 10 지역(v1.3)·명소(v1.7):** 2025 외래관광객조사(4분기 잠정치) 순위대로 그곳에서 보게 될 간판 코스(`content/courses.json`). 장소 이름은 읽는 사람의 언어로, 한글은 배우는 간판에만 써요.
- **지도(v1.11, v1.16.6부터 하단 Map 탭):** TOP 10을 웹툰 느낌의 한국 지도에 핀으로. 지역은 동그라미, 명소는 네모, 1~3위는 크게. 서울·부산은 확대 상자, 핀을 누르면 코스 시작.
- **진도(v1.11):** 학습 캘린더(요일 단어, 공부한 날 주황, 연속일)와 가장 많이 맞힌 간판 TOP 3 단상.
- **카메라(v1.5):** 진짜 간판을 찍거나 사진을 고르면 폰 안에서 한국어 OCR(ML Kit, 모델 내장)로 읽고 106장 중 같은 간판을 찾아 줘요. 없는 간판은 음절 분해와 발음. 사진은 저장하지 않아요.
- **인식 정확도(v1.16):** 간판 글자가 사진에 한 단어로 그대로 있을 때만 "앱에 있는 간판"이라고 확답하고, 비슷하게 읽힌 글자는 "이 중 하나인가요? 약국?"처럼 물어요. 앱 사진 735장(7가지 촬영 조건)과 실제 거리 사진 1,634장의 OCR 결과로 재면 확답 734건 중 틀린 것 1건(0.14%). AI로 읽으면 AI가 본 모든 한글로 앱 간판을 한 번 더 찾아 줘요.
- **여러 간판 사진(v1.17):** 상가처럼 간판이 여러 개면 카메라의 점선 틀 안만 읽고, 결과 위 사진에 간판마다 번호 상자 — 번호를 누르면 그 간판만, AI에는 그 부분만 보내요. 상가 합성 60장 측정: 번호 고르기 87%, 틀 80%, 사진에 없는 간판 확답 0.7%.
- **간판 전체 읽기(v1.16.8):** 사진 속 상호가 더 길면(화일약국) 정답 시트에 "On the sign" — 전체 글자와 "화일 (the pharmacy's name) + 약국 (pharmacy)" 풀이(23장).
- **실기기 QA(v1.16.2~1.16.5):** Galaxy S25 Ultra에서 5개 언어 전 화면·버튼 점검, 19건 중 18건 수정.
- **AI로 사진 읽기(v1.10):** 폰 OCR로 못 찾은 간판만 "Ask AI"로 Google Gemini(flash-lite)에게 물어요. 하루 5회, 같은 간판은 저장된 답(차감 없음), 실제로 답한 요청만 차감. 키는 사용자가 설정에서 입력하고 Android Keystore로 암호화해요(앱·저장소에 키 없음).
- **연령대 추천(v1.9):** 연령대(10대·20대·30~40대·50대 이상)를 고르면 그 연령대에 맞는 간판이 먼저 나오고 홈에 추천 코스가 생겨요. 생년월일은 받지 않고 연령대만 폰에 저장해요(`content/age_profiles.json`).
- **언어·테마(v1.4·v1.6·v1.12):** 영어·일본어·중국어 간체·중국어 번체(대만식), 언어마다 포인트 색(Seoul Sky·Sakura·Lantern·Jade). 대만·홍콩·마카오 폰은 자동으로 번체.
- **까비와 KL(v1.13):** 홈·온보딩·빈 화면은 기본 표정, 로딩은 읽는 표정, 결과·찾음은 웃는 표정, 인식 실패·오류는 헷갈린 표정. 앱 아이콘은 노란 배경(#FFD66B)의 까비, 알림 아이콘도 까비 실루엣.
- **계절 장식(v1.15):** 날짜에 맞춰 까비가 봄 벚꽃·여름 밀짚모자·가을 목도리·겨울 털모자를 쓰고, 홈에 "이번 계절 간판" 6장 줄(`content/seasons.json`, 누르면 한 번에 학습), 결과 축하 효과는 꽃잎·물방울·나뭇잎·눈송이, 캘린더 오늘 동그라미는 계절 색. 설정 › Learning › Seasonal touches로 끌 수 있고 언어별 색 테마는 그대로예요.
- **설정(v1.11):** 행마다 색 아이콘, 이모지 묶음 제목(📚🔊✨⏰💡ℹ️).
- **보안(v1.3·v1.10):** 음성 SHA-256 검사, 외부 노출 화면 1개, 저장소 속 키 검사(`SecurityAuditTest`), 인터넷은 Ask AI 한 경로만 HTTPS(평문 금지, ML Kit 사용 기록 업로더 제거, 접속 주소 1개).

## 콘텐츠

- **간판 사진:** 사진 속 실제 간판만 106장(`assets/signs/`), 9개 주제(음식 10·교통 16·쇼핑 9·건강 7·서비스 11·공공 13·명소 12·브랜드 6·지역 23).
  - 외국인 방문 통계 상위 장소와 가게(명동, 경복궁, 광장시장, 올리브영, 다이소 등)를 골랐어요.
  - 음식 주제는 음식 이름이 아니라 간판에 쓰이는 음식점 이름(분식집, 고깃집, 횟집 등)이에요.
  - 간판이 작게 찍힌 사진은 고해상도 원본에서 간판 쪽을 확대해 잘랐어요.
  - 위키미디어 공용·플리커·Openverse·공공누리의 CC 라이선스 실사 사진을 썼어요. 출처·작가·라이선스는 앱의 Credits 화면과 `content/signs.json`에 있어요.
  - **모든 사진이 실제 간판이에요.** v1.14에서 음식 사진에 패널을 붙였던 59장을 실제 가게 간판 사진으로 바꿨고(위키미디어·Flickr 사진 약 9,100장을 한국어 OCR로 읽어 그 단어가 보이는 사진만 골라 확인), v1.14.1에서 끝내 실제 간판을 찾지 못한 합성 사진 81장은 모두 뺐어요.
  - 브랜드 주제(v1.14): 빽다방, 스타벅스(한글 간판 매장), 이마트, 롯데마트, 교보문고, 하나은행. 파리바게뜨·메가커피처럼 영문 로고만 쓰는 곳은 한글이 보이는 CC 사진을 찾지 못해 넣지 않았어요.
  - Flickr 사진 중 35장은 비영리(NC) 라이선스예요. 지금처럼 무료·비상업 학습 앱으로 배포할 때는 괜찮지만, 유료·광고 앱으로 바꾸면 교체해야 해요.
  - 잘라 낸 사진은 원본이 CC BY-SA이면 같은 BY-SA 조건으로 배포해야 해요.
- **발음 음성:** Typecast 성우 **필재**, Gemini TTS **Kore**, 기기 TTS 중에서 골라요.
  - Typecast와 Gemini 음성은 개발자 PC에서 **한 번만 내려받아** 앱에 넣어요. Gemini 음성은 저장소에 있어요. Typecast 필재 음성 152개(간판 105 + 자모표)는 2026-11-02 노트북에서 받아 APK에 넣었고(새 간판 2개 — 경복궁·명동교자 — 는 `typecast_todo.json`에 추가, 받기 전엔 Gemini·기기 음성), 라이선스 때문에 저장소에는 올리지 않아요(`voice_cache/typecast`는 git 제외). 노트북에서는 Python 없이 `laptop_sync/Typecast_음성받기.bat`(PowerShell)으로 받을 수 있어요.
  - 음성 재생에는 네트워크를 쓰지 않아요. 해당 음성 파일이 없으면 기기 TTS로 읽어요.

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
python tools/gemini_tts.py --batch 20          # 여러 단어를 한 요청으로 읽힌 뒤 무음 구간에서 잘라 저장 (간판·자모 이름·받침 예시 229개, 이미 받은 것은 건너뜀)
```

무료 등급은 모델별로 하루 약 10회 요청 제한이 있어 묶어서 요청합니다.

## 프로토타입 빌드

```bash
python tools/build_prototype.py                       # content/*.json → design/prototype.html
python tools/build_prototype.py --bundle share.html   # 사진까지 한 파일에 넣은 공유용 사본
```

디자인을 고칠 때는 `design/prototype.template.html`을 수정한 뒤 빌드하세요.
