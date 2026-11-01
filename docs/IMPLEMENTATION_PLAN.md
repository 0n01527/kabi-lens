# Kabi Lens (옛 Sign Swipe) — Android 구현 계획서 v1.0

| 항목 | 내용 |
|---|---|
| 기준 | `design/prototype.html` v1.0(최우선) → `docs/PRD_SRS.md` v1.0 → `docs/DESIGN.md` v1.0 |
| 인원·단위 | 개발자 1명, **Phase 1개 = 1 man-day** |
| 총 기간 | **30 Phase = 30 man-day** |
| 원칙 | 경량 헥사고날, 생성자 주입, TDD(테스트 먼저). 각 Phase는 `phase-N` 브랜치에서 진행 → 테스트 통과 → 커밋 → **Phase 코드 리뷰** → 수정·테스트·커밋 → `main` 머지 |
| 완료 정의(DoD) | ① 해당 Phase 테스트 케이스 작성·통과 ② `./gradlew test` 전체 통과 ③ 하드코딩 문구·Android 의존 위반 없음 ④ 커밋 ⑤ 리뷰 체크리스트(DESIGN §9) 통과 후 수정 커밋 ⑥ main 머지 |

## 순서 설계 원칙
1. **안쪽부터**: 순수 도메인(학습 규칙) → 유스케이스 → 저장 어댑터 → 디자인 시스템 → 화면. 화면을 만들 때 이미 검증된 로직 위에 올린다.
2. **HTML 우선순위**: 핵심 루프(홈 → 세션 → 정답 → 결과)를 먼저 끝내고, 저장·진도·설정·부가 화면을 뒤에 둔다.
3. **매 Phase 실행 가능한 상태**: Phase 12부터는 앱을 설치해 그날 만든 화면을 확인할 수 있다.
4. **위험한 것을 앞쪽에**: 스와이프 제스처·카드 더미(가장 어려운 UI)는 중반(15~17)에 넉넉히 3일.

---

## Phase 목록

### 기반·도메인 (Phase 1~10)

#### Phase 1 — 프로젝트 골격과 빌드 파이프라인
- Gradle 멀티 모듈(`:core` JVM, `:app` Android), 버전 카탈로그(`gradle/libs.versions.toml`), Gradle wrapper
- `:app`: Compose + Material3 최소 Activity(빈 화면), 패키지 `com.signswipe.app`, minSdk 26 / target 35, 세로 고정, INTERNET 권한 없음
- `:core`: testFixtures 설정, JUnit·coroutines-test
- 테스트 인프라: Robolectric + Compose UI Test 동작 확인(스모크 테스트), `ArchitectureTest`(core에 android import 금지)
- 콘텐츠 복사 작업(`copyContent`) 골격
- **테스트**: CoreSmokeTest, AppSmokeTest(Robolectric로 Activity 실행), ArchitectureTest
- **산출물**: `./gradlew test` 통과, 디버그 APK 빌드

#### Phase 2 — 도메인 모델·콘텐츠 포트와 assets 어댑터
- 도메인: `SignId`, `Lang`, `Category`, `SignText`, `Sign`(l10n 대체 규칙), `Box`, `ImageCredit`, `HangulChart`
- 포트 `ContentRepository`, 가짜 `FakeContentRepository`(testFixtures)
- 어댑터 `AssetContentRepository`(kotlinx.serialization DTO → 도메인), `ContentFormatException`
- `copyContent`: content/*.json, assets/signs, voice_cache/gemini(+typecast 있으면) → assets
- **테스트**: TC-A06, A07, A08, TC-I08, Sign.text 대체 규칙
- **FR/LR**: DR §11.1~11.4, LR-04, LR-05

#### Phase 3 — 시계·날짜 키·Leitner 정책
- 포트 `Clock`, `FakeClock`, 어댑터 `SystemClockAdapter`
- `DayKey`(시간대 자정 기준), `LeitnerPolicy`(간격표, known/unknown/엿보기)
- `CardProgress` 불변 모델
- **테스트**: TC-L01~L07, TC-T05, TC-T06(날짜 경계)
- **FR**: FR-30~32(로직), FR-33(진도 부분), FR-39b

#### Phase 4 — 출제 큐(QueueBuilder)와 난수 포트
- 포트 `RandomSource`, `SeededRandom`
- `SessionMode`(Normal, Topic, Practice, Saved), `QueueBuilder`
- **테스트**: TC-L08~L17
- **FR**: FR-35, 36, 37

#### Phase 5 — 세션 엔진(판정)
- `Session`, `QueueItem`, `CardKind`, `Answer`, `Praise`(Nice/Great/GotIt/Combo)
- `SessionEngine.answer()`: 재삽입(i+6, 최대 2회), 결과·오답·마스터, 콤보·최고 콤보, 힌트, 오늘 학습량
- **테스트**: TC-S01~S13
- **FR**: FR-28(힌트 수), FR-29(칭찬 종류), FR-32~34

#### Phase 6 — Undo, 세션 종료, 연속일
- `UndoRecord`, `SessionEngine.undo()`(들어올 방향 포함)
- `StreakPolicy`, `Stats`, `SessionResult`, `ResultCalculator`(정답률·good)
- **테스트**: TC-U01~U09, TC-T01~T09
- **FR**: FR-38, 39, 50~52(계산)

#### Phase 7 — 상태 저장 어댑터
- 포트 `SettingsRepository`, `ProgressRepository`, `StatsRepository`, `SessionRepository`, `AppFlagsRepository` + InMemory 가짜
- `JsonFileStore`(AtomicFile, 손상 백업, schemaVersion, 직렬 쓰기 Mutex), DTO·매퍼, `Migrations`
- 계약 테스트(InMemory·Json 둘 다 실행)
- **테스트**: TC-A01~A05, 매퍼 왕복, 동시 저장 순서
- **FR**: FR-120, 121

#### Phase 8 — 학습 유스케이스
- `LoadAppState`, `StartSession`, `AnswerCard`, `PeekCard`, `UndoLastAnswer`, `FinishSession`, `QuitSession`, `ResumeSession`, `CompleteOnboarding`, `SelectTopics`
- `DispatcherProvider` 포트, 저장 시점 규칙(판정 직후 저장)
- **테스트**: 유스케이스별 성공·빈 큐·저장 호출 검증, TC-E02의 도메인 부분(세션 저장·복원)
- **FR**: FR-03, 04, 35~39a

#### Phase 9 — 조회 유스케이스(홈·진도·저장·상세)와 초기화
- `HomeSummaryCalculator`/`GetHomeSummary`(인사말 상태, 주간 행, 미리보기 3장, 시작 장수, 예상 분)
- `ProgressCalculator`/`GetProgressStats`, `SavedQuery`/`GetSavedSigns`, `GetSignDetail`, `ToggleSaved`, `ResetProgress`
- **테스트**: TC-T10~T15, TC-V01~V07, TC-V10
- **FR**: FR-10~16, 60~63, 70~72, 93

#### Phase 10 — 설정·언어·문자열 파이프라인
- `Settings` 규칙(장수 5/10/15, 주제 최소 1개·전체=빈 집합, 속도, 알림 시각), `UpdateSettings`
- `LocaleResolver`, `content/locales.json`, 포트 `AppLocale`, `ReminderScheduler`(인터페이스·가짜), `ReminderPolicy`, `ShouldNotifyToday`
- `tools/gen_android_strings.py` → `res/values/strings.xml`, `values-ja/strings.xml`, `locales_config.xml`
- **테스트**: TC-V08, V09, V11~V13, TC-I01~I07, TC-I09(가짜 언어), TC-R01~R03
- **FR/LR**: FR-80~89(규칙), LR-01~03, LR-06

### 디자인 시스템·뼈대 (Phase 11~12)

#### Phase 11 — 디자인 시스템(HTML 토큰)
- `SignSwipeTheme`(색·타이포·Dimens), Plus Jakarta Sans 포함, 점 무늬 배경
- 컴포넌트: `PopButton`(5종), `PopIconButton`, `StreakPill`, `PopChip`, `PopCard`, `PopSwitch`, `SegmentedTabs`, `BottomTabs`, `EmptyState`, `ToastHost`, `PopDialog`, `ChoiceDialog`, `TopBar/BackBar`
- **테스트**: 컴포넌트 렌더·클릭·비활성·contentDescription(TC-UI16 일부), 토스트 1.8초
- **FR**: PRD §12.1, FR-123

#### Phase 12 — DI 컨테이너·내비게이션·스플래시
- `AppContainer`(Overrides 포함), `SignSwipeApp`, ViewModel 팩토리, `NavHost` 전체 라우트(빈 화면 자리), 탭 이동 규칙, 시스템 바(edge-to-edge)
- `SplashScreen`(1초 → onboarding/home)
- **테스트**: TC-UI01, 라우트 존재, 탭 이동 시 스택 규칙
- **FR**: FR-01, 17, 122(기본)

### 핵심 루프 화면 (Phase 13~20)

#### Phase 13 — 온보딩·주제 선택
- 온보딩 3장(콜라주·스와이프 데모·뒤집기 데모 애니메이션), 점 표시기, Skip/Continue/Get started, 좌우 스와이프
- 주제 선택(7 타일, 최소 1개, Skip) → 세션 시작/홈, 튜토리얼 다시 보기 경로
- **테스트**: TC-UI02, UI03, 온보딩 완료 저장
- **FR**: FR-02~04, 91

#### Phase 14 — 홈 화면
- `HomeViewModel`, 상단 바·연속일 알약 토스트, 인사말, 주간 행, 오늘의 거리 카드(3장 모자이크, DONE TODAY), 상태별 버튼, 진도 3칸, 주제 타일 4개, See all
- 이미지 로딩(Coil, assets), 미리 디코딩 캐시
- **테스트**: TC-UI04, 상태 3종 스냅샷, 주제 타일 → 세션 시작 호출
- **FR**: FR-10~17

#### Phase 15 — 세션 화면 ①: 레이아웃과 카드
- `SessionViewModel` 기본 상태, 상단 바(닫기·진행 막대·소리·콤보), 카드 앞면(전체 사진, 그라데이션, 배지, 주제·난이도, 출처), 강조 박스(민트 펄스, READ THIS 위치 규칙), 카드 더미 정적 배치(`DeckStack`), 버튼 3개, 힌트
- **테스트**: TC-UI05, TC-G10~G12(더미 수학), 강조 박스 좌표 계산(크롭 보정)
- **FR**: FR-20~23, 27, 28

#### Phase 16 — 세션 화면 ②: 제스처와 애니메이션
- `SwipeDecider`, `DragVisuals`, 드래그 추적(VelocityTracker), 도장, 버튼 확대, 뒤 카드 보간, 날아가기 260ms/복귀 300ms, 탭 뒤집기(rotationY 3D, 뒷면), 모션 줄이기
- **테스트**: TC-G01~G09, TC-UI07, TC-UI08
- **FR**: FR-24~26, 29b

#### Phase 17 — 세션 화면 ③: 로직 연결
- ViewModel ↔ 유스케이스(판정·엿보기·Undo·종료·중단), 다음 카드 진입 애니메이션, Undo 방향 진입, 칭찬·콤보 플래시, 햅틱·효과음(`Feedback` 포트·어댑터), 소리 토글, DLG-01, 뒤로가기, 키보드(선택)
- **테스트**: TC-UI06, UI09, 판정 후 저장 호출, 중단 후 홈 Continue
- **FR**: FR-20, 29, 29a, 38, 39a

#### Phase 18 — 정답 패널과 전체 사진
- 시트(막·사진 띠·머리·본문·Got it), `HangulDecomposer` + 음절 탭 분해 문구, 읽기 보조·발음, 뜻·설명·태그·팁, ☆ 저장 토스트, 닫기 4경로(버튼·막·드래그 100dp·뒤로), 마지막 카드면 결과로, 전체 사진 뷰어
- **테스트**: TC-H01~H05, TC-UI10, 시트 닫기 경로
- **FR**: FR-40~42, 64

#### Phase 19 — 음성(발음)
- 포트 `VoiceCatalog`, `ClipPlayer`, `DeviceTts`; 어댑터 `AssetVoiceCatalog`(manifest), `MediaPlayerClipPlayer`(PlaybackParams, 해제), `AndroidDeviceTts`(초기화·한국어 확인·shutdown)
- `Pronounce` 유스케이스(선택→대체→기기 TTS, 수동/자동, 소리 설정), `VoiceSwitch` 컴포넌트(뒷면·시트·상세), 재생 중 맥동, DLG-03(+TTS 설정 열기), 자동 재생 타이밍(뒤집기 0.3초, 시트 0.28초)
- **테스트**: TC-A09, TC-P01~P08
- **FR**: FR-24(자동 재생), 43, 100~104

#### Phase 20 — 결과 화면
- `ResultViewModel`, 🎉/💪 헤더, 색종이(46조각, 0.7~1.2초), 3 타일, 연속일 카드(0.6초 후 숫자 변경), 오답 썸네일 → 상세, Continue/Study again, 뒤로 = Continue
- **테스트**: TC-UI11, TC-E01
- **FR**: FR-50~54

### 나머지 화면 (Phase 21~24)

#### Phase 21 — 저장 화면·상세 화면
- 저장: 필터 칩, 정렬 대화상자, 썸네일 2열, 빈 상태 2종, Practice these
- 상세: 사진(전체 보기), 정답 본문, ☆ 토글, 학습 카드(레벨·횟수·다음 날짜 로캘 표기·정답률 막대), 출처, 온 곳으로 뒤로
- **테스트**: TC-UI12, TC-I12, TC-E04
- **FR**: FR-60~64

#### Phase 22 — 진도 화면
- 3칸 통계, 이번 주 막대(오늘 강조, 탭 말풍선 1.5초), 주제별 행(2색 막대) → 주제 세션, 빈 상태 — v1.11에서 학습 캘린더·TOP 3 단상(FR-190·191)으로 교체
- **테스트**: TC-UI13, 주제 행 탭 → 세션
- **FR**: FR-70~73

#### Phase 23 — 설정·주제 설정·초기화·언어 전환
- 설정 화면 전체 행, 선택 대화상자(언어·장수·음성·속도·시각), 토글 저장, 알림 꺼짐 시 시각 비활성, 주제 설정(SCR-52, 마지막 1개 토스트), DLG-02 초기화, 버전
- `AppCompatAppLocale` 어댑터로 즉시 언어 전환(Activity 재생성 후 상태 유지)
- **테스트**: TC-UI14, TC-UI17, TC-V08~V10
- **FR/LR**: FR-80~89, 93, 94, LR-01, LR-10

#### Phase 24 — 자모표·크레딧
- SCR-51: 탭 3개, 4열 칸·받침 행, 언어별 읽기, 탭 → 발음
- SCR-53: 사진 설명, 20개 목록, 음성 출처(미다운로드 표시), 글꼴·아이콘 라이선스
- **테스트**: 칸 수(19/21/7), 탭 → Pronounce 호출, 크레딧 목록 수
- **FR**: FR-90, 92

### 플랫폼 기능·품질 (Phase 25~30)

#### Phase 25 — 매일 알림
- `WorkManagerReminderScheduler`(다음 시각까지 지연 1회 작업, 실행 후 재예약, 고유 작업 이름), `ReminderWorker`(오늘 완료면 생략), 알림 채널·문구(언어별), 탭 → 홈, Android 13+ 권한 요청과 거부 처리
- **테스트**: WorkManager test 드라이버로 예약·취소·재예약, TC-R01~R03 통합, 권한 거부 시 토글 꺼짐
- **FR**: FR-89(권한), 110~112

#### Phase 26 — 다국어 완성·접근성
- 모든 화면 ja 확인(문구 잘림·줄바꿈), 복수형, 날짜·요일·퍼센트 로캘, 의사 로캘(en-XA) 레이아웃 검사, 일본어 글꼴 대체 확인
- 접근성: contentDescription 전수, 카드 판정 사용자 지정 동작(TalkBack: "Can read"/"Not yet"/"Peek"), 48dp, 글자 크기 1.3배
- **테스트**: TC-I10, I11, TC-UI16, UI18, `StringsSyncTest`, `ContentL10nTest`
- **LR/NFR**: LR-05~09, 11, NFR-04

#### Phase 27 — 프로세스 종료 복원·디버그 메뉴·예외 상황
- 진행 중 세션 저장/복원 E2E, 손상 파일 복구 E2E, 빈 콘텐츠·음성 없음·TTS 없음 경로 점검
- 디버그 빌드 전용 개발 메뉴(날짜 +1일, 샘플 진도 — HTML Prototype tools와 같은 데이터)
- **테스트**: TC-E02, TC-E03, 디버그 메뉴가 릴리스 소스셋에 없는지
- **FR**: FR-39a, 120, 121, 124

#### Phase 28 — 성능·크기·안정성
- 다음 3장 사진 미리 디코딩, 리컴포지션 최소화(안정 타입, `remember`, 람다 안정화), 베이스라인 프로파일(선택)
- R8 릴리스 빌드, APK 크기 확인(≤40MB), StrictMode(디버그)로 메인 스레드 I/O 제거
- **테스트**: 매크로 벤치마크 대신 JVM 측정 테스트(큐 생성·판정 1ms 미만), 릴리스 빌드 성공
- **NFR**: NFR-01, 03, 05

#### Phase 29 — 시나리오 테스트·HTML 대조
- E2E 시나리오 전부(TC-E01~E05), HTML과 화면별 나란히 대조 체크리스트(문구·색·간격·애니메이션 수치), 발견 차이 수정
- **테스트**: TC-E01~E05, 뒤로가기 전 규칙(TC-UI15)
- **FR**: 전체 회귀

#### Phase 30 — 릴리스 준비·문서
- 버전 1.0.0, 앱 아이콘(초록 "간" 타일), 서명 설정 가이드(키는 저장소 밖), README·PRD 추적 매트릭스 갱신, 전체 테스트·커버리지 리포트
- **산출물**: 릴리스 APK, 문서 최종본

---

## 요구사항 → Phase 대응표 (누락 검사용)
| 요구사항 | Phase |
|---|---|
| FR-01 | 12 |
| FR-02~04 | 8, 13 |
| FR-10~17 | 9, 12, 14 |
| FR-20~23 | 15, 17 |
| FR-24~26, 29b | 16, 19 |
| FR-27~29a | 5, 15, 17 |
| FR-30~37 | 3, 4, 5, 8 |
| FR-38, 39 | 6, 8, 17 |
| FR-39a, 39b | 3, 8, 17, 27 |
| FR-40~43 | 18, 19 |
| FR-50~54 | 6, 20 |
| FR-60~64 | 9, 18, 21 |
| FR-70~73 | 9, 22 |
| FR-80~94 | 10, 23, 24 |
| FR-100~104 | 19 |
| FR-110~112 | 10, 25 |
| FR-120~124 | 7, 11, 12, 27 |
| LR-01~11 | 2, 10, 23, 26 |
| NFR-01~09 | 1, 11, 26, 28, 30 |
| HTML 전용 수치(더미·스와이프·애니메이션) | 15, 16, 17, 29 |

## 일정 요약
| 주 | Phase | 마일스톤 |
|---|---|---|
| 1주 | 1~5 | 도메인 학습 규칙 완료(테스트로 고정) |
| 2주 | 6~10 | 저장·유스케이스·다국어 파이프라인 |
| 3주 | 11~15 | 디자인 시스템, 홈, 세션 레이아웃 |
| 4주 | 16~20 | **핵심 루프 완성**(스와이프 → 정답 → 결과) |
| 5주 | 21~25 | 나머지 화면, 알림 |
| 6주 | 26~30 | 다국어·접근성·안정성·릴리스 |

## 후속 작업 (Phase 30 이후)
Phase 1~30은 v1.0 기준 계획 그대로 완료했고, 이후 피드백은 브랜치 단위로 반영했어요. 각 브랜치도 테스트 통과 → 코드 리뷰(`CODE_REVIEW_LOG.md`) → main에 `--no-ff` merge 순서를 지켰어요.

| 브랜치 | 버전 | 내용 |
|---|---|---|
| check-fr29b | 1.0.0 | FR-29b 모션 줄이기 누락 보완 |
| v1.1-design | 1.1.0 | 파스텔 하늘색 테마, 외곽선·한글 글씨·토글 정리 |
| v1.1-content | 1.1.0 | 간판 140장(주제별 20), CC 실사 사진, Gemini 음성 |
| v1.1-restaurants | 1.1.1 | 음식 주제를 음식점 이름으로 |
| v1.2-review | 1.2.0 | 전문가 검토: 가운데 정렬, NEW 제거, 강조 테두리, 작은 간판 확대, 홈 단순화, 칩·자모표·받침 음성·닫기 위치·크레딧 |
| v1.2-docs | 1.2.0 | PRD_SRS·기능 명세·설계·추적표·HTML 대조·README를 v1.2에 맞게 갱신 |
| v1.2.1-polish · v1.2.2-final | 1.2.2 | 음성 스위치 한 줄, 카드 뒷면 배경 제거, 카드 확대 |
| v1.3-courses · v1.3-size | 1.3.0 | 외국인 방문 TOP 10 지역 코스(간판 180장), 보안 대책 SEC-01~04, 사진 크기 복구 |
| v1.4-zh | 1.4.0 | 중국어(간체) |
| v1.5-camera · v1.5.1-size | 1.5.0 | 카메라로 진짜 간판 읽기(기기 OCR), CPU별 APK 분리 |
| v1.6-themes | 1.6.0 | 언어별 테마 |
| v1.7-spots | 1.7.0 | 명소 TOP 10(181장), 영어 우선 화면 |
| v1.7.1-prep | 1.7.0 | Typecast 내려받기 보강, v2 디자인 명세 |
| v1.8-redesign | 1.8.0 | v2 플랫 디자인(REDESIGN_V2) |
| v1.9-age | 1.9.0 | 연령대별 맞춤 추천 FR-170~172 |
| v1.10-ai-scan | 1.10.0 | AI로 사진 읽기 하루 5회 FR-180~182, SEC-05·06 |
| v1.10.1-docs | 1.10.0 | 전체 자료 점검: 문서 버전·언어·출처 수정, 프로토타입 v2 디자인·연령대·AI 반영, 결과 타일 대비 |
| v1.10.2-real-sign | 1.10.2 | "아직" 다음 카드 노출 수정, s141 실제 간판, 차분한 주제 타일, 아이폰 웹앱 |
| v1.11-expert | 1.11.0 | 디자인 전문가 검토 FR-190~195: 학습 캘린더·TOP 3 단상, 캐주얼 지도, 온보딩 2단계, 코스 카드·설정 아이콘 정리 |
| v1.11.1-docs | 1.11.0 | 전체 문서·프로토타입·웹앱을 v1.11 앱에 맞춤 |
| v1.12-zh-tw | 1.12.0 | 중국어 번체(대만식) LR-13, 화면 언어 판별 오류 수정 |
| v1.13-kabi | 1.13.0 | 마스코트 까비 FR-196, 앱 아이콘·이름 KL / Kabi Lens FR-197 |
| v1.14-real-signs | 1.14.0 | 실제 가게 간판 사진 59장 교체 FR-198, 브랜드 주제 FR-199 |
| v1.14.1-expert2 | 1.14.1 | 디자인 전문가 2차 검토 FR-200, 합성 사진 81장 삭제, 슬라이드 까비 색 |
| v1.16-scan-accuracy | 1.16.0 | 간판 인식 오답률 1% 미만 FR-202(측정 세트·단어 규칙·추측), AI 2차 확인 FR-203 |
| v1.15-seasons | 1.15.0 | 계절 장식 FR-201: 까비 계절 옷, 홈 이번 계절 간판, 계절 축하 효과·캘린더, 설정 켜기/끄기 |
