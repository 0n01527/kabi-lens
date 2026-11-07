# Kabi Lens (KL) — Android 구현 설계서 v1.17

| 항목 | 내용 |
|---|---|
| 입력 문서 | `docs/PRD_SRS.md` v1.17, `design/prototype.html`(화면·동작 기준), `docs/REDESIGN_V2.md`(v1.8 시각 디자인) — 버전별 변경은 문서 끝 부록 |
| 플랫폼 | Android 네이티브, Kotlin 2.0, Jetpack Compose, minSdk 26 / target 35 |
| 설계 원칙 | **경량 헥사고날**, **의존성 주입(생성자 주입)**, **TDD** — 구현 시 반드시 지킨다 (§2, §8) |
| 다국어 | 영어(기본), 일본어, 중국어 간체(v1.4), 중국어 번체(대만식, v1.12). 이후 언어는 데이터만 추가 (§6) |
| 본문 기준 | §2~§6 본문은 v1.13 현재 코드에 맞춰 고쳤다. 버전별로 무엇이 왜 바뀌었는지는 문서 끝 부록에 남긴다. |
| 후속 문서 | `docs/IMPLEMENTATION_PLAN.md` (Phase 단위 계획) |

---

## 1. 목표와 품질 속성

| 품질 속성 | 설계에서의 대응 |
|---|---|
| **변경에 강함** | 학습 규칙·출제·연속일 같은 핵심 로직을 Android와 분리된 순수 Kotlin 모듈(`:core`)에 둔다. 저장 방식·음성 엔진·알림 방식이 바뀌어도 어댑터만 교체한다. |
| **버그 없음** | 핵심 로직은 순수 함수·작은 클래스로 만들고 테스트로 먼저 고정한다(TDD). 시간·난수·파일·음성은 포트 뒤에 숨겨 테스트에서 가짜로 바꾼다. |
| **HTML과 동일한 동작** | HTML의 계산(스와이프 임계값, 카드 더미 변형, Leitner 규칙)을 같은 숫자로 옮기고 각 수치를 테스트로 고정한다. |
| **다국어 확장** | 사용자 문구는 데이터(strings.json, l10n 블록)에만 있다. 코드에는 키만 있다. |

---

## 2. 아키텍처: 경량 헥사고날

### 2.1 왜 "경량"인가
교과서식 헥사고날(모듈 10개, 매퍼 수십 개)은 1인 개발 앱에 과하다. 이 앱은 다음만 지킨다.
1. **안쪽(core)은 바깥(Android)을 모른다.** `:core` 모듈은 순수 Kotlin(JVM) 모듈로 Android SDK 의존성이 없다. Gradle 모듈 경계가 이 규칙을 컴파일 단계에서 강제한다.
2. **바깥과의 연결은 포트(interface)로만.** core가 필요한 외부 기능(저장, 시계, 난수, 음성, 알림, 콘텐츠)은 core 안에 인터페이스로 정의하고, `:app`이 어댑터로 구현한다.
3. **유스케이스가 입구.** UI(ViewModel)는 유스케이스만 호출한다. 도메인 객체를 직접 조립하거나 저장소를 직접 부르지 않는다.
4. **매핑은 필요한 곳만.** 저장 형식(DTO)과 도메인 모델이 다를 때만 매퍼를 둔다(저장·콘텐츠 파싱). UI 상태는 ViewModel에서 도메인 → UiState로 한 번만 바꾼다.

### 2.2 모듈과 패키지
```
sign-swipe/
├─ core/                         # :core  (kotlin("jvm"), Android 의존성 금지)
│  └─ src/main/kotlin/com/signswipe/core/
│     ├─ domain/                 # 엔티티·값 객체·순수 정책 (I/O 없음)
│     │   ├─ model/              # Sign, Category, Lang, CardProgress, Settings, Stats, Session, Course, GeoPoint, AgeGroup/AgeProfile …
│     │   ├─ learning/           # LeitnerPolicy, QueueBuilder, SessionEngine, StreakPolicy, DayKey
│     │   ├─ hangul/             # HangulDecomposer
│     │   ├─ stats/              # HomeSummary, ProgressStats, StudyCalendar, CourseMap, SavedQuery, SignDetail
│     │   ├─ scan/               # SignMatcher(OCR 글자 → 간판), AiReading·AiQuota (v1.5, v1.10)
│     │   ├─ reminder/           # ReminderPolicy
│     │   ├─ dev/                # SampleProgress (디버그 메뉴·HTML과 같은 샘플)
│     │   ├─ swipe/              # SwipeDecider, DeckGeometry (제스처·더미 수학)
│     │   └─ l10n/               # LocaleResolver
│     ├─ port/                   # 아웃바운드 포트 (interface)
│     └─ application/            # 유스케이스 (포트를 조합하는 얇은 계층)
│  └─ src/testFixtures/kotlin/   # 가짜 어댑터 (FakeClock, InMemory*Repository …) — app 테스트도 재사용
│  └─ src/test/kotlin/           # 도메인·유스케이스 단위 테스트
├─ app/                          # :app  (Android application)
│  └─ src/main/java/com/signswipe/app/
│     ├─ di/                     # AppContainer (컴포지션 루트)
│     ├─ adapter/                # 아웃바운드 어댑터 (assets, 파일, MediaPlayer, TTS, WorkManager …)
│     ├─ ui/                     # 인바운드 어댑터: Compose 화면 + ViewModel
│     │   ├─ theme/ components/  # 디자인 시스템 (HTML 토큰)
│     │   ├─ navigation/
│     │   └─ splash/ onboarding/ home/ map/ session/ answer/ result/ saved/ detail/ progress/ settings/ help/(chart·credits) scan/ audio/ common/
│     └─ SignSwipeApp.kt         # Application → AppContainer 생성
│  └─ src/test/                  # Robolectric 어댑터 테스트, Compose UI 테스트
├─ content/  assets/signs/  voice_cache/gemini/   # 콘텐츠 단일 원본 (빌드 시 app assets로 복사)
└─ tools/                        # 프로토타입 빌드, 음성 다운로드, 문자열 생성
```

### 2.3 의존 방향
```
 ui(Compose, ViewModel) ──▶ application(UseCase) ──▶ domain
          │                         │
          │                         └──▶ port (interface) ◀── adapter(Android 구현)
          └──────────── di/AppContainer 가 어댑터를 만들어 유스케이스에 주입 ────────┘
```
- 금지: domain → port/application, core → Android, ui → adapter 직접 호출(단, 이미지 로딩처럼 순수 표시용은 예외로 Coil 사용 허용).
- 아키텍처 테스트(`ArchitectureTest`)가 `:core` 소스에 `android.`/`androidx.` import가 없는지, `domain` 패키지가 `port`/`application`을 import하지 않는지 검사한다.

### 2.4 포트 목록
| 포트 | 메서드 (요약) | 어댑터 (app) | 테스트 가짜 (testFixtures) |
|---|---|---|---|
| `ContentRepository` | `signs()`, `chart()`, `languages()`, `courses()`(v1.3), `ageProfiles()`(v1.9) | `AssetContentRepository` (assets JSON + DTO 매핑) | `FakeContentRepository` (테스트용 간판 목록) |
| `SettingsRepository` | `load(): Settings`, `save(Settings)` | `JsonSettingsRepository` | `InMemorySettingsRepository` |
| `ProgressRepository` | `loadAll(): Map<SignId, CardProgress>`, `saveAll(map)` | `JsonProgressRepository` | `InMemoryProgressRepository` |
| `StatsRepository` | `load(): Stats`, `save(Stats)` | `JsonStatsRepository` | `InMemoryStatsRepository` |
| `SessionRepository` | `load(): Session?`, `save(Session?)` | `JsonSessionRepository` | `InMemorySessionRepository` |
| `AppFlagsRepository` | `load(): AppFlags`, `save(AppFlags)` | `JsonAppFlagsRepository` | `InMemoryAppFlagsRepository` |
| `Clock` | `nowMillis(): Long`, `zone(): ZoneId` | `SystemClockAdapter` | `FakeClock` (시간 이동 가능) |
| `RandomSource` | `shuffle(list)` | `KotlinRandomSource` | `SeededRandom`, `IdentityShuffle` |
| `VoiceCatalog` | `has(voice, text)`, `availableVoices()` | `AssetVoiceCatalog` (manifest.json) | `FakeVoiceCatalog` |
| `ClipPlayer` | `play(voice, text, rate): PlayResult`, `stop()` | `MediaPlayerClipPlayer` | `FakeClipPlayer` (재생 기록) |
| `DeviceTts` | `isKoreanAvailable()`, `speak(text, rate): PlayResult`, `stop()` | `AndroidDeviceTts` | `FakeDeviceTts` |
| `ReminderScheduler` | `schedule(at: LocalTime)`, `cancel()` | `WorkManagerReminderScheduler` | `FakeReminderScheduler` |
| `Feedback` | `haptic()`, `sound(SoundCue)` | `AndroidFeedback` (Vibrator + AudioTrack 톤) | `FakeFeedback` |
| `AppLocale` | `current(): Lang?`, `apply(Lang)`, `deviceLanguageTags()` | `AppCompatAppLocale` | `FakeAppLocale` |
| `SignExplainer` (v1.10) | `explain(jpeg, lang, key): ExplainResult` | `GeminiSignExplainer`(+ `UrlConnectionPost`) | 테스트의 가짜 HTTP·`aiResult` |
| `AiKeyStore` (v1.10) | `get()`, `set(key)`, `clear()` | `KeystoreAiKeyStore` | `FakeAiKeys` |
| `AiUsageRepository` (v1.10) | `load(): AiUsage`, `save(AiUsage)` | `JsonAiUsageRepository` | `FakeAiUsage` |

카메라 OCR은 core 포트가 아니라 app 안의 `TextReader`(ML Kit `MlKitTextReader`) → 읽은 글자를 core `MatchScannedText`에 넘긴다(사진·카메라는 UI 계층에서만 다룸).

포트는 **필요해질 때 Phase에서 추가**한다. 미리 만들지 않는다(YAGNI).

### 2.5 유스케이스 (application)
| 유스케이스 | 입력 | 출력 | 관련 FR |
|---|---|---|---|
| `LoadAppState` | — | `AppSnapshot`(설정·진도·통계·세션·플래그) | FR-120 |
| `CompleteOnboarding` / `SelectTopics` | 선택 주제 | 저장 후 세션 시작 가능 여부 | FR-03, 04 |
| `GetHomeSummary` | — | `HomeSummary` | FR-10~16 |
| `StartSession` | `SessionMode` (Normal, Topic(cat), Practice, Saved(ids)) | `Session?` (비면 null) | FR-35~37 |
| `AnswerCard` | `Answer.Known/Unknown` | `AnswerOutcome`(다음 상태, 칭찬 종류, 끝났는지) | FR-32~34 |
| `PeekCard` | 뒤집기 여부 | 갱신된 세션 | FR-24 |
| `UndoLastAnswer` | — | 복원된 세션, 들어올 방향 | FR-38 |
| `FinishSession` | — | `SessionResult` | FR-39, 50~53 |
| `QuitSession` / `ResumeSession` | — | — | FR-39a |
| `ToggleSaved` | signId | 새 저장 상태 | FR-41, 63 |
| `GetSavedSigns` | 필터, 정렬 | 목록 | FR-60~62 |
| `GetSignDetail` | signId | 상세 + 통계 | FR-63 |
| `GetProgressStats` | 보여 줄 달(null = 이번 달) | `ProgressStats`(학습 캘린더 `CalendarMonth`, TOP 3 `PodiumEntry`, 빈 상태) | FR-73, 190, 191 |
| `UpdateSettings` | 변경 함수 | 저장된 Settings (+ 부수효과: 알림 예약, 언어 적용) | FR-80~89 |
| `ResetProgress` | — | — | FR-93 |
| `Pronounce` | text, manual/auto | `PronounceResult`(Played(voice), NeedsTtsInstall, Skipped) | FR-100~104 |
| `ShouldNotifyToday` / `RunDailyReminder` | — | Boolean / 알림 | FR-110~112 |
| `GetActiveSession` | — | 진행 중 세션(끝난 세션은 결과로) | FR-39a |
| `CompleteOnboarding` | 주제 | — (온보딩 1단계 나이는 `UpdateSettings(SettingsChange.Age)`) | FR-03, 04, 170 |
| `SyncLanguage` | 기기·저장 언어 | 적용된 Lang | LR-01, 02 |
| `MatchScannedText` (v1.5) | OCR 글자 | 맞는 간판 최대 3 | FR-140~142 |
| `GetAgeRecommendation` (v1.9) | — | 연령대 추천 코스(없으면 null) | FR-172 |
| `ExplainWithAi` / `GetAiStatus` / `UpdateAiKey` (v1.10) | 사진·언어 / — / 키 | 답·남은 횟수·키 저장 | FR-180~182 |
| `LoadSampleProgress` | — | 디버그 샘플 | FR-124 |

### 2.6 도메인 모델 (핵심 타입)
```kotlin
@JvmInline value class SignId(val value: String)
@JvmInline value class Lang(val code: String) { companion object { val EN = Lang("en"); val JA = Lang("ja"); val ZH = Lang("zh"); val ZH_TW = Lang("zh-TW"); fun of(tag: String): Lang /* zh+TW·HK·MO·Hant → ZH_TW */ } }
enum class Category(val key: String, val emoji: String) { FOOD, TRANSPORT, SHOPPING, HEALTH, SERVICE, PUBLIC, SIGHTS, LOCAL /* v1.3 지역 */ }
data class SignText(val reading: String, val meaning: String, val description: String, val tip: String)
data class Sign(val id: SignId, val hangul: String, val romanization: String, val pronunciation: String,
                val category: Category, val difficulty: Int, val image: String, val targetBox: Box,
                val l10n: Map<Lang, SignText>, val credit: ImageCredit) {
    fun text(lang: Lang): SignText   // lang → en → 빈 값 (LR-04)
}
data class CardProgress(val box: Int = 0, val next: Long = 0, val seen: Int = 0, val known: Int = 0,
                        val unknown: Int = 0, val mastered: Boolean = false, val saved: Boolean = false, val savedAt: Long = 0)
enum class CardKind { NEW, REVIEW, AGAIN }
data class QueueItem(val id: SignId, val kind: CardKind)
data class Session(val queue: List<QueueItem>, val index: Int, val flipped: Boolean, val results: Map<SignId, Answer>,
                   val seenCount: Map<SignId, Int>, val missed: List<SignId>, val mastered: List<SignId>,
                   val last: UndoRecord?, val hintsLeft: Int, val combo: Int, val best: Int)
data class Settings(val lang: Lang, val sessionSize: Int = 10, val highlight: Boolean = true, val showReading: Boolean = true,
                    val topics: Set<Category> = emptySet() /* empty = all */, val sound: Boolean = true, val autoPlay: Boolean = true,
                    val voice: Voice = Voice.TYPECAST, val rate: Float = 0.75f, val reminder: Boolean = false,
                    val reminderTime: LocalTime = LocalTime.of(20, 0), val ageGroup: AgeGroup = AgeGroup.UNSET /* v1.9 */)
data class Course(val id: String, val region: String, val signIds: List<SignId>, val l10n: Map<Lang, CourseText>, val rank: Int,
                  val visitShare: Double?, val kind: CourseKind /* REGION, SPOT */, val icon: String, val pin: GeoPoint?)  // v1.3, v1.7, v1.11
data class Stats(val streak: Int = 0, val lastDoneDay: LocalDate? = null, val sessions: Int = 0,
                 val days: Map<LocalDate, Int> = emptyMap(), val doneDays: Set<LocalDate> = emptySet())
```
- 모든 도메인 타입은 **불변**. 상태 변경은 새 값을 돌려주는 함수로만(`SessionEngine.answer(session, progress, answer, now) → Transition`).
- 시간은 epoch millis + `ZoneId`로 받고 날짜 키는 `LocalDate`(기기 시간대 자정 기준, FR-39b).

### 2.7 핵심 도메인 컴포넌트 (HTML 로직 이식)
| 컴포넌트 | 책임 | HTML 원본 |
|---|---|---|
| `LeitnerPolicy` | 간격표 {0:0,1:0,2:1,3:3,4:7,5:21}일, known/unknown 적용, 엿보기 규칙 | `INTERVAL`, `commitSwipe` |
| `QueueBuilder` | 일반/주제/연습/저장 큐 생성, 새 카드 10장 제한 | `buildQueue` |
| `SessionEngine` | 판정 적용, AGAIN 재삽입(i+6, 최대 2회), 결과·오답·마스터·콤보, Undo 레코드 | `commitSwipe`, `undo` |
| `StreakPolicy` | 세션 완료 시 연속일 계산, 완료일 기록 | `finishSession` |
| `HomeSummaryCalculator` | 복습/새 카드 수, 시작 버튼 장수, 예상 분, 인사말 상태, 미리보기 3장 | `counts`, `VIEWS.home` |
| `ProgressCalculator` | 마스터/학습 중/새 카드, (기록용) 최근 7일·주제별 비율, v1.11 학습 캘린더·TOP 3를 묶어 `ProgressStats`로 | `overall`, `VIEWS.progress` |
| `StudyCalendar` (v1.11) | 월요일 시작 달력(앞 빈칸, 공부한 날·끝낸 날·오늘·미래, 다음 달 막기), TOP 3 단상(known↓, unknown↑, 콘텐츠 순) | (앱 전용) |
| `CourseMap` (v1.11) | 코스 핀 위경도 → 전국/서울/부산 상자 안 0..1 좌표, 각 목록 1~3위 표시 | (앱 전용) |
| `SignMatcher` (v1.5) | OCR 글자에서 한글만 → 포함·○○집·자모 거리(8자모당 1개)로 간판 찾기 | (HTML은 표본) |
| `AiQuota` (v1.10) | 하루 5회, 캐시 50, 한글만 남긴 캐시 키 | (앱 전용) |
| `ResultCalculator` | 정답률, 좋음(≥70%) 판정 | `VIEWS.result` |
| `SavedQuery` | 필터·정렬(recent/az/hard) | `VIEWS.wordbook` |
| `HangulDecomposer` | 음절 → 초·중·종성 | `decompose` |
| `SwipeDecider` | (dx, dy, vx, 시간, 폭) → Tap / Settle / Fly(Left/Right) | `bindDeck.up` |
| `DeckStack` | 단계(0~3)와 진행률(0~1) → (translateY dp, scale, rotation°, 흰막 %) | `STACK`, `stackT` |
| `DragVisuals` | dx → 회전(±15°), 도장 불투명도, 버튼 배율 | `paint` |
| `LocaleResolver` | 기기 언어·저장값 → 지원 언어 (ja면 ja, zh면 zh, 나머지 en) | `settings.lang` 초기값 |
| `ReminderPolicy` | 다음 알림 시각, 오늘 완료 시 건너뜀 | (앱 전용) |

---

## 3. 의존성 주입 (DI)

### 3.1 결정: 수동 생성자 주입 + 컴포지션 루트
- **모든 클래스는 의존성을 생성자로 받는다.** 클래스 안에서 `new`하거나 싱글턴(`object`)·서비스 로케이터로 꺼내 쓰지 않는다(순수 함수 `object`는 예외).
- 조립은 한 곳: `AppContainer`(Application이 1개 생성). ViewModel은 `ViewModelProvider.Factory`(`viewModelFactory { initializer { … } }`)로 컨테이너에서 유스케이스를 받는다.
- Hilt/Koin을 쓰지 않는 이유: 그래프가 작고(포트 17개), 어노테이션 처리 없이 빌드가 빠르며, 테스트에서 컨테이너 일부만 가짜로 바꾸기 쉽다. 생성자 주입만 지키면 나중에 Hilt로 옮기는 비용이 작다.

```kotlin
class AppContainer(private val context: Context, overrides: Overrides = Overrides()) {
    val clock: Clock = overrides.clock ?: SystemClockAdapter()
    val content: ContentRepository by lazy { overrides.content ?: AssetContentRepository(context.assets) }
    private val store by lazy { JsonFileStore(File(context.filesDir, "state")) }
    val settingsRepo: SettingsRepository by lazy { overrides.settings ?: JsonSettingsRepository(store) }
    // … 나머지 포트
    val startSession by lazy { StartSession(content, settingsRepo, progressRepo, sessionRepo, clock, random) }
    // … 나머지 유스케이스
}
```
- 테스트: `AppContainer(context, Overrides(clock = FakeClock(...), …))`로 UI 테스트에서 시간·저장을 가짜로 바꾼다.
- 코루틴: 유스케이스는 `suspend`, 디스패처는 `DispatcherProvider` 포트로 주입(테스트에서 `StandardTestDispatcher`).

### 3.2 ViewModel 규칙
- 입력: 사용자 동작을 `onAction(XAction)` 하나로 받는다(단방향 데이터 흐름).
- 출력: `StateFlow<XUiState>`(화면 상태) + `Flow<XEffect>`(토스트, 이동, 소리 같은 1회성 효과).
- 화면은 `XRoute`(ViewModel 연결)와 `XScreen(state, onAction)`(상태 없는 컴포저블)으로 나눈다. UI 테스트는 `XScreen`에 상태를 넣어 검사한다.

---

## 4. 화면 구현 설계 (HTML → Compose)

### 4.1 디자인 시스템 (`ui/theme`, `ui/components`)
| HTML | Compose |
|---|---|
| `:root` 토큰 | `Palette`(언어별 `LangTheme` SKY·SAKURA·LANTERN + 공통 색), `SignSwipeTypography`, `Dimens` — v1.8부터 `docs/REDESIGN_V2.md` §2 값 |
| 배경 | v1.8: 흰 바탕 + 8dp 회색 띠(`Dimens.band`), 1dp 헤어라인. 점 무늬·딱딱한 그림자(`popShadow`)는 `HARD_SHADOWS = false`로 끔 |
| `.btn3d` | `PopButton(style = Mint/Cyan/CoralOutline/Ghost/Danger/Disabled)` — v1.8: 평평한 면(높이 52, 모서리 14), 포인트 색 + 흰 글자 또는 회색 면, 누르면 투명도 |
| `.iconbtn`, `.pill`, `.chip`, `.card`, `.switch`, `.seg` | `PopIconButton`, `StreakPill`, `PopChip`(검정/회색 알약), `PopCard`, `PopSwitch`, `SegmentedTabs`(밑줄 탭) |
| 설정 행 | `SettingRow(icon = RowIcon)` + `RowIconBadge`(30dp 색 사각형) + `RowChevron`(스위치와 끝선 맞춤), `SettingsHeader(emoji, title)` — v1.11 |
| `.toast` | `ToastHost` (CompositionLocal, 1.8초) |
| `.dialog`, choiceDialog | `PopDialog`, `ChoiceDialog` |
| `.tabs` | `BottomTabs` |
| `.vswitch` | `VoiceSwitch` |
| `.empty` | `EmptyState` |

### 4.2 세션 화면 구조
```
SessionRoute (ViewModel: SessionViewModel)
└─ SessionScreen(state, onAction)
   ├─ SessionTopBar(progress, combo, soundOn)
   ├─ Deck
   │   ├─ BehindCard × min(3, 남은 수)  ← DeckStack.transform(level, dragProgress)
   │   └─ TopCard (pointerInput: SwipeGestureDetector → SwipeDecider)
   │        ├─ CardFront(photo, highlight box, badge, meta, credit) / CardBack(...)   ← graphicsLayer rotationY
   │        └─ Stamp(Yes/No, alpha = DragVisuals)
   ├─ Hint (hintsLeft > 0)
   ├─ ActionButtons(NotYet, Undo, CanRead)  ← DragVisuals.buttonScale
   ├─ FlashMessage (칭찬/콤보)
   └─ AnswerSheet (ModalBottomSheet 대신 자체 구현: 막 + 사진 띠 + 시트, 드래그 닫기 100dp)
```
- 제스처: `awaitEachGesture`로 down/move/up을 받아 `VelocityTracker`로 속도 측정, `SwipeDecider`에 넘긴다. 애니메이션 값은 `Animatable`(offsetX/Y, rotation)로 관리하고, 판정 확정 후에만 `onAction(Answer)`를 보낸다.
- 날아가는 애니메이션(260ms)이 끝난 뒤 ViewModel이 상태를 바꾸고, 다음 카드는 뒤 카드 위치(`DeckStack(1,0)`)에서 제자리로 들어온다. Undo는 날아간 방향 화면 밖(±폭×1.6, ±20°)에서 들어온다.
- 모션 줄이기: `Settings.Global.ANIMATOR_DURATION_SCALE == 0`이면 `MotionPolicy.reduced = true` → 페이드만.

### 4.3 화면별 ViewModel 상태 (요약)
| 화면 | UiState 핵심 필드 |
|---|---|
| Home | greeting(First/Back/Done), hero(previews, mode(Start n / Continue n left / Practice), minutes, doneToday), overall(m,l,n) — 인사말 바로 아래 표시, topicTiles[8], streak, forYou(연령대 추천), courses(지역·명소). `week`는 core에 남아 있으나 v1.11부터 화면에서 쓰지 않음 |
| Session | cards(top + behind[≤3]), flipped, highlightOn, showReading, kind, progressFraction, combo, hintVisible, undoEnabled, sheet(open, sign, playing), soundOn |
| Result | good, read, notYet, accuracy, streakCard(from,to)?, missed[] |
| Saved | filter, sort, items[], anySaved |
| Detail | sign, saved, level, seen, next(Mastered/Today/Date/NotStudied), accuracy |
| Progress | month(CalendarMonth: 월, 앞 빈칸, days[], hasPrev/hasNext, studiedDays), streak, podium[≤3], empty — ViewModel은 보고 있는 달을 기억(`showMonth`) |
| Map (v1.11) | 필터(All/Regions/Spots), 선택한 코스 id — 핀은 `CourseMap.layout(courses)` |
| Scan (v1.5·v1.10) | ScanUi(Idle/Reading/Done/NoPermission…), AiUi(Hidden/Ready/Asking/Answered) |
| Categories (v1.11) | step(0 나이 / 1 주제), age(null = 아직 안 고름), selected topics |
| Settings | settings, availableVoices, versionName |

### 4.4 내비게이션
- `NavHost` 라우트: `splash`, `onboarding?fromSettings={bool}`, `categories`(안에서 나이 → 주제 2단계, 뒤로가기는 `BackHandler`), `home`, `map`(v1.11), `scan`(v1.5), `session`, `result`, `saved`, `detail/{id}?from={saved|result|scan|progress}`, `progress`, `settings`, `chart`, `topics`, `credits` (PRD §12.2).
- 탭 이동은 `launchSingleTop + restoreState`, 탭 간 이동 시 홈을 스택 바닥으로 유지(FR-122).
- 대화상자는 라우트가 아니라 화면 상태(`dialog: DialogState?`)로 관리한다(회전·프로세스 종료 시 사라져도 무방).

---

## 5. 데이터·저장 설계

### 5.1 콘텐츠 → assets
`app/build.gradle.kts`의 `copyContent` 작업이 빌드 때 저장소 루트의 원본을 `app/build/generated/assets/content`로 복사하고 `sourceSets.main.assets`에 추가한다.
| 원본 | assets 경로 |
|---|---|
| content/signs.json, hangul_chart.json, locales.json, courses.json, age_profiles.json, strings.json | content/ |
| assets/signs/*.webp | signs/ |
| voice_cache/gemini/* (저장소에 포함) | voice/gemini/ |
| voice_cache/typecast/* (있을 때만, git 제외) | voice/typecast/ |

### 5.2 사용자 상태 파일
- 위치: `filesDir/state/{settings,progress,stats,session,app,ai}.json`, 각 파일 `{"schemaVersion":1, …}`. `ai.json`(v1.10 AI 사용 기록)과 Keystore 키는 백업 제외.
- `JsonFileStore`: `AtomicFile`로 쓰기(임시 파일 → fsync → rename), 읽기 실패·역직렬화 실패 시 `<name>.corrupt-<time>`으로 옮기고 기본값 반환(FR-121).
- DTO(`@Serializable`)는 adapter 패키지에만 있다. 도메인 ↔ DTO 매퍼는 왕복 테스트로 검증.
- 저장 시점: 판정·Undo·설정 변경·저장 토글 직후(ViewModel이 유스케이스 호출 → 유스케이스가 저장소 저장). 쓰기는 IO 디스패처의 단일 직렬 큐(`Mutex`)로 순서를 보장.
- 스키마가 바뀌면 `Migrations`에서 버전별 변환 함수를 추가하고 테스트한다.

---

## 6. 다국어 설계

### 6.1 문자열 (UI)
- **단일 원본**: `content/strings.json` (en, ja, zh, zh-TW — 각 279키, zh-TW는 `tools/gen_zh_tw.py`가 zh에서 생성). HTML 프로토타입과 앱이 같은 파일을 쓴다. 기존 서식을 지키려고 키는 줄 단위로 넣는다(json.dump로 다시 쓰지 않음).
- `tools/gen_android_strings.py`가 `app/src/main/res/values/strings.xml`, `values-ja`, `values-zh`, `xml/locales_config.xml`을 생성해 커밋한다. 문구 안 줄바꿈은 `\n`으로 옮긴다(v1.11).
  - 키 변환: `home.hero.cardsLeft` → `home_hero_cardsLeft`
  - 자리표시자: `{n}`→`%1$d`(숫자), `{t}`,`{d}`,`{voice}`,`{model}`→`%1$s`… (키마다 순서 고정), `{one,other}` → `<plurals>`
  - 이스케이프: `'` → `\'`, `&`, `<`, `@`, `?` 처리
- `StringsSyncTest`(JVM 테스트): strings.json을 다시 변환한 결과와 커밋된 xml이 같은지 확인 → 원본만 고치고 생성을 잊으면 테스트 실패.
- `StringsCompletenessTest`: 모든 언어가 en과 같은 키 집합, 같은 자리표시자, 빈 문자열 없음.
- 코드에서 문구: Compose `stringResource(R.string.x)` / `pluralStringResource`. ViewModel은 문자열을 만들지 않고 `UiText`(리소스 ID + 인자)를 내보낸다 → JVM 테스트에서 언어와 무관하게 검증.

### 6.2 콘텐츠 (간판·자모표)
- `Sign.text(lang)`: `l10n[lang] ?: l10n[EN] ?: SignText.EMPTY`. 화면은 빈 필드를 숨긴다.
- 읽기 보조(`showReading`): `SignText.reading` — en·zh는 로마자, ja는 가타카나. 실제 발음 `[ ]`은 공통.
- 자모표: `ChartRow.reading[lang] ?: reading[EN]`.

### 6.3 언어 선택과 적용
- 지원 언어 목록: `content/locales.json` (`["en","ja","zh"]`). 코드에 언어 분기(`if (lang == ja)`)를 두지 않는다. 언어별로 달라지는 것은 데이터와 리소스뿐.
- `LocaleResolver.resolve(saved: Lang?, device: List<Locale>, supported)`: 저장값 우선 → 기기 언어 목록 중 첫 지원 언어 → en.
- 적용: `AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(code))` (Android 13+는 시스템 앱 언어와 연동, `locales_config.xml` 제공). 설정 화면의 언어 변경도 같은 경로 → Activity 재생성 후 상태 복원.
- 날짜: `DateTimeFormatter.ofLocalizedPattern`/`DateFormat.getBestDateTimePattern(locale, "MMMd")`.

### 6.4 문화 맞춤 작성 규칙 (직역 금지)
| 규칙 | en | ja | zh(간체, v1.4) |
|---|---|---|---|
| 말투 | 짧고 친근한 2인칭, 축약 허용 | です/ます 기본, 칭찬·응원은 친근체(いいね!, その調子!) | 친근한 "你", 짧은 구어체(读得出、还不会) |
| 비유 | 영어권 생활 비유(food truck, sauna) | 일본 생활 비유(スーパー銭湯, 着物レンタル, 屋台, コンビニ) | 중국어로 익숙한 말로 풀어 씀(찜질방 → 汗蒸房·“汗蒸幕”, 포장마차 → 路边帐篷酒摊) |
| 학습 팁 | 영어 발음·외래어 비교 | **한자어 연결**(化粧室, 市場, 免税店), パッチム 용어 | **한자어 연결**(药局, 市场), 收音 용어 |
| 읽기 보조 | Revised Romanization | 가타카나 근사 | Revised Romanization |
| 정렬 이름 | A–Z (Hangul) | 가나다順 | 韩文字母顺序 |
| 금지 | 번역 투, 한국어 어순 그대로 | 機械翻訳調, 不自然な敬語の混在 | 翻译腔, 일본어 가나·`・` 섞임(L10nTest LR-12) |
- 새 문구는 en을 먼저 쓰고 ja·zh를 "같은 의도"로 새로 쓴다. 리뷰 시 PRD §9.4 체크리스트 통과가 필수.

### 6.5 확장
새 언어 = `locales.json` + `strings.json` 블록 + 간판 `l10n` 블록 + 자모 `reading` → 생성 스크립트 실행 → 테스트 통과. 코드 수정 없음(`LanguageExtensionTest`가 가짜 언어 "xx"를 넣어 코드 경로가 일반화돼 있는지 검사).

---

## 7. 테스트 설계

### 7.1 테스트 피라미드와 도구
| 층 | 비율 | 위치 | 도구 |
|---|---|---|---|
| 도메인 단위 | 60% | core/src/test | JUnit 4, kotlin.test, kotlinx-coroutines-test |
| 유스케이스 | 15% | core/src/test | 가짜 포트(testFixtures) |
| 어댑터 | 10% | app/src/test | Robolectric (assets, 파일, TTS 가용성, WorkManager test) |
| UI(Compose) | 15% | app/src/test | Compose UI Test + Robolectric (에뮬레이터 없이 JVM에서 실행) |
- 모의 객체 라이브러리(Mockito) 대신 **손으로 만든 가짜**를 쓴다. 가짜는 testFixtures에 두고 계약 테스트(`*ContractTest`)로 실제 어댑터와 같은 동작을 보장한다(예: `ProgressRepositoryContract`를 InMemory·Json 두 구현에 모두 실행).
- 명령: `./gradlew test`(전체), `./gradlew :core:test`(빠른 피드백), `./gradlew koverVerify`(커버리지: core ≥ 90%, 전체 ≥ 70%).

### 7.2 TDD 작업 규칙 (구현 시 준수)
1. **Red**: 요구사항(FR/LR ID)에서 테스트 케이스를 먼저 쓰고 실패를 확인한다. 테스트 이름에 ID를 넣는다: ``fun `FR-33 unknown card reappears five cards later`()``.
2. **Green**: 테스트를 통과하는 가장 단순한 코드.
3. **Refactor**: 중복 제거·이름 정리, 테스트는 계속 통과.
4. 버그를 고칠 때는 버그를 재현하는 테스트를 먼저 추가한다.
5. Phase 종료 조건: `./gradlew test` 전체 통과 + 새 코드에 테스트 존재 + 커밋. 이어서 Phase 코드 리뷰(§9) → 수정 → 테스트 → 커밋.

### 7.3 테스트 케이스 카탈로그
> 형식: ID · 대상 · Given / When / Then. 경계값·예외·회귀 케이스를 포함한다. 구현 시 이 목록을 최소 기준으로 삼고 더 추가한다.

#### A. Leitner·출제 (LeitnerPolicy, QueueBuilder)
| ID | Given | When | Then |
|---|---|---|---|
| TC-L01 | box 0, 엿보지 않음 | Known | box 1, next = now + 0일 |
| TC-L02 | box 1 | Known | box 2, next = now + 1일 |
| TC-L03 | box 2/3/4 | Known | box 3/4/5, next = +3/+7/+21일 |
| TC-L04 | box 5 | Known(엿보지 않음) | mastered = true, box 5 유지, 세션 마스터 목록에 추가 |
| TC-L05 | box 3, 엿봄 | Known | box 3 유지, next = +3일, known+1 |
| TC-L06 | box 4, mastered=false | Unknown | box 1, next = now, unknown+1 |
| TC-L07 | mastered=true(연습 세션) | Unknown | mastered=false, box 1 |
| TC-L08 | 새 카드 15장, 세션 15 | 일반 큐 | 새 카드 10장만(새 카드 상한) |
| TC-L09 | 복습 3(next 순서 섞임), 새 5, 세션 5 | 일반 큐 | 복습 3(next 오름차순) + 새 2(난이도→ID 순) |
| TC-L10 | 복습 12, 세션 10 | 일반 큐 | 복습 10, 새 0 |
| TC-L11 | 미래 next인 카드, mastered 카드 | 일반 큐 | 둘 다 제외 |
| TC-L12 | 주제=[FOOD] | 일반 큐 | FOOD 카드만 |
| TC-L13 | 주제 학습(HEALTH) + 설정 주제 [FOOD] | 주제 큐 | HEALTH만(설정 무시) |
| TC-L14 | 본 카드 4장 | 연습 큐(세션 10) | 4장, 모두 REVIEW, 셔플(시드 고정) |
| TC-L15 | 저장 3장(1장은 미학습) | 저장 큐 | 3장, 미학습은 NEW |
| TC-L16 | 학습 대상 0 | 일반 큐 | 빈 큐 → StartSession null |
| TC-L17 | 새 카드 난이도 동률 | 일반 큐 | ID 오름차순 |

#### B. 세션 엔진 (SessionEngine)
| ID | Given | When | Then |
|---|---|---|---|
| TC-S01 | 10장 큐, index 2 | Unknown(첫 등장) | index+6 위치에 AGAIN 삽입, 큐 11장 |
| TC-S02 | index 8, 큐 10장 | Unknown | 큐 끝(10)에 삽입(넘지 않음) |
| TC-S03 | 같은 카드 두 번째 등장 | Unknown | 재삽입 없음(최대 2회) |
| TC-S04 | 같은 카드 2회 오답 | — | missed에 1번만 |
| TC-S05 | 첫 등장 Unknown → AGAIN에서 Known | 결과 | results[id] = Known(마지막 결과) |
| TC-S06 | combo 2, 엿보지 않음 | Known | combo 3, best 3, 칭찬 = Combo(3) |
| TC-S07 | combo 2, 엿봄 | Known | combo 0, 칭찬 없음 |
| TC-S08 | combo 4 | Unknown | combo 0, best 4 유지 |
| TC-S09 | hintsLeft 3 | 판정 3번 | hintsLeft 0, 이후 음수 아님 |
| TC-S10 | 마지막 카드 | Known | isFinished = true |
| TC-S11 | 판정 | — | stats.days[오늘] +1 |
| TC-S12 | flipped=true | 판정 후 | 다음 카드 flipped=false |
| TC-S13 | 칭찬 순환 | Known 연속 1,2 | Nice!(combo%3=1)… HTML과 같은 인덱스 |

#### C. Undo
| ID | Given | When | Then |
|---|---|---|---|
| TC-U01 | 판정 없음 | Undo | 변화 없음, undoEnabled=false |
| TC-U02 | Known 직후 | Undo | 진도 스냅샷 복원(box·next·seen·known), index 복귀, 들어올 방향 RIGHT |
| TC-U03 | Unknown(재삽입) 직후 | Undo | 재삽입 카드 제거, missed에서 제거, 방향 LEFT |
| TC-U04 | box5 Known으로 mastered 직후 | Undo | mastered=false, 세션 마스터 목록에서 제거 |
| TC-U05 | 같은 카드 두 번째 판정 후 | Undo | results가 첫 판정 결과로 복원 |
| TC-U06 | Undo 직후 | Undo 다시 | 변화 없음(1단계만) |
| TC-U07 | 판정으로 days[오늘]=5 | Undo | 4 (0 미만 없음) |
| TC-U08 | combo/best 변경 후 | Undo | 판정 전 combo/best |
| TC-U09 | 자정을 넘긴 뒤 Undo | Undo | 판정했던 날짜의 days에서 1 감소 |

#### D. 연속일·통계 (StreakPolicy, ProgressCalculator, HomeSummary, Result)
| ID | Given | When | Then |
|---|---|---|---|
| TC-T01 | streak 0, 처음 | 세션 완료 | streak 1, streakUp |
| TC-T02 | 어제 완료, streak 4 | 오늘 첫 완료 | streak 5 |
| TC-T03 | 그저께 완료 | 오늘 완료 | streak 1 |
| TC-T04 | 오늘 이미 완료 | 다시 완료 | streak 그대로, streakUp=false, sessions+1 |
| TC-T05 | 23:59 시작, 00:01 완료 | 완료 | 완료 시각의 날짜 기준 |
| TC-T06 | 시간대 변경(서울→도쿄) | 날짜 계산 | 현재 기기 시간대 기준 |
| TC-T07 | 읽음 7, 아직 3 | 결과 | 70%, good=true |
| TC-T08 | 읽음 6, 아직 3 | 결과 | 67%, good=false |
| TC-T09 | 판정 0(이론상) | 결과 | 0%, 0으로 나누기 없음 |
| TC-T10 | 복습 3, 새 15, 세션 10 | 홈 | reviews 3, news 10, start 10장, 약 3분 |
| TC-T11 | 복습 0, 새 0 | 홈 | Done 상태, Practice 버튼 |
| TC-T12 | 진행 중 세션 | 홈 | Continue, 남은 장수 = 큐 길이 - index |
| TC-T13 | 오늘 월요일이 아닌 날 | 주간 행 | 월요일 시작 7칸, 오늘 표시 (core `HomeSummary.week`, v1.11부터 화면 미사용 — 화면은 TC-T20 캘린더) |
| TC-T14 | 최근 7일 기록 [0,3,0,8,0,0,2] | 막대 | 높이 = n / max(5, 8) |
| TC-T15 | FOOD 8장 중 마스터 2, 학습 중 3 | 주제별 | 5/8, 비율 0.25/0.375 |
| TC-T20 | 2026-10, 5일 4장·끝냄, 오늘(21일) 2장 | 학습 캘린더 | 앞 빈칸 3(1일 목요일), 31칸, 5일 done, 21일 studied·today, 22일 future, 공부한 날 2 (StudyCalendarTest) |
| TC-T21 | 이번 달 / 지난달 | 캘린더 이동 | 이번 달은 hasNext=false, 지난달은 true, 2026-06은 앞 빈칸 0 |
| TC-T22 | known 6·3·3·1, unknown 3·0·1·0 | TOP 3 단상 | 6 → 3(덜 틀린 쪽) → 3 순, known 0인 간판 제외 |
| TC-T23 | 서울 지역·명동·해운대·우도 핀 | CourseMap | 지역은 전국, 명동 → 서울 상자, 해운대 → 부산 상자, 우도 → 전국, 각 목록 1~3위 hot, 핀 없는 코스 제외, 한국 밖 좌표 거부 (CourseMapTest) |

#### E. 저장·상세·설정
| ID | Given | When | Then |
|---|---|---|---|
| TC-V01 | 저장 3장 savedAt 다름 | 정렬 recent | savedAt 내림차순 |
| TC-V02 | 저장 3장 | 정렬 az | 한글 가나다순(Collator ko) |
| TC-V03 | unknown 동률 | 정렬 hard | unknown 내림차순, 동률은 가나다 |
| TC-V04 | 필터 FOOD, FOOD 저장 0 | 목록 | 빈 목록 + anySaved=true |
| TC-V05 | 미학습 카드 | 상세 | Next = NotStudied |
| TC-V06 | next ≤ now | 상세 | Today |
| TC-V07 | 저장 토글 | 두 번 | saved false, savedAt 갱신 |
| TC-V08 | 주제 2개 선택 중 | 1개 끄기 → 마지막 끄기 | 마지막은 거부(LastTopic 오류) |
| TC-V09 | 7개 모두 켬 | 저장 | topics = 빈 집합(All) |
| TC-V10 | 초기화 | ResetProgress | 학습 상태·통계·세션 삭제, saved/savedAt 유지 |
| TC-V11 | 알림 켬 20:00 | UpdateSettings | scheduler.schedule(20:00) 1회 |
| TC-V12 | 알림 끔 | UpdateSettings | scheduler.cancel() |
| TC-V13 | 오늘 완료 | ShouldNotifyToday | false |

#### F. 한글·제스처·더미
| ID | Given | When | Then |
|---|---|---|---|
| TC-H01 | "약" | 분해 | ㅇ, ㅑ, ㄱ |
| TC-H02 | "카" (받침 없음) | 분해 | ㅋ, ㅏ |
| TC-H03 | "닭" (겹받침) | 분해 | ㄷ, ㅏ, ㄺ |
| TC-H04 | "A", "ㄱ", " " | 분해 | null(음절 아님) |
| TC-H05 | "가"(AC00), "힣"(D7A3) | 분해 | 경계값 정상 |
| TC-G01 | dx 7, dy 7, 299ms | 판정 | Tap |
| TC-G02 | dx 8 또는 300ms | 판정 | Tap 아님 |
| TC-G03 | 폭 300, dx 90 | 판정 | Fly Right (30% 경계 포함) |
| TC-G04 | dx 89, vx 0 | 판정 | Settle |
| TC-G05 | dx 21, vx 1000 | 판정 | Fly Right |
| TC-G06 | dx 20, vx 1500 | 판정 | Settle(|dx| > 20 필요) |
| TC-G07 | dx -30, vx +1200 | 판정 | Settle(방향 불일치) |
| TC-G08 | dx = 폭 | 회전 | 15°, 2폭에서도 15°(제한) |
| TC-G09 | dx = 0.15폭 | 도장/버튼 | pr 0.5, 해당 도장 0.5, 버튼 1.075 |
| TC-G10 | level 1, pr 0 / 1 | 더미 | (14, .95, -2) / (0, 1, 0) |
| TC-G11 | level 3, pr 0.5 | 더미 | (33, .875, 0.75) |
| TC-G12 | 남은 카드 2 | 더미 | 뒤 카드 1장만 |

#### G. 저장소·콘텐츠·음성·알림 어댑터
| ID | Given | When | Then |
|---|---|---|---|
| TC-A01 | 파일 없음 | load | 기본값 |
| TC-A02 | 저장 → 새 인스턴스 load | 왕복 | 같은 값(모든 필드) |
| TC-A03 | 깨진 JSON | load | 기본값 + `.corrupt-*` 백업 파일 |
| TC-A04 | 쓰기 중 예외(가짜 파일시스템) | save | 이전 파일 보존 |
| TC-A05 | schemaVersion 1 파일 | load(현재 2) | 마이그레이션 적용 |
| TC-A06 | 실제 assets signs.json | parse | 105장(v1.14.1: 실제 간판만, 주제마다 6장 이상, 합성 패널 0장), 모든 id 고유, 이미지 파일 존재, target_box 0~1 |
| TC-A07 | 모든 간판 | l10n | en·ja 모두 meaning/reading 비어 있지 않음 |
| TC-A08 | category 문자열 오류 | parse | 명확한 예외(ContentFormatException) |
| TC-A09 | Gemini manifest | has("약국") | true, 파일 존재 |
| TC-P01 | 선택 Typecast, 파일 없음 | Pronounce | Gemini 아님, **기기 TTS로 대체**(PRD FR-102) |
| TC-P02 | 선택 Gemini, 파일 있음 | Pronounce | ClipPlayer(gemini, rate 0.75) |
| TC-P03 | 클립 재생 실패 | Pronounce | 기기 TTS로 대체 |
| TC-P04 | TTS 한국어 없음, manual, 처음 | Pronounce | NeedsTtsInstall(대화상자) |
| TC-P05 | TTS 한국어 없음, manual, 두 번째 | Pronounce | TtsUnavailable(토스트) |
| TC-P06 | sound=false, auto | Pronounce | Skipped(재생 없음) |
| TC-P07 | sound=false, manual | Pronounce | 재생 |
| TC-P08 | 재생 중 새 요청 | Pronounce | 이전 stop 후 재생 |
| TC-R01 | 지금 19:00, 알림 20:00 | 다음 시각 | 오늘 20:00 |
| TC-R02 | 지금 21:00 | 다음 시각 | 내일 20:00 |
| TC-R03 | 서머타임 전환일 | 다음 시각 | 해당 지역 시각 기준 정확 |

#### H. 다국어
| ID | Given | When | Then |
|---|---|---|---|
| TC-I01 | strings.json | 키 비교 | ja·zh·zh-TW 키 집합 = en 키 집합 |
| TC-I02 | 같은 키 | 자리표시자 | en·ja·zh 자리표시자 집합 일치 |
| TC-I03 | strings.json | 생성 결과 | 커밋된 strings.xml과 동일(동기화) |
| TC-I04 | 기기 [ja-JP] | resolve | ja |
| TC-I05 | 기기 [ko-KR, ja-JP] | resolve | ja(목록 중 첫 지원 언어) |
| TC-I06 | 기기 [fr-FR] | resolve | en |
| TC-I07 | 저장값 en, 기기 ja | resolve | en(사용자 선택 우선) |
| TC-I08 | 간판 l10n에 "xx" 없음 | text(xx) | en 값 |
| TC-I09 | 가짜 언어 xx 추가 | 앱 경로 | 코드 수정 없이 목록·문자열·콘텐츠 표시 |
| TC-I10 | ja 화면 | 렌더 | 설정 라벨 "読みがな(カタカナ)を表示", 읽기 보조 가타카나 |
| TC-I11 | en, n=1/2 | 복수형 | "1 card left" / "2 cards left" |
| TC-I12 | 날짜 10/24 | 상세 Next | en "Oct 24", ja "10月24日" |

#### I. UI (Compose, Robolectric)
| ID | 화면 | 검사 |
|---|---|---|
| TC-UI01 | Splash | 1초 후 첫 실행이면 온보딩, 아니면 홈 |
| TC-UI02 | Onboarding | 1~2장 Skip 노출, 3장 Get started, 스와이프로 장 이동 |
| TC-UI03 | Categories | (v1.11) 1단계: 나이 고르기 전 Continue 비활성·안내, 고르면 2단계. 2단계: 선택 0 → Start 비활성, 1개 선택 → 활성, ← → 1단계(선택 유지) |
| TC-UI04 | Home | 상태 3종 문구·버튼, 진도 3칸이 인사말 바로 아래(v1.11, 주간 7칸 없음), 코스 카드 사진+장소, 🗺️ Map |
| TC-UI05 | Session | 카드 더미 수, 강조 박스 표시/숨김, 힌트 3장 뒤 사라짐 |
| TC-UI06 | Session | 버튼 Can read → 다음 카드, Not yet → 정답 패널 |
| TC-UI07 | Session | 드래그 30% → 판정, 29% → 복귀 |
| TC-UI08 | Session | 탭 → 뒷면(PEEKED, 한글, 읽기 보조) |
| TC-UI09 | Session | Undo 활성/비활성, 토스트 Undone |
| TC-UI10 | Sheet | 음절 탭 → 자모 분해 문구, ☆ 토스트, Got it/뒤로 → 다음 |
| TC-UI11 | Result | 70%/69% 문구, 연속일 카드 유무, 오답 썸네일 |
| TC-UI12 | Saved | 빈 상태 2종, 정렬 대화상자, Practice 버튼 |
| TC-UI13 | Progress | 빈 상태, (v1.11) 캘린더 월·요일 단어·공부한 날·오늘·미래, 이전 달만 이동, TOP 3 단상 순서·탭 → 상세 |
| TC-UI19 | Map (v1.11) | 핀 전부, TOP 3 배지, 서울·부산 확대 상자, 필터, 핀 → 카드 → 코스 시작 |
| TC-UI20 | Scan (v1.5·v1.10) | 개인정보 문구 2줄, 결과 3종, AI 카드 상태 |
| TC-UI14 | Settings | 모든 행 표시, 토글 저장, 알림 꺼짐 시 시각 비활성 |
| TC-UI15 | Back | FR-122 규칙 전부 |
| TC-UI16 | A11y | 모든 아이콘 버튼 contentDescription, 터치 영역 48dp |
| TC-UI17 | Locale | ja로 바꾸면 탭 이름 学ぶ/保存/記録/設定, zh도 같은 방식 |
| TC-UI18 | Font scale 1.3 | 버튼·제목 잘림 없음(텍스트 overflow 없음) |

#### J. 시나리오(E2E, Robolectric)
| ID | 시나리오 |
|---|---|
| TC-E01 | 첫 실행 → 온보딩 Skip → 나이(답하지 않음) → 주제 1개 → 10장 중 3장 Not yet → 결과 70% → 홈 Done 배지 |
| TC-E02 | 세션 중 Quit → 앱 재생성(프로세스 종료 흉내) → 홈 Continue → 남은 장수 일치 |
| TC-E03 | 다음 날(FakeClock) → 복습 카드가 홈 숫자에 반영 → 연속일 2 |
| TC-E04 | 저장 2장 → 저장 탭 → Practice → 2장 세션 |
| TC-E05 | 설정 ja → 전 화면 일본어 → 초기화 → 저장 유지 |

---

## 8. 코딩 규칙 (구현 시 준수)
1. `:core`에 Android import 금지, `domain`은 I/O 금지(아키텍처 테스트).
2. 생성자 주입만. `lateinit`/전역 싱글턴 상태 금지(Application의 AppContainer 1개 제외).
3. 시간은 `Clock` 포트로만(`System.currentTimeMillis()` 직접 호출 금지 — detekt 규칙/리뷰 체크).
4. 난수는 `RandomSource`로만.
5. 사용자 문구는 리소스/콘텐츠로만(하드코딩 금지, 리뷰 체크). 로그·예외 메시지는 영어 허용.
6. 불변 데이터 클래스, `copy`로 변경. 컬렉션은 읽기 전용 타입으로 노출.
7. 숫자 상수는 HTML 출처를 주석으로 남긴다(`// HTML: STACK[1]`).
8. 공개 함수에는 요구사항 ID 주석(KDoc `@see FR-33`).
9. 포맷: ktlint(공식 스타일), 경고 0. `./gradlew check` 통과 후 커밋.
10. 커밋 메시지: `phase-N: <요약>` + 본문 + Co-Authored-By/Claude-Session 줄.

## 9. Phase별 코드 리뷰 체크리스트
각 Phase 커밋 후 리뷰하고, **명백한 버그나 버그를 유발할 가능성이 큰 코드**를 고친 뒤 테스트·커밋한다.
- [ ] 요구사항(FR/LR)과 HTML 동작이 일치하는가(숫자·순서·문구 키)
- [ ] 경계값: 빈 목록, 마지막 카드, 0으로 나누기, 자정·시간대, 인덱스 범위
- [ ] 불변성 위반, 공유 가변 상태, 코루틴 취소·예외 누락
- [ ] 저장 누락(상태 변경 후 저장 호출), 저장 순서 경쟁
- [ ] 의존 방향·포트 규칙 위반, 하드코딩 문구, 직접 시간/난수 호출
- [ ] 리소스 누수(MediaPlayer 해제, TTS shutdown, 리스너 해제)
- [ ] 테스트가 실제로 실패할 수 있는가(단언 없는 테스트 금지)
- [ ] 접근성 라벨, 터치 영역

## 10. 브랜치·커밋 전략
- `main`: 항상 테스트 통과 상태.
- Phase마다 `phase-N` 브랜치를 `main`에서 만들고, 구현 커밋 → 리뷰 수정 커밋 → `main`으로 `--no-ff` 머지.
- 노트북 전달: 저장소 전체를 `sign-swipe.bundle`(git bundle)로 만들어 연결 폴더에 넣는다. Fork에서 이 파일을 원격(또는 Clone 주소)으로 지정해 받는다.

## 11. 위험과 대응
| 위험 | 대응 |
|---|---|
| Compose 제스처 감각이 HTML과 다름 | 수치는 테스트로 고정, 실기기 감각은 Phase 29에서 조정 |
| Robolectric에서 애니메이션·제스처 테스트 불안정 | 판정 로직은 순수 함수로 분리해 JVM 테스트, UI 테스트는 결과(상태)만 검사, `mainClock` 수동 제어 |
| 일본어 품질 | 원어민 검수 전까지 용어집 고정, 리뷰 체크리스트 |
| 음성 파일 누락 | VoiceCatalog가 텍스트별 존재를 확인, 없으면 기기 TTS |

## 부록: v1.1~v1.2 설계 변경

| 영역 | 변경 | 위치 |
|---|---|---|
| 테마 | brand #8FD3F8(파스텔 하늘색)·brandSoft·outline #2B3D5C 토큰 추가, 외곽선 2dp/1.5dp, 팝 그림자 2/4dp, 한글 글씨 Bold·한 단계 작게 | `ui/theme/Theme.kt`, `Modifiers.kt` |
| 콘텐츠 | 간판 140장. 기존 간판은 id 유지, 새 간판은 s021~s157. 지운 id의 저장 기록은 화면에서 무시(`mapNotNull`) | `content/signs.json` |
| 카드 더미 | `DeckStack` 회전 0°(12/23/33dp, .95/.90/.85). 덱은 `aspectRatio(3/4)`로 가운데 정렬 | `core/.../DeckGeometry.kt`, `SessionScreen.kt` |
| 카드 앞면 | NEW 배지 생략, 강조 테두리는 `target_box`에서 6dp 바깥에 2dp | `Cards.kt` |
| 버튼 | `PopIconButton(visual = 34.dp)`로 보이는 크기만 줄이고 터치 영역 48dp 유지, 답 버튼 62dp·Undo 48dp | `PopButtons.kt`, `SessionScreen.kt` |
| 홈 | 히어로 사진 1장, 부제는 예상 시간만 | `HomeScreen.kt` |
| 자모표 | `FinalRow.example` 추가, 받침 행은 예시 단어 재생. 탭 글자 `AutoSizeText` | `HangulChart.kt`, `ContentDtos.kt`, `Chart.kt`, `PopSurfaces.kt` |
| 사진 확대 | 닫기 버튼 왼쪽 위(모든 뒤로 가기·닫기와 통일) | `AnswerSheet.kt` |
| 크레딧 | 한글 18sp Bold, 뜻 12sp, 출처 11sp | `Credits.kt` |
| 음성 도구 | 클립 끝 여유 0.15초 + apad, `--batch 20` | `tools/gemini_tts.py` |

## 부록: v1.3 설계 변경 (TOP 10 지역 코스 · 보안)
| 계층 | 변경 |
|---|---|
| core/model | `Category.LOCAL("local","🗺️")`, `Course(id, region, signIds, l10n, rank, visitShare)` + `CourseText`, `SessionMode.Course(courseId, ids)` |
| core/port | `ContentRepository.courses()` (기본값 빈 목록 — 기존 가짜 저장소 그대로 동작) |
| core/learning | `QueueBuilder`: Course 모드는 활성 주제를 무시하고 코스의 모든 간판을 코스 순서로 반환(새 카드 10장 제한 없음, 본 간판은 REVIEW) |
| app/adapter | `content/courses.json` → `CourseDto` → `ContentMapper.parseCourses`(없는 간판 id면 `ContentFormatException`), `AssetContentRepository.courses()` 지연 로드 |
| app/adapter/audio | `AssetVoiceCatalog(opener)`: manifest의 `sha256` 표로 첫 재생 때 한 번 해시 검증·캐시, 불일치 시 `has()=false` → 기존 대체 순서(다음 음성 → 기기 TTS) |
| app/ui/home | `CourseRow`(가로 LazyRow 216×156dp): 순위 원·지역 알약, 방문율 칩, 제목 2줄, 간판 수, 아래 출처 문구. 오늘의 세션 바로 아래 배치 |
| tools | `gemini_tts.py`가 manifest에 `sha256` 기록. `build_prototype.py`가 `courses.json`을 HTML에 주입 |
| 테스트 | `SecurityAuditTest`(SEC-01·03·04), `AssetVoiceCatalogTest`(SEC-02), `CourseTest`, 코스 큐·홈·저장소 테스트 |

## 부록: v1.5 설계 변경 (카메라 간판 읽기)
| 계층 | 변경 |
|---|---|
| core/domain/scan | `SignMatcher`(한글만 추출, 그대로 포함 > ○○집 음식 이름 > 자모 편집거리, 줄 이어 붙이기), `ScanMatch`, `ScanOutcome` |
| core/application | `MatchScannedText(content)` |
| app/adapter/ocr | `TextReader` 포트(fun interface), `MlKitTextReader`(ML Kit 한국어, 모델 내장), `PhotoLoader`(갤러리 사진 축소·회전) |
| app/ui/scan | `ScanViewModel`(Aiming/Reading/Done/Failed), `ScanScreen`(미리보기 슬롯 주입 — 테스트는 가짜 미리보기), `ScanRoute`(CameraX Preview+ImageCapture, 권한, 사진 선택기) |
| 매니페스트 | CAMERA 추가, `android.hardware.camera.any` 선택, INTERNET `tools:node="remove"` |
| DI | `Overrides.textReader`, `AppContainer.textReader`/`matchScan` |

## 부록: v1.6 설계 변경 (언어별 테마)
- `LangTheme`(sky·sakura·lantern) 8개 강조 토큰. `Palette`의 해당 토큰은 활성 테마 스냅샷 상태를 읽는 getter → 언어가 바뀌면 읽은 화면만 다시 그림.
- `SignSwipeTheme(lang)`이 현재 로캘로 테마 선택. `PopStyle`은 색을 람다로 보관해 사용 시점에 읽음.
- 정답 색·경고 색·글자색은 고정. HTML 시안은 `html:lang(ja|zh)` CSS 변수 재정의.


## 부록: v1.8 설계 변경 (v2 플랫 디자인)
- 기준: `docs/REDESIGN_V2.md`. 컴포넌트 이름·API는 그대로 두고 모양만 바꿔 화면 코드 변경을 최소화.
- `LangTheme`: 진한 포인트(`brand`, 흰 글자 `Palette.onBrand`) + 옅은 색(`brandSoft`), 배경 흰색, `bg2` = 8dp 띠 #F5F6F8, `outline` = 1dp 헤어라인 #EBEDF0, 점 무늬 투명.
- `Dimens`: border 1dp, popSm/popMd 0(딱딱한 그림자 없음), 버튼 52dp·모서리 14dp, 좌우 여백 20dp. `popShadow`는 비활성(상수), 스와이프 카드만 `Modifier.shadow` 부드러운 그림자.
- `PopStyle`: Mint/Cyan = 포인트 면 + 흰 글자, CoralOutline = 회색 면 + 주황(아직) 글자, Ghost = 회색 면, Danger = 옅은 빨강. 버튼·텍스트 버튼 문구 대문자 변환 제거.
- `PopChip` 검정/회색 알약, `SegmentedTabs` 밑줄 탭, `BottomTabs` 헤어라인 + 선택 시 굵은 라벨, 설정 그룹은 카드 대신 8dp 띠로 구분, 답 버튼(아직/되돌리기/읽음)은 회색·흰색·포인트 원.
- 테스트: LangThemeTest가 흰 글자 대비·회색 면 위 캡션 대비·헤어라인 규칙을 검사. 대문자 문구를 찾던 테스트는 원문으로 변경.

## 부록: v1.9 설계 변경 (연령대별 맞춤 추천)
- core/domain/model `AgeGroup`(키: none·10s·20s·30s40s·50plus), `AgeProfile`(focus 간판·추천 코스·기본 세션 크기·속도, 허용값 검증). `Settings.ageGroup`.
- 포트 `ContentRepository.ageProfiles()`(기본 빈 값) → 어댑터 `ContentMapper.parseAgeProfiles`가 없는 간판·코스 id를 오류로 거부.
- `QueueBuilder.build(..., focus)`: 새 카드만 focus 순서 우선, 복습은 그대로. `SettingsChange.Age`가 프로필 기본값 적용. `GetAgeRecommendation` → `HomeViewModel.forYou`.
- UI: 온보딩 주제 화면 `AgePicker`(칩, 선택 안 해도 됨 — v1.11에서 1단계 화면 `AgeStep`으로 대체), 설정 "Age range" 선택 대화상자, 홈 `CourseRow(ranked = false, tag = "forYou")`.
- 개인정보: 연령대 키만 `settings.json`에 저장(생년월일 없음, 전송 없음).

## 부록: v1.10 설계 변경 (AI로 사진 읽기 · 하루 5회)
- core/domain/scan `AiReading`, `ExplainResult`(Read·NoKorean·Failed[NETWORK·KEY·BUSY·BAD_ANSWER]), `AiUsage`, `AiQuota`(LIMIT 5, CACHE_MAX 50, 한글만 남긴 캐시 키).
- 포트 `SignExplainer`, `AiKeyStore`, `AiUsageRepository`. 유스케이스 `ExplainWithAi`(키 없음 → 캐시 → 한도 → 호출 → 실제 응답만 차감), `GetAiStatus`, `UpdateAiKey`.
- 어댑터 `GeminiSignExplainer`(HttpPost 주입 → 테스트에서 가짜 HTTP, 키는 x-goog-api-key 헤더, JSON 응답 강제), `UrlConnectionPost`(https만), `KeystoreAiKeyStore`(AndroidKeyStore AES-256-GCM), `JsonAiUsageRepository`(state/ai.json, 백업 제외).
- UI: `ScanViewModel`이 매칭 실패 때만 사진을 메모리에 보관하고 `AiUi`(Hidden·Ready·Asking·Answered) 노출, `AiCard`, 설정 `AiSettingsSection`.
- 매니페스트: INTERNET 추가, datatransport 서비스·리시버 제거, `networkSecurityConfig`(평문 금지·시스템 CA만).

## 부록: v1.11 설계 변경 (디자인 전문가 검토 반영)
- core/domain/stats `StudyCalendar`(`month`: 월요일 시작 칸·앞 빈칸·공부한 날·오늘·미래, 이번 달 뒤로는 hasNext=false / `podium`: known 내림차순 → unknown 오름차순 → 콘텐츠 순서, 3개), `CalendarMonth`, `CalendarDay`, `PodiumEntry`. `ProgressStats`에 `month`·`podium` 추가, `GetProgressStats(month)`.
- core/domain/stats `CourseMap`·`MapArea`(KOREA·SEOUL·BUSAN, 위경도 → 0..1, 위도 cos 보정 비율), `MapPin`(hot = 각 목록 1~3위). core/model `GeoPoint`(한국 범위 검사), `Course.icon`·`Course.pin`. 어댑터 `CourseDto.icon`·`pin`([lat, lon]).
- `HomeSummary.topicTiles` = 8개 주제 전부.
- UI: `ui/map/MapScreen`(Canvas로 바다 물결·땅 그림자·굵은 외곽선, 서울은 한강 띠, 핀은 Compose 버튼), `ui/map/KoreaShapes`(단순화 외곽선). `ProgressScreen`(CalendarCard·DayCell·Podium), `CategoriesScreen`(AgeStep·TopicStep·StepBar, 뒤로 가기는 BackHandler), `SettingRow(icon)`·`RowIcon`·`RowIconBadge`·`RowChevron`(꺾쇠 글리프 오른쪽 여백만큼 밀어 스위치와 끝선 맞춤)·`SettingsHeader`.
- 라우트 `Routes.MAP`, 진도 → 상세(from=progress).

## 부록: v1.12 설계 변경 (중국어 번체)
- `Lang.ZH_TW`와 `Lang.of(tag)`: 언어 태그를 `-`/`_`로 나눠 zh 뒤에 tw·hk·mo·hant가 있고 hans가 없으면 번체. `LocaleResolver`는 번체를 지원하지 않는 설정이면 간체로 내려간다.
- 화면 언어 판별을 `Locale.language`(zh만 돌려줌)에서 `langOf(locale.toLanguageTag())`로 바꿨다. 대만 폰에서 간체·등롱 테마가 나오던 오류의 원인(`L10nTest`에 회귀 테스트).
- 리소스: `values-zh-rTW`, `values-zh-rHK`, `values-zh-rMO`를 같은 zh-TW 내용으로 생성(`tools/gen_android_strings.py`). `locales_config.xml`에 zh-TW·zh-HK·zh-MO.
- 콘텐츠: `tools/gen_zh_tw.py`가 zh 문구를 OpenCC s2twp로 바꾼 뒤 `TW_PHRASES`로 대만 표현을 고치고 strings·signs·courses·hangul_chart의 "zh-TW"를 쓴다. 간체가 단일 원본.
- 테마 `JADE`(#0F766E / #0B5F59 / #E8F5F3), `forLang(ZH_TW) = JADE`. 테스트: `TraditionalChineseTest`, `L10nTest`(간체 전용 글자가 zh-TW에 없음), `LangThemeTest`, `StringsResourcesTest`, `ZhTwScreensShots`.

## 부록: v1.13 설계 변경 (마스코트 까비 · KL / Kabi Lens)
- `ui/common/Kabi.kt`: `enum KabiMood { DEFAULT, READING, HAPPY, CONFUSED }`, `KabiMood.drawable()`, `@Composable Kabi(mood, modifier, size, describe)`. 테스트 태그 `kabi:<mood>`로 화면마다 표정을 검사한다. 이미지는 `drawable-mdpi/xhdpi/xxhdpi/kkabi_*.png`(키트의 1x·2x·3x).
- 배치: `EmptyState(kabi = DEFAULT)`(이모지 대신), `SplashScreen` READING, `HomeScreen` 인사말 옆 DEFAULT, 온보딩·나이 단계 DEFAULT, `Result`·`PraiseFlash` HAPPY, `ScanScreen` 판독 중 READING / 찾음 HAPPY / 실패·앱에 없음·AI 실패 CONFUSED, AI 묻는 중 READING, `AiSettingsSection` 잘못된 키 CONFUSED, `SettingsScreen` About 첫 줄 `AboutKabi`, `CreditsScreen` 까비 줄 HAPPY.
- 아이콘: `mipmap-anydpi-v26/ic_launcher(.xml, _round.xml)` = `@color/ic_launcher_background`(#FFD66B) + `@mipmap/ic_launcher_foreground` + `@mipmap/ic_launcher_monochrome`(전경 알파로 만든 실루엣). `mipmap-*dpi`에 PNG. 알림 `drawable-*dpi/ic_notification.png`는 흰 실루엣(24dp 기준). 예전 "간" 벡터 아이콘 삭제.
- 문구: `app.name` = "KL", `app.fullName` = "Kabi Lens", `kabi.name`, `credits.kabi`. 사용자에게 보이는 "Sign Swipe"는 모두 "Kabi Lens"(합성 사진 크레딧 포함). 패키지·클래스 이름(`com.signswipe.app`, `SignSwipeTheme`)은 업데이트 설치가 이어지도록 그대로.
- 테스트: `KabiTest`(표정 4개, 4개 언어 이름, 옛 이름 없음, 적응형 아이콘, 알림 아이콘, 화면별 표정, 설정·크레딧), `AiSettingsTest`(잘못된 키 → 헷갈림), `AppSmokeTest`, `ScanTest`.

## 부록: v1.14 설계 변경 (실제 가게 간판 사진 · 브랜드 주제)
- `Category.BRANDS("brands", "🏷️")`를 SIGHTS 다음에 추가(타일 순서). `categoryLabel` → `category_brands`. 콘텐츠만 늘었고 포트·유스케이스는 그대로.
- 사진 교체 파이프라인(개발 PC 도구, 앱에는 없음): 위키미디어 공용 분류(가게 간판·식당·시장 등) 크롤링 + Flickr CC 검색으로 후보 약 9,100장 → PaddleOCR(한국어 PP-OCRv5 인식)로 글자 읽기 → 카드 단어가 실제로 들어 있는 줄만 남김 → 접촉 시트로 눈으로 골라 확정 → 단어 상자 기준으로 3:4(750×1000) 자르기, `target_box` 자동 계산 → 크레딧(작가·라이선스·원본 링크) 기록.
- 결과: 합성 140장 중 59장을 실제 간판으로 교체, 브랜드 6장 추가. **v1.14.1에서 남은 합성 81장은 모두 삭제**(사용자: "간판을 읽어 주는 앱이니 음식에 글씨 붙인 사진은 빼") → 105장 모두 실제 간판. 코스·연령대 추천에서도 지운 간판을 빼고 남은 실제 간판으로 채움. 새 간판 6개는 Gemini Kore 음성 추가.
- 테스트: `AssetContentRepositoryTest`(105장, 브랜드 6장, 합성 패널 0장, 주제마다 6장 이상), `AppSmokeTest`(105장).


## 부록: v1.15 설계 변경 (계절 장식)
- core/model `Season { SPRING, SUMMER, AUTUMN, WINTER }`, `Season.of(date)`(3~5 봄, 6~8 여름, 9~11 가을, 12~2 겨울), `Season.fromKey`. `Settings.seasonal = true`(기본 켜짐), `SettingsChange.Seasonal(on)`.
- 포트 `ContentRepository.seasonalPicks(): Map<Season, List<SignId>>`(기본 빈 맵이라 기존 가짜 저장소는 그대로 컴파일). 유스케이스 `GetSeasonalPicks(content, settings, clock)`: `decor()` = 켜져 있으면 오늘의 계절, 꺼지면 null. `invoke()` = 그 계절의 아는 간판 id(없으면 null) → `SeasonalPicks(season, signIds)`.
- 콘텐츠 `content/seasons.json`(계절 → 실제 간판 6장, `_`로 시작하는 키는 주석). 어댑터 `ContentMapper.parseSeasons`: 모르는 계절·간판이면 `ContentFormatException`. `AssetContentRepository`는 파일이 없으면 빈 맵. 저장 DTO `SettingsDto.seasonal = true`라 옛 설정 파일도 켜진 채로 읽힌다.
- DI `AppContainer.seasonalPicks`, `seasonDecor: MutableStateFlow<Season?>`, `refreshSeason()`. `AppRoot`가 화면이 바뀔 때마다 `refreshSeason()`을 부르고 `LocalSeason`(ui/common/SeasonDecor.kt)으로 내려 준다. 설정 화면은 토글 값이 바뀌면 바로 `refreshSeason()`.
- UI: `Kabi()`가 `Box` 안에 표정 + `kkabi_season_<key>` 덧그림(같은 384×392 캔버스, 태그 `kabi:season:<key>`). `HomeScreen`에 `SeasonRow`(나이 추천 다음, TOP 10 위, `HomeAction.Season` → `SessionMode.Course("season-<key>", ids)`). `Result.Confetti`는 `Season.confetti()` 색과 꽃잎(타원)·물방울·나뭇잎(둥근 사각)·눈(원 + 테두리) 모양, 태그 `confetti:<key>`, 동작 줄이기면 생략(그대로). `Progress.DayCell` 오늘 테두리 = `Season.accent()` + 작은 계절 이모지(`cal:season:<key>`, 읽기 도우미에서는 숨김). 설정 Learning에 `settings:seasonal` 토글(LocalFlorist 아이콘).
- 이미지: `design/kabi/season/kkabi_season_<key>.svg`(원본) → `drawable-mdpi/xhdpi/xxhdpi/kkabi_season_<key>.png`(200/400/600px). 프로토타입은 `tools/build_prototype.py`가 SVG와 seasons.json을 넣는다.
- 테스트: core `SeasonalTest`(달 → 계절, 기본 켜짐, 계절 바뀜·없는 id 제외·끄면 null, 토글 저장), app `SeasonalTouchesTest`(계절마다 6장·모두 존재, 잘못된 seasons.json, 옛 설정 파일, 까비 옷 켜기/끄기, 홈 줄과 시작, 뷰모델 순서, 설정 토글 → 바로 꺼짐).

## 부록: v1.16 설계 변경 (간판 인식 정확도)
- `SignMatcher`(core/domain/scan): OCR 줄을 한글 단어로 나눠(`words`, 한 글자씩 띄어 쓴 "편 의 점"은 한 단어) 그대로 일치(verbatim)만 `exact = true`. 규칙: 단어 전체, 3음절 이상 간판은 단어 안 어디든, 2음절 간판은 5음절 이하 단어의 끝(`endsAsWord`, 예외표 `NOT_THE_SIGN`: 주주의·스마트), 3음절 이상·띄어쓰기 있는 간판은 이어지는 온전한 단어들. 5단어 이상·20음절 이상 줄(안내판 본문)은 제외. 세로 간판은 1~2음절 줄이 이어질 때만 합침. "○○집"의 음식 이름만 보이면 0.86 추측, 자모 근접은 추측(2음절은 2음절 창만).
- `ScanOutcome.found`(확답) / `maybe`(확답이 없을 때만 추측). `ScanViewModel`은 `found`가 비면 AI 카드를 띄운다. `ScanScreen`: 추측은 "Not sure. Is it one of these?" + `MatchRow(guess = true)`("약국?", 태그 `scan:maybe:<id>`).
- AI: `AiReading.lines`(사진 속 모든 한글 줄, 최대 12), 프롬프트에 `lines`와 "글자 그대로, 없는 단어를 추측하지 말 것", `maxOutputTokens` 700, 응답의 `thought` 부분은 건너뜀(gemini-3.5-flash-lite). `ExplainWithAi(content = …)`가 AI 답(주 글자 + lines)을 `SignMatcher`로 맞춰 `AiAnswer.Read.matches`(확답만), 캐시된 답도 같은 방식. 저장 DTO `AiReadingDto.lines`(기본값 빈 목록이라 옛 파일 호환).
- 측정: `app/src/test/resources/scan_eval.json`(2,369장: 앱 사진 105장 × 7가지 촬영 조건 + 한글이 있는 실제 거리 사진 1,634장의 RapidOCR 결과, 사진별 `visible`/`absent` 판정). `ScanAccuracyTest`가 확답 오답률 < 1%(현재 734건 중 1건)와 앱 사진 확답률 ≥ 55%(현재 58%)를 지킨다. 도구는 개발 PC 쪽(`/tmp` 작업 폴더)이고 앱에는 들어가지 않는다.
- 테스트: `SignMatcherTest`(확답/추측, 단어 규칙 13가지 실제 OCR 줄), `AiTest`(AI 답 → 앱 간판, 캐시), `GeminiSignExplainerTest`(lines, thought 건너뜀), `ScanTest`(추측 화면·AI 확인 카드·뷰모델 연결), `ScanAccuracyTest`.

## 부록: v1.16.2~v1.16.8 설계 변경 (실기기 QA·미룬 항목)
- 토스트: `toastBottom(route, navBar)` = 화면별 여백(탭 80dp·세션 150dp·그 외 24dp) + `WindowInsets.navigationBars` 높이(AppRoot). `ToastPlacementTest`.
- 지도: `PinLayout`(core/domain/stats) — 배지를 서로 24dp(이름 한 줄) 떨어지게 밀고(최대 약 34dp 이동, 상자 안), 이름은 아래·위·오른쪽·왼쪽·네 모서리 중 처음 빈 자리(배지·다른 이름·상자 밖과 겹치지 않음). 자리가 없으면 막고 있는 이름들을 다른 빈 자리로 한 단계 옮겨 본다. 앱 `MapBox`는 `rememberTextMeasurer`로 이름 폭을 재서 넘기고, 이름 라벨은 표시만(누름은 48dp 배지). 프로토타입 `pinLayout()`은 같은 알고리즘(JS). `PinLayoutTest`(서울 확대·전국 지도 실제 좌표), `MapTest`.
- 제목: `SignSwipeTypography`의 headline*·titleLarge/Medium에 `LineBreak.Heading`(구 단위·균형, Android 13+).
- 인사말: `Greeting.TODAY`(`stats.lastDoneDay == today`이고 남은 학습이 있을 때). 결과: `StreakPolicy.finish`가 `session.missed`에 있는 카드를 Not yet으로.
- 알림: `afterNotificationRequest(granted, canAskAgain)` → ENABLE/NOTHING/OPEN_SETTINGS, `NotificationsOffDialog`(`ACTION_APP_NOTIFICATION_SETTINGS`). `canAskAgain` = `shouldShowRequestPermissionRationale`.
- 하단 탭: `Routes.TABS = HOME, SAVED, MAP, PROGRESS, SETTINGS`. `MapRoute(onBack = null)`이면 `TopBar` 제목만, 시스템 바 여백은 `TabScreen`이 담당.
- 계절 카드: `SignThumb`의 한글 이름은 `AutoSizeText`(최소 12sp), 설명은 `thumbMeaning()`(끝 괄호 제거). `SignThumbFitTest`(NATIVE 그래픽, 말줄임·줄 끝으로 잘림 판정).
- 간판 전체: `Sign.fullSign`(가르치는 낱말을 포함해야 함, init 검사) + `SignText.fullParts`. JSON `full`(간판), `l10n.<lang>.full`(풀이). `AnswerBody`의 "On the sign" 블록(태그 `full:<음절>`, 같은 자모 줄 공유).
- 아이콘: mipmap PNG 20개 + 스토어 2개의 팻말 글자를 스크립트로 "KL"(Inter Bold)로 교체, 테마 아이콘은 글자를 투명하게.

## 부록: v1.17 설계 변경 (여러 간판 사진, FR-204)
- core `domain/scan/SignSpots.kt`:
  - `Area`(0~1 비율 또는 화면 px), `OcrLine(text, box?)`, `SignSpot(number, box, lines, matches)`.
  - `SignSpots.locate(lines, signs)`: 위치 있는 줄을 union-find로 묶음 — 쌓임(가로 겹침 ≥ 좁은 쪽 50%, 세로 간격 ≤ 작은 줄 높이 × 0.6, 높이 비 ≤ 3) 또는 나란함(세로 겹침 ≥ 60%, 가로 간격 ≤ 높이 × 0.5, 높이 비 ≤ 2). 한글 없는 묶음 제외, 넓이 큰 순 최대 10개, 번호는 행(중심 높이 차 ≤ 높이 × 0.5) → 왼쪽 순. 묶음마다 `SignMatcher.match`.
  - `ScanFocus.inside(lines, frame, minShare = 0.5)`, `ScanFocus.nearest(spots, frame)`.
  - `FrameMapper.toPhoto(viewW, viewH, frame, photoW, photoH)`: CameraX FILL_CENTER(크게 맞춰 가운데 자름)를 거꾸로 계산.
- `ScanOutcome(lines, matches, spots, framed, spot)`. `MatchScannedText.withBoxes(lines, frame)`: 틀 안 한글 → 그 줄만(framed), 없으면 가장 가까운 간판(`forSpot`), 틀 없음 → 전체. `forSpot(all, spot)`: 그 간판 줄만 읽고 번호는 유지.
- 포트 `TextReader.readLines(bitmap, rotation)`(기본 구현은 위치 없음). `MlKitTextReader`는 `Text.Line.boundingBox`를 바로 선(회전 적용) 사진 크기로 나눠 비율로.
- `ScanViewModel`: `read(bitmap, rotation, frame?)`, `selectSpot(n)`, `focus`(틀 또는 고른 간판 상자) — `askAi`는 `crop(photo, focus)`(상하좌우 15% 여백)만 JPEG로. 사진은 결과가 보이는 동안 메모리에만. `ScanUi.Done(outcome, photo)`(간판 2개 이상일 때만 사진).
- `ScanScreen`: `Viewfinder`가 `onGloballyPositioned`로 틀의 위치(px)를 알려 주고 촬영 시 `FrameMapper`로 사진 좌표. 결과 위 `PhotoSpots`(사진 + 상자 + 48dp 번호 버튼, 접근성 "Sign n: …", 선택 표시). AI 안내는 부분 전송이면 `ai.noteCrop`.
- 측정: `app/src/test/resources/multi_sign_eval.json` — 앱 간판 사진 4장(2×2) 또는 6장(3×2)을 붙인 합성 60장, RapidOCR(PP-OCRv5 한국어 mobile) 줄과 상자, 사진 단독 OCR(`alone`). `MultiSignScanTest`: 번호 고르기 ≥ 85%(현재 87%), 틀 ≥ 75%(80%), 섞인 번호 ≤ 5%(1.7%), 사진에 없는 간판 확답 ≤ 1%(0.7%). 만드는 도구는 개발 PC 쪽(앱에 없음).
- 프로토타입: `SCAN_SAMPLES`의 '상가' 표본 — `ARCADE`(앱 `SignSpots` 결과를 `CoreScreensShots.scanMulti`가 출력)로 같은 번호 상자.

