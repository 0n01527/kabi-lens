# 요구사항 추적 매트릭스

PRD_SRS v1.14의 요구사항이 어느 구현 파일과 테스트에서 다뤄지는지 보여 주는 표예요.
- **직접 참조:** 코드 주석이나 테스트 이름에 ID(`~` 범위 포함)가 적힌 파일이에요.
- **영역 테스트:** PRD §14.2 요약 매트릭스에서 그 ID가 속한 범위에 걸린 테스트예요.

| ID | 요구사항(요약) | 구현(직접 참조) | 테스트(직접 참조) | 영역 테스트(§14.2) |
|---|---|---|---|---|
| FR-01 | 스플래시: 로고(초록 타일 "간"), 앱 이름, 태그라인을 1초 표시 후 온보딩 완료 여부에 따라 온보딩(S | Splash | — | OnboardingTest, NavigationTest, ScenariosE2ETest(TC-E01) |
| FR-02 | 온보딩 3장: 각 장은 일러스트(1: 사진 콜라주, 2: 스와이프 데모, 3: 뒤집기 데모), 제목, 본문( | Onboarding | — | OnboardingTest, NavigationTest, ScenariosE2ETest(TC-E01) |
| FR-03 | 온보딩 완료/건너뛰기: 처음 실행이면 주제 선택(SCR-02)으로, 설정의 "튜토리얼 다시 보기"에서 왔으면 | LearningUseCases, Onboarding, Settings | — | OnboardingTest, NavigationTest, ScenariosE2ETest(TC-E01) |
| FR-04 | 주제 선택(v1.11부터 나이 선택 다음 2단계 화면, FR-193): 8개 주제 타일(v1.10.2부터 사 | Categories | — | OnboardingTest, NavigationTest, ScenariosE2ETest(TC-E01) |
| FR-10 | 상단: 앱 이름, 연속 학습일 알약(🔥 n, 0이면 흐리게). 마지막 완료일이 오늘·어제가 아니면 연속이 끊 | HomeSummary, HomeViewModel | — | StatsCalculatorsTest, HomeTest, NavigationTest |
| FR-11 | 인사말 3종: 오늘 학습 대상 없음 → "All caught up! 🎉", 세션을 한 번이라도 했으면 → " | HomeSummary, HomeViewModel | — | StatsCalculatorsTest, HomeTest, NavigationTest |
| FR-12 | 주간 행 v1.11에서 삭제: 한 글자 요일(M T W T F S S)이 헷갈린다는 전문가 지적으로 홈에서  | — (v1.11 삭제, HomeSummary.week는 core에만) | HomeTest(v1_11 week row gone) | HomeTest |
| FR-13 | 오늘의 거리 카드: 사진 1장(진행 중 세션의 다음 카드 → 없으면 다음 세션 큐 첫 장 → 없으면 무작위) | HomeSummary, HomeViewModel | — | StatsCalculatorsTest, HomeTest, NavigationTest |
| FR-14 | 카드 문구와 버튼은 상태별로: (a) 학습 대상 없음: "Come back tomorrow" / "Pract | HomeSummary, HomeViewModel | — | StatsCalculatorsTest, HomeTest, NavigationTest |
| FR-15 | 진도 요약 3칸: Mastered / Learning / New(전체 105장 기준). v1.11부터 인사말 | HomeSummary, HomeViewModel | — | StatsCalculatorsTest, HomeTest, NavigationTest |
| FR-16 | "Study by topic": 주제 타일 8개 모두(v1.11, 진도 화면 주제 목록 삭제에 맞춤), 탭하 | HomeSummary, HomeViewModel | — | StatsCalculatorsTest, HomeTest, NavigationTest |
| FR-17 | 하단 탭 4개: Learn(홈) · Saved · Progress · Profile. 현재 탭 강조. | AppRoot | NavigationTest | StatsCalculatorsTest, HomeTest, NavigationTest |
| FR-20 | 상단 바: 닫기(X, 보이는 크기 34dp·터치 48dp) → DLG-01, 진행 막대(완료 장수/전체, 최 | Session, SessionScreen, SessionViewModel | — | SwipeTest, DeckGeometryTest, SessionScreenTest, GestureDeckTest, SessionViewModelTest, SessionRouteTest, SessionKeysTest |
| FR-21 | 카드 더미: 맨 위 카드 뒤에 다음 카드 최대 3장이 겹쳐 보인다. 아래쪽 기준으로 (12dp, 0.95배) | DeckGeometry, GestureDeck, SessionScreen | — | SwipeTest, DeckGeometryTest, SessionScreenTest, GestureDeckTest, SessionViewModelTest, SessionRouteTest, SessionKeysTest |
| FR-22 | 전체 사진 카드(앞면): 카드 자체가 사진과 같은 3:4 비율로 화면 가운데에 놓여 사진 전체가 보인다. 위 | Cards, GestureDeck, Session, SessionScreen | — | SwipeTest, DeckGeometryTest, SessionScreenTest, GestureDeckTest, SessionViewModelTest, SessionRouteTest, SessionKeysTest |
| FR-23 | 읽을 간판 강조: 설정이 켜져 있으면 `target_box`(사진 대비 비율) 위치에서 6dp 바깥에 얇은( | Cards, DeckGeometry, GestureDeck, SessionScreen, Sign | — | SwipeTest, DeckGeometryTest, SessionScreenTest, GestureDeckTest, SessionViewModelTest, SessionRouteTest, SessionKeysTest |
| FR-24 | 탭 = 뒤집기(엿보기): 8dp 미만 이동·300ms 미만 터치는 카드를 Y축으로 뒤집는다(0.4초). 뒷면 | Cards, GestureDeck, LearningUseCases, SessionEngine, SessionScreen | SessionViewModelTest | SwipeTest, DeckGeometryTest, SessionScreenTest, GestureDeckTest, SessionViewModelTest, SessionRouteTest, SessionKeysTest |
| FR-25 | 스와이프: 드래그하면 카드가 손가락을 따라 이동(세로는 0.3배), 회전 = 가로이동/카드폭×15°(±15° | GestureDeck, SessionScreen, Swipe | — | SwipeTest, DeckGeometryTest, SessionScreenTest, GestureDeckTest, SessionViewModelTest, SessionRouteTest, SessionKeysTest |
| FR-26 | 판정: | GestureDeck, SessionScreen, Swipe | — | SwipeTest, DeckGeometryTest, SessionScreenTest, GestureDeckTest, SessionViewModelTest, SessionRouteTest, SessionKeysTest |
| FR-27 | 버튼 3개: Not yet(지름 62dp, 흰 바탕 코랄 테두리 원, 왼쪽과 동일), Undo(48dp, 되 | SessionScreen | — | SwipeTest, DeckGeometryTest, SessionScreenTest, GestureDeckTest, SessionViewModelTest, SessionRouteTest, SessionKeysTest |
| FR-28 | 처음 3장 동안 카드 아래 힌트 "Tap the card to peek · swipe to answer"(장 | Session, SessionScreen | — | SwipeTest, DeckGeometryTest, SessionScreenTest, GestureDeckTest, SessionViewModelTest, SessionRouteTest, SessionKeysTest |
| FR-29 | 판정 직후: 짧은 햅틱(10ms), 소리 켜짐이면 효과음(오른쪽 660→990Hz 상승음, 왼쪽 330Hz) | AndroidFeedback, PlatformPorts, Session, SessionExtras, SessionViewModel | SessionViewModelTest | SwipeTest, DeckGeometryTest, SessionScreenTest, GestureDeckTest, SessionViewModelTest, SessionRouteTest, SessionKeysTest |
| FR-29a | 하드웨어 키보드(접근성·에뮬레이터): → 읽음, ← 아직, Space 뒤집기, Z/Backspace Undo | SessionExtras | SessionKeysTest, SessionRouteTest | SwipeTest, DeckGeometryTest, SessionScreenTest, GestureDeckTest, SessionViewModelTest, SessionRouteTest, SessionKeysTest |
| FR-29b | 모션 줄이기: 시스템 "애니메이션 제거"가 켜져 있으면 날아가기 대신 150ms 페이드, 반짝임·흔들림 애니 | GestureDeck | — | SwipeTest, DeckGeometryTest, SessionScreenTest, GestureDeckTest, SessionViewModelTest, SessionRouteTest, SessionKeysTest |
| FR-30 | 카드별 상태: box(0~5), next(다음 복습 시각), seen, known, unknown, mast | CardProgress | — | LeitnerPolicyTest, QueueBuilderTest, SessionEngineTest, UndoTest, StreakPolicyTest, LearningUseCasesTest, RecoveryE2ETest |
| FR-31 | 복습 간격(일): box 0→0, 1→0(같은 날), 2→1, 3→3, 4→7, 5→21. | LeitnerPolicy | — | LeitnerPolicyTest, QueueBuilderTest, SessionEngineTest, UndoTest, StreakPolicyTest, LearningUseCasesTest, RecoveryE2ETest |
| FR-32 | 읽음(오른쪽): known+1. 엿보지 않았으면 box<5면 box+1, box=5면 mastered=tru | LearningUseCases, LeitnerPolicy, SessionEngine | — | LeitnerPolicyTest, QueueBuilderTest, SessionEngineTest, UndoTest, StreakPolicyTest, LearningUseCasesTest, RecoveryE2ETest |
| FR-33 | 아직(왼쪽): unknown+1, box=1, mastered=false, next=지금, 콤보 0. 이 세 | LearningUseCases, LeitnerPolicy, SessionEngine | — | LeitnerPolicyTest, QueueBuilderTest, SessionEngineTest, UndoTest, StreakPolicyTest, LearningUseCasesTest, RecoveryE2ETest |
| FR-34 | 공통: seen+1, 세션 결과[카드]=known/unknown(같은 카드가 다시 나오면 마지막 결과로 덮어 | LearningUseCases, SessionEngine | — | LeitnerPolicyTest, QueueBuilderTest, SessionEngineTest, UndoTest, StreakPolicyTest, LearningUseCasesTest, RecoveryE2ETest |
| FR-35 | 일반 세션 큐: 대상 = 활성 주제의 카드. ① 복습 대상(본 적 있음, 미마스터, next ≤ 지금)을 n | LearningUseCases, QueueBuilder, Session | — | LeitnerPolicyTest, QueueBuilderTest, SessionEngineTest, UndoTest, StreakPolicyTest, LearningUseCasesTest, RecoveryE2ETest |
| FR-36 | 특수 세션: (a) 주제 학습: 해당 주제만 대상으로 FR-35 규칙 (b) 연습(Practice anywa | LearningUseCases, QueueBuilder, Session | — | LeitnerPolicyTest, QueueBuilderTest, SessionEngineTest, UndoTest, StreakPolicyTest, LearningUseCasesTest, RecoveryE2ETest |
| FR-37 | 세션 장수: 5/10/15 (기본 10). | LearningUseCases | — | LeitnerPolicyTest, QueueBuilderTest, SessionEngineTest, UndoTest, StreakPolicyTest, LearningUseCasesTest, RecoveryE2ETest |
| FR-38 | Undo: 직전 1장만 되돌린다(연속 Undo 불가). 카드 학습 상태를 판정 전 스냅샷으로 복원, 다시 넣 | LearningUseCases, Session, SessionEngine, SessionRoute | SessionRouteTest | LeitnerPolicyTest, QueueBuilderTest, SessionEngineTest, UndoTest, StreakPolicyTest, LearningUseCasesTest, RecoveryE2ETest |
| FR-39 | 세션 종료: 오늘 첫 완료면 연속 학습일 갱신(어제 완료했으면 +1, 아니면 1), 오늘을 완료일로 기록.  | LearningUseCases, Stats, StreakPolicy | — | LeitnerPolicyTest, QueueBuilderTest, SessionEngineTest, UndoTest, StreakPolicyTest, LearningUseCasesTest, RecoveryE2ETest |
| FR-39a | 세션 중단(DLG-01 Quit): 지금까지의 판정은 이미 저장됨. 세션은 남겨 두어 홈에서 "Continu | — | RecoveryE2ETest | LeitnerPolicyTest, QueueBuilderTest, SessionEngineTest, UndoTest, StreakPolicyTest, LearningUseCasesTest, RecoveryE2ETest |
| FR-39b | 날짜 기준: 기기 시간대의 자정. 연속 학습일·주간 표시·오늘 학습량 모두 같은 기준. | DayKey | — | LeitnerPolicyTest, QueueBuilderTest, SessionEngineTest, UndoTest, StreakPolicyTest, LearningUseCasesTest, RecoveryE2ETest |
| FR-40 | 왼쪽 스와이프 후 아래에서 올라오는 패널(높이 최대 78%). 위에 사진 띠(탭 → 전체 사진), 배경 반투 | AnswerSheet | SessionViewModelTest | HangulDecomposerTest, AnswerSheetTest, SessionRouteTest |
| FR-41 | 본문: 음절 블록(탭하면 그 음절을 초성+중성+종성 자모로 분해해 "약 = ㅇ + ㅑ + ㄱ" 표시), 발음 | AnswerBody, AnswerSheet, HangulDecomposer, QueryUseCases | AnswerSheetTest, SessionViewModelTest | HangulDecomposerTest, AnswerSheetTest, SessionRouteTest |
| FR-42 | 닫기: "Got it" 버튼, 막 탭, 패널을 아래로 100dp 이상 끌기, 뒤로가기 → 다음 카드(마지막이 | AnswerSheet | AnswerSheetTest, SessionViewModelTest | HangulDecomposerTest, AnswerSheetTest, SessionRouteTest |
| FR-43 | 열릴 때 자동 재생 설정이면 0.28초 뒤 발음 재생. | SessionViewModel | SessionViewModelTest | HangulDecomposerTest, AnswerSheetTest, SessionRouteTest |
| FR-50 | 정답률 = 읽음/(읽음+아직)×100 반올림. 70% 이상: 🎉 "Session complete!" + 색종 | Result, SessionResult | — | ResultTest, NavigationTest |
| FR-51 | 3칸 타일: Read(✓n), Not yet(n), Accuracy(n%). | Result, SessionResult | — | ResultTest, NavigationTest |
| FR-52 | 오늘 첫 완료라 연속일이 늘었으면 🔥 "n day streak!" 카드(이전 값에서 n으로 0.6초 뒤 바뀜 | Result, SessionResult | ResultTest | ResultTest, NavigationTest |
| FR-53 | "Review these": 이번 세션 오답 간판 썸네일 2열(탭 → 상세). 없으면 "Perfect rou | Result, SessionResult | ResultTest | ResultTest, NavigationTest |
| FR-54 | 하단: "Continue" → 홈, "Study again" → 새 일반 세션. 시스템 뒤로가기 = Cont | Result | ResultTest | ResultTest, NavigationTest |
| FR-60 | 주제 필터 칩(All + 8개, 가로 스크롤), 정렬 버튼 → 정렬 대화상자(Recently saved /  | Saved, SavedQuery | — | StatsCalculatorsTest, SavedTest, DetailTest |
| FR-61 | 썸네일 2열(사진, 한글, 뜻) → 상세. 저장이 하나도 없으면 ⭐ 빈 화면, 필터 결과만 없으면 "No s | Saved, SavedQuery | SavedTest | StatsCalculatorsTest, SavedTest, DetailTest |
| FR-62 | 목록이 있으면 하단 "Practice these · n" → 해당 목록으로 연습 세션(FR-36c). | Saved, SavedQuery | — | StatsCalculatorsTest, SavedTest, DetailTest |
| FR-63 | 상세: 뒤로(온 곳으로: 저장/결과/카메라/진도 단상), ☆ 토글, 4:3 사진(탭 → 전체 사진), 정답  | AppRoot, CardProgress, Detail, SignDetail | DetailTest | StatsCalculatorsTest, SavedTest, DetailTest |
| FR-64 | 전체 사진 보기: 검은 배경에 사진 전체(비율 유지), 왼쪽 위 닫기(모든 뒤로 가기·닫기 버튼은 왼쪽 위로 | AnswerSheet | AnswerSheetTest, DetailTest | StatsCalculatorsTest, SavedTest, DetailTest |
| FR-70 | 3칸 통계 v1.11에서 삭제: 연속일은 학습 캘린더 위 "🔥 N-day streak"(FR-190), 마스 | ProgressScreen(FR-190·191로 대체) | ProgressTest(v1_11 old tiles gone) | StudyCalendarTest, ProgressTest |
| FR-71 | "This week" 막대 v1.11에서 학습 캘린더(FR-190)로 대체. 날짜를 누르면(TalkBack) | ProgressScreen(FR-190·191로 대체) | ProgressTest(v1_11 old tiles gone) | StudyCalendarTest, ProgressTest |
| FR-72 | "By topic" v1.11에서 TOP 3 단상(FR-191)으로 대체. 주제 학습은 홈 FR-16에서. | ProgressScreen(FR-190·191로 대체) | ProgressTest(v1_11 old tiles gone) | StudyCalendarTest, ProgressTest |
| FR-73 | 기록이 없으면 학습 캘린더 아래 📈 빈 화면 + "Start" 버튼(일반 세션). | Progress, ProgressStats | ProgressTest | StatsCalculatorsTest, ProgressTest |
| FR-80 | App language: English / 日本語 / 简体中文 선택 대화상자. 바꾸면 즉시 전체 UI·콘텐츠 | Settings, SettingsUseCases, SettingsViewModel | SettingsTest | SettingsUseCasesTest, SettingsTest, HelpScreensTest, ScenariosE2ETest(TC-E05) |
| FR-81 | Cards per session: 5 / 10 / 15 | Settings, SettingsUseCases, SettingsViewModel | SettingsTest | SettingsUseCasesTest, SettingsTest, HelpScreensTest, ScenariosE2ETest(TC-E05) |
| FR-82 | Highlight the sign to read (FR-23 켜기/끄기) | Settings, SettingsUseCases, SettingsViewModel | — | SettingsUseCasesTest, SettingsTest, HelpScreensTest, ScenariosE2ETest(TC-E05) |
| FR-83 | 읽기 보조 표시(영어: Show romanization / 일본어: 読みがな(カタカナ)を表示) | Settings, SettingsUseCases, SettingsViewModel | — | SettingsUseCasesTest, SettingsTest, HelpScreensTest, ScenariosE2ETest(TC-E05) |
| FR-84 | Topics → SCR-52: 주제 타일 토글, 최소 1개(마지막 1개를 끄려 하면 토스트), 전부 켜면 " | Settings, SettingsUseCases, SettingsViewModel, Topics | SettingsTest | SettingsUseCasesTest, SettingsTest, HelpScreensTest, ScenariosE2ETest(TC-E05) |
| FR-85 | Sound effects & voice: 끄면 효과음·자동 재생 중지(발음 버튼을 직접 누르면 재생). | Settings, SettingsUseCases, SettingsViewModel | — | SettingsUseCasesTest, SettingsTest, HelpScreensTest, ScenariosE2ETest(TC-E05) |
| FR-86 | Auto-play pronunciation (뒤집기·정답 패널 열림 시) | Settings, SettingsUseCases, SettingsViewModel | — | SettingsUseCasesTest, SettingsTest, HelpScreensTest, ScenariosE2ETest(TC-E05) |
| FR-87 | Voice: 내려받은 음성만 목록에 표시(Typecast 필재(영어 화면 Piljae) / Gemini Ko | Settings, SettingsUseCases, SettingsViewModel | SettingsTest | SettingsUseCasesTest, SettingsTest, HelpScreensTest, ScenariosE2ETest(TC-E05) |
| FR-88 | Speech speed: 0.5x / 0.75x / 1.0x (음높이 유지) | Settings, SettingsUseCases, SettingsViewModel | SettingsTest | SettingsUseCasesTest, SettingsTest, HelpScreensTest, ScenariosE2ETest(TC-E05) |
| FR-89 | Daily reminder 토글 + Reminder time(08:00/12:00/18:00/20:00/22 | PlatformPorts, Settings, SettingsScreen, SettingsUseCases, SettingsViewModel | ReminderTest, SettingsTest | SettingsUseCasesTest, SettingsTest, HelpScreensTest, ScenariosE2ETest(TC-E05) |
| FR-90 | Hangul chart → SCR-51: 탭 3개(Consonants 19 / Vowels 21 / Batc | Chart, HangulChart | HelpScreensTest, SettingsTest | SettingsUseCasesTest, SettingsTest, HelpScreensTest, ScenariosE2ETest(TC-E05) |
| FR-91 | Show tutorial again → 온보딩 1장부터, 끝나면 설정으로 복귀. | — | SettingsTest | SettingsUseCasesTest, SettingsTest, HelpScreensTest, ScenariosE2ETest(TC-E05) |
| FR-92 | Photo & voice credits → SCR-53: 사진 설명 문단(실사 출처·한글 패널 안내), 간판 | Credits | HelpScreensTest, SettingsTest | SettingsUseCasesTest, SettingsTest, HelpScreensTest, ScenariosE2ETest(TC-E05) |
| FR-93 | Reset progress → DLG-02 → 학습 상태(box·next·seen·known·unknown· | QueryUseCases, SettingsScreen, SettingsViewModel | — | SettingsUseCasesTest, SettingsTest, HelpScreensTest, ScenariosE2ETest(TC-E05) |
| FR-94 | Version 표시(빌드 versionName). 디버그 빌드는 길게 누르면 개발 메뉴(FR-124). | — | — | SettingsUseCasesTest, SettingsTest, HelpScreensTest, ScenariosE2ETest(TC-E05) |
| FR-95 | (v1.11) 설정 묶음 순서·행 아이콘·이모지 제목 | SettingsScreen, SettingIcons, SettingRow(icon), SettingsHeader, AiSettingsSection | SettingsTest | A11yAuditTest(settings) |
| FR-100 | 음성 3종: Typecast(필재), Gemini(Kore), Phone(기기 TTS). 앱 안의 음성 파일 | AudioUseCases, PlatformPorts, Settings | — | PronounceTest, AssetVoiceCatalogTest, SessionViewModelTest |
| FR-101 | 음성 선택 스위치(SCR-21, SCR-22, SCR-31): 버튼 3개(이름 + 부제). 해당 음성 파일이 | AudioUseCases, AudioViews, SessionViewModel, Speaker | SessionRouteTest, SessionViewModelTest | PronounceTest, AssetVoiceCatalogTest, SessionViewModelTest |
| FR-102 | 재생 순서: 선택 음성에 그 단어 파일이 있으면 재생(설정 속도) → 파일이 없거나 재생 실패 → 기기 TT | AndroidDeviceTts, AudioUseCases, AudioViews, PlatformPorts, SessionViewModel | — | PronounceTest, AssetVoiceCatalogTest, SessionViewModelTest |
| FR-103 | 기기에 한국어 TTS가 없을 때: 사용자가 직접 누른 경우 처음 1회 DLG-03(설정 열기 → `ACTIO | AudioUseCases, AudioViews, Settings | — | PronounceTest, AssetVoiceCatalogTest, SessionViewModelTest |
| FR-104 | 자동 재생은 소리 설정이 꺼져 있으면 하지 않는다. 직접 누른 재생은 소리 설정과 무관하게 재생한다. | AudioUseCases | — | PronounceTest, AssetVoiceCatalogTest, SessionViewModelTest |
| FR-110 | 매일 설정 시각(기기 시간대)에 알림 1회: 제목 "Time for today’s signs 🔥", 본문 " | PlatformPorts, ReminderNotifier, ReminderPolicy, SettingsUseCases, WorkManagerReminderScheduler | ReminderTest, SettingsUseCasesTest | LocaleAndReminderTest, SettingsUseCasesTest, ReminderTest |
| FR-111 | 오늘 이미 세션을 완료했으면 그날 알림은 보내지 않는다. | PlatformPorts, ReminderPolicy, SettingsUseCases, WorkManagerReminderScheduler | SettingsUseCasesTest | LocaleAndReminderTest, SettingsUseCasesTest, ReminderTest |
| FR-112 | 기기 재부팅·시간대 변경·앱 업데이트 후에도 예약이 유지된다(WorkManager). 토글을 끄면 예약 취소 | PlatformPorts, ReminderPolicy, SettingsUseCases, TimeChangeReceiver, WorkManagerReminderScheduler | ReminderTest, SettingsUseCasesTest | LocaleAndReminderTest, SettingsUseCasesTest, ReminderTest |
| FR-120 | 설정, 학습 상태, 통계(연속일, 마지막 완료일, 세션 수, 일별 판정 수, 완료일), 진행 중 세션, 온보 | JsonFileStore, StateRepositories | — | JsonFileStoreTest, JsonRepositoriesContractTest, RecoveryE2ETest, ScenariosE2ETest(TC-UI15), ComponentsTest, DevToolsTest |
| FR-121 | 저장은 판정·설정 변경 직후 수행하며 쓰기 도중 종료돼도 이전 상태가 보존된다(원자적 쓰기). 파일이 손상되 | JsonFileStore, StateRepositories | RecoveryE2ETest | JsonFileStoreTest, JsonRepositoriesContractTest, RecoveryE2ETest, ScenariosE2ETest(TC-UI15), ComponentsTest, DevToolsTest |
| FR-122 | 시스템 뒤로가기: 세션 → DLG-01, 정답 패널 → Got it, 대화상자 → 닫기, 상세 → 온 곳,  | AppRoot | ScenariosE2ETest | JsonFileStoreTest, JsonRepositoriesContractTest, RecoveryE2ETest, ScenariosE2ETest(TC-UI15), ComponentsTest, DevToolsTest |
| FR-123 | 토스트: 하단 알약 모양, 1.8초, 탭 바 화면에서는 탭 바 위, 세션에서는 버튼 위. | AppRoot, Overlays | ComponentsTest | JsonFileStoreTest, JsonRepositoriesContractTest, RecoveryE2ETest, ScenariosE2ETest(TC-UI15), ComponentsTest, DevToolsTest |
| FR-124 | 디버그 빌드 전용 개발 메뉴: 날짜 +1일, 샘플 진도 채우기(HTML Prototype tools와 같은  | DevClock, DevTools, QueryUseCases, SampleProgress, SettingsScreen | DevToolsTest, SampleProgressTest | JsonFileStoreTest, JsonRepositoriesContractTest, RecoveryE2ETest, ScenariosE2ETest(TC-UI15), ComponentsTest, DevToolsTest |
| LR-01 | 지원 언어 en(기본·대체 언어), ja, zh(간체, v1.4). 앱 언어는 설정(FR-80)과 Andro | AppCompatAppLocale, Lang, LocaleResolver, MainActivity, PlatformPorts | — | StringsResourcesTest, LocaleAndReminderTest, AssetContentRepositoryTest, L10nTest, LocaleTabsTest, JaScreensShots, PseudoLocaleShots |
| LR-02 | 첫 실행 언어: 기기 언어가 ja면 ja, zh(모든 지역)면 zh, 그 외(ko 포함) en. | SettingsSource | LocaleAndReminderTest | StringsResourcesTest, LocaleAndReminderTest, AssetContentRepositoryTest, L10nTest, LocaleTabsTest, JaScreensShots, PseudoLocaleShots |
| LR-03 | 모든 UI 문구는 `content/strings.json` 한 곳에서 관리하고, 빌드 도구(`tools/ge | UiText | StringsResourcesTest | StringsResourcesTest, LocaleAndReminderTest, AssetContentRepositoryTest, L10nTest, LocaleTabsTest, JaScreensShots, PseudoLocaleShots |
| LR-04 | 간판 콘텐츠는 `signs.json`의 `l10n.{lang}`에 reading(읽기 보조), meaning | CurrentLang, Sign | HelpScreensTest, SignTest | StringsResourcesTest, LocaleAndReminderTest, AssetContentRepositoryTest, L10nTest, LocaleTabsTest, JaScreensShots, PseudoLocaleShots |
| LR-05 | 읽기 보조: en·zh = 개정 로마자 표기(Revised Romanization), ja = 가타카나 근사 | Sign | AssetContentRepositoryTest | StringsResourcesTest, LocaleAndReminderTest, AssetContentRepositoryTest, L10nTest, LocaleTabsTest, JaScreensShots, PseudoLocaleShots |
| LR-06 | 복수형: 영어는 one/other 구분(Android plurals), 일본어·중국어는 단일 형태. | — | — | StringsResourcesTest, LocaleAndReminderTest, AssetContentRepositoryTest, L10nTest, LocaleTabsTest, JaScreensShots, PseudoLocaleShots |
| LR-07 | 날짜·요일·숫자·퍼센트는 사용자 언어 로캘로 표기. 학습 캘린더(v1.11) 요일 머리글은 로캘의 짧은 이름 | Dates, Progress.weekdayHeaders·monthTitle | ProgressTest(FR-190 headers) | StringsResourcesTest, LocaleAndReminderTest, AssetContentRepositoryTest, L10nTest, LocaleTabsTest, JaScreensShots, PseudoLocaleShots |
| LR-08 | 글꼴: 한글 Noto Sans KR, 일본어 Noto Sans JP, 중국어 Noto Sans SC(시스템  | — | — | StringsResourcesTest, LocaleAndReminderTest, AssetContentRepositoryTest, L10nTest, LocaleTabsTest, JaScreensShots, PseudoLocaleShots |
| LR-09 | 문구 길이: 일본어·영어 모두 버튼 1줄, 제목 최대 2줄에 맞도록 레이아웃이 줄바꿈·축소를 허용한다. 독일 | AutoSizeText, FitToHeight | CoreScreensShots | StringsResourcesTest, LocaleAndReminderTest, AssetContentRepositoryTest, L10nTest, LocaleTabsTest, JaScreensShots, PseudoLocaleShots |
| LR-10 | 언어를 바꿔도 학습 상태·설정·진행 중 세션은 유지된다. | — | — | StringsResourcesTest, LocaleAndReminderTest, AssetContentRepositoryTest, L10nTest, LocaleTabsTest, JaScreensShots, PseudoLocaleShots |
| LR-11 | 알림 문구, 접근성 설명(contentDescription), 대화상자, 토스트까지 모두 현지화한다. | — | L10nTest | StringsResourcesTest, LocaleAndReminderTest, AssetContentRepositoryTest, L10nTest, LocaleTabsTest, JaScreensShots, PseudoLocaleShots |
| NFR-01 | 콜드 스타트 → 스플래시 표시 1초 이내, 스와이프 중 60fps(프레임 드롭 5% 미만, 중급 기기 기준) | AssetImageLoader, SignSwipeApp | PerformanceTest | PerformanceTest, ArchitectureTest, A11yAuditTest, FontScaleTest, LargeFontShots, 릴리스 빌드(R8) |
| NFR-02 | 학습·음성·기기 OCR 등 모든 기본 기능이 네트워크 없이 동작. v1.10의 선택 기능 "Ask AI"(F | AssetImageLoader | — | PerformanceTest, ArchitectureTest, A11yAuditTest, FontScaleTest, LargeFontShots, 릴리스 빌드(R8) |
| NFR-03 | 학습 기록 유실 0(원자적 쓰기), 크래시 0(개발 단계 수동 시나리오 + 자동 테스트). | SignSwipeApp | — | PerformanceTest, ArchitectureTest, A11yAuditTest, FontScaleTest, LargeFontShots, 릴리스 빌드(R8) |
| NFR-04 | 터치 영역 48dp 이상, 모든 아이콘 버튼 contentDescription, TalkBack으로 카드 판 | AudioViews, AutoSizeText, FitToHeight | A11yAuditTest, GestureDeckTest | PerformanceTest, ArchitectureTest, A11yAuditTest, FontScaleTest, LargeFontShots, 릴리스 빌드(R8) |
| NFR-05 | APK 40MB 이하(사진 webp, 음성 mp3 64kbps). | — | — | PerformanceTest, ArchitectureTest, A11yAuditTest, FontScaleTest, LargeFontShots, 릴리스 빌드(R8) |
| NFR-06 | 데이터는 기기 내부에만 저장, 수집·전송 없음. 백업 시 학습 기록만 Android 자동 백업 허용. | — | — | PerformanceTest, ArchitectureTest, A11yAuditTest, FontScaleTest, LargeFontShots, 릴리스 빌드(R8) |
| NFR-07 | 경량 헥사고날 구조, 의존성 주입, TDD(`docs/DESIGN.md`). 도메인 로직 테스트 커버리지 9 | — | — | PerformanceTest, ArchitectureTest, A11yAuditTest, FontScaleTest, LargeFontShots, 릴리스 빌드(R8) |
| NFR-08 | Android 8.0~15, 화면 폭 320~480dp(세로 고정), 제스처·3버튼 내비게이션 모두. | — | — | PerformanceTest, ArchitectureTest, A11yAuditTest, FontScaleTest, LargeFontShots, 릴리스 빌드(R8) |
| NFR-09 | 밝은 테마만(v1.8부터 흰 바탕 플랫 디자인, 언어별 포인트 색 FR-150). 시스템 다크 모드에서도 밝 | — | — | PerformanceTest, ArchitectureTest, A11yAuditTest, FontScaleTest, LargeFontShots, 릴리스 빌드(R8) |

## v1.3 추가 요구사항
| ID | 요구사항(요약) | 구현 | 테스트 |
|---|---|---|---|
| FR-130 | TOP 10 지역 주제·간판 40장, 홈 순위 카드(순위·방문율·출처) | Category.LOCAL, Course, ContentMapper.parseCourses, AssetContentRepository.courses, HomeScreen.CourseRow, content/courses.json | CourseTest, AssetContentRepositoryTest(FR-131 TOP 10…, parseCourses…), HomeTest(FR-131 TOP 10 region cards…), SignTest |
| FR-131 | 코스 세션: 모든 정류장을 코스 순서로, 10장 제한 없음 | SessionMode.Course, QueueBuilder, HomeViewModel(HomeAction.Course) | QueueBuilderTest(FR-131 ×2), HomeTest(view model starts a course…) |
| NFR-10 / SEC-01 | INTERNET 권한 없음, 자산 내장 | AndroidManifest | SecurityAuditTest(SEC-01) |
| SEC-02 | 음성 SHA-256 검증 후 재생, 불일치 시 대체 | AssetVoiceCatalog.intact, tools/gemini_tts.py(write_manifest) | AssetVoiceCatalogTest(SEC-02 ×2) |
| SEC-03 | 외부 노출 구성요소는 런처 화면 하나 | AndroidManifest | SecurityAuditTest(SEC-03) |
| SEC-04 | 키·비밀번호·개인키 미포함 | .gitignore, app/build.gradle.kts(key.properties) | SecurityAuditTest(SEC-04) |
| LR-12 | 중국어(간체) 지원: UI 201문구, 간판 180장 설명, TOP 10 코스, 자모표. 중국 관광객이 방한 | Lang.ZH, content/strings.json·signs.json·courses.json·hangul_chart.json(zh), values-zh, SettingsScreen.langLabel | L10nTest(LR-12 ×2), AssetContentRepositoryTest(TC-A07·languages), ZhScreensShots |
| LR-13 | 중국어 번체(대만식): zh-TW·HK·MO·Hant 기기는 번체, OpenCC + 대만 표현, 비취 테마 | Lang.ZH_TW·Lang.of, LocaleResolver, langOf(CurrentLang), tools/gen_zh_tw.py, values-zh-rTW/rHK/rMO, AppTheme.JADE | TraditionalChineseTest, L10nTest(LR-13), LangThemeTest, StringsResourcesTest, ZhTwScreensShots |
| LR-14 | 한국어 (개발자 버전): UI 280키·코스 한국어, 간판 설명은 영어 대체 | Lang.KO, strings.json(ko, lang.ko), values-ko, courses.json(ko), langLabel, GeminiSignExplainer(Korean) | L10nTest(v1_14_1 developer Korean), AssetContentRepositoryTest(TC-A07) |
| FR-140 | 카메라·OCR·180장 매칭 | SignMatcher, MatchScannedText, MlKitTextReader, ScanRoute/CameraPreview, Routes.SCAN, HomeScreen(home:scan) | SignMatcherTest(×7), ScanTest(FR-140 ×3) |
| FR-141 | 결과 목록 → 상세 | ScanScreen.ResultPanel/MatchRow | ScanTest(FR-141 ×2) |
| FR-142 | 없는 간판 음절 분해·발음, 한글 없음 안내 | SyllableBreakdown, ScanViewModel.say | MatchScannedTextTest, ScanTest(FR-142 ×2) |
| FR-143 | 권한 없음·갤러리·사진 미저장 | ScanRoute(PickVisualMedia), PhotoLoader, AndroidManifest(CAMERA, INTERNET remove) | ScanTest(FR-143), SecurityAuditTest(SEC-01) |
| FR-150 | 언어별 테마 | LangTheme, Palette(활성 테마 상태), SignSwipeTheme(lang), PopStyle(사용 시점 색), SettingsScreen(settings:theme), prototype `html:lang()` | LangThemeTest(×3), Ja/Zh 화면 캡처 |
| FR-160 | 명소 TOP 10 | CourseKind.SPOT, courses.json(kind=spot), HomeScreen(home:spots), prototype courseSection | AssetContentRepositoryTest(FR-160), HomeTest |
| FR-161 | 영어 우선 화면 | CourseText.place, Course.place(), speakerLabel, credits 문구 | AssetContentRepositoryTest(v1_7 English-first), CourseTest, SettingsTest |
| FR-170 | 연령대 선택·기본값 | AgeGroup, AgeProfile, SettingsChange.Age, age_profiles.json, AgePicker(온보딩), 설정 Age range | AgeTest, SettingsUseCasesTest(FR-170), AgeFeatureTest, StateRepositoriesContract |
| FR-171 | 연령대 추천 간판 우선 | QueueBuilder(focus), StartSession | QueueBuilderAgeTest, LearningUseCasesTest(FR-171), AgeFeatureTest |
| FR-172 | 홈 연령대 추천 코스 | GetAgeRecommendation, HomeViewModel.forYou, HomeScreen(home:forYou) | AgeRecommendationTest, AgeFeatureTest |
| FR-180 | AI로 사진 읽기 | SignExplainer 포트, GeminiSignExplainer, ExplainWithAi, ScanViewModel.askAi, AiCard | GeminiSignExplainerTest, AiTest, ScanTest(FR-180) |
| FR-181 | 하루 5회·캐시·실제 응답만 차감 | AiQuota, AiUsage, JsonAiUsageRepository, ExplainWithAi | AiTest(FR-181), ScanTest(FR-181) |
| FR-182 | 사용자 AI 키 | AiKeyStore, KeystoreAiKeyStore, UpdateAiKey, AiSettingsSection | AiTest(FR-182), AiSettingsTest |
| SEC-05/06 | HTTPS 전용·텔레메트리 제거·키 암호화 | network_security_config, 매니페스트 datatransport 제거, UrlConnectionPost | SecurityAuditTest(SEC-01, SEC-05), GeminiSignExplainerTest(SEC-05) |

| FR-190 | 학습 캘린더(홈 요일 줄 제거) | StudyCalendar.month, CalendarMonth, GetProgressStats(month), ProgressScreen.CalendarCard, HomeScreen(진도 칸) | StudyCalendarTest(FR-190), ProgressTest(FR-190), HomeTest(v1_11) |
| FR-191 | 많이 맞힌 간판 TOP 3 단상 | StudyCalendar.podium, PodiumEntry, ProgressScreen.Podium | StudyCalendarTest(FR-191), ProgressTest(FR-191), A11yAuditTest(progress) |
| FR-192 | TOP 10 캐주얼 지도 | GeoPoint, Course.icon·pin, CourseMap, MapArea, ContentMapper(pin), MapScreen, KoreaShapes, Routes.MAP | CourseMapTest, AssetContentRepositoryTest(FR-192), MapTest, A11yAuditTest(map) |
| FR-193 | 온보딩 줄바꿈·나이/주제 2단계·카메라 문구 | strings.json(ob.*.body, scan.privacy), CategoriesScreen(AgeStep·TopicStep) | OnboardingTest(v1_11), AgeFeatureTest, ScenariosE2ETest |
| FR-194 | 코스 카드 사진 + 장소 | HomeScreen.CourseRow | HomeTest(FR-131) |
| FR-195 | 설정 아이콘·이모지 묶음·오른쪽 정렬 | SettingRow(icon), RowIcon, RowChevron, SettingsHeader, SettingIcons | SettingsTest, A11yAuditTest(settings) |
| FR-196 | 마스코트 까비 4표정(기본·읽는 중·웃음·헷갈림)을 화면 상황마다 | Kabi.kt(KabiMood, Kabi), EmptyState, SplashScreen, HomeScreen, Onboarding, Categories, Result, PraiseFlash, ScanScreen, AiSettingsSection, AboutKabi, CreditsScreen | KabiTest, AiSettingsTest, ScanTest |
| FR-197 | 앱 아이콘(#FFD66B 까비·원형·테마)·알림 아이콘, 이름 KL / Kabi Lens | mipmap-*/ic_launcher*, mipmap-anydpi-v26, drawable-*/ic_notification.png, colors.xml, strings.json(app.name·app.fullName·kabi.name·credits.kabi) | KabiTest, AppSmokeTest |
| FR-198 | 카드 단어가 보이는 실제 간판 사진만(v1.14.1 합성 0장, 105장) | assets/signs/*.webp, content/signs.json(image_credit·target_box) | AssetContentRepositoryTest(R6 v1_14) |
| FR-199 | 브랜드 주제 6장 | Category.BRANDS, Labels.categoryLabel, strings.json(category.brands), signs.json(brands) | AssetContentRepositoryTest(TC-A06), AppSmokeTest |
| FR-202 | 확답은 간판 글자가 한 단어로 그대로 있을 때만, 비슷한 글자는 추측으로 묻기, 확답 오답률 1% 미만 | SignMatcher(words·verbatim·endsAsWord), ScanOutcome.found/maybe, ScanScreen(MatchRow guess), ScanViewModel | ScanAccuracyTest, SignMatcherTest, ScanTest |
| FR-203 | AI 답의 모든 한글 줄로 앱 간판 2차 확인 | AiReading.lines, GeminiSignExplainer(prompt·parse), ExplainWithAi(content), AiAnswer.Read.matches, AiCard | AiTest, GeminiSignExplainerTest, ScanTest |
| FR-201 | 계절 장식: 까비 계절 옷, 홈 이번 계절 간판 6장, 계절 축하 효과, 캘린더 계절 색, 설정 켜기/끄기 | Season, Settings.seasonal, GetSeasonalPicks, content/seasons.json, ContentMapper.parseSeasons, LocalSeason, Kabi, HomeScreen.SeasonRow, Result.Confetti, Progress.DayCell, SettingsScreen(settings:seasonal) | SeasonalTest, SeasonalTouchesTest |
| FR-200 | 디자인 2차 검토: 튜토리얼 반복 제거, 주제 선택 테두리만, 출처 맨 아래, 제목 크게·항목 작게, 단상 이름 한 줄 | strings.json(ob.2), CategoryTile, HomeScreen(SourceNote), SectionHeader, SettingsHeader, SettingRow, Progress.Podium | OnboardingTest(v1_14_1 ×2), HomeTest(v1_14_1) |
| FR-204 | 여러 간판 사진: 조준 틀만 읽기(빗나가면 가장 가까운 간판), 사진 위 번호 상자(최대 10, 눌러서 그 간판만), AI에는 고른 부분만 | SignSpots, OcrLine, Area, ScanFocus, FrameMapper, MatchScannedText.withBoxes/forSpot, TextReader.readLines, MlKitTextReader, ScanViewModel(read frame·selectSpot·crop), ScanScreen(PhotoSpots·Viewfinder onFrame), strings scan.spots·spotsHint·inFrame·spotN·spotA11y·ai.noteCrop | SignSpotsTest, MatchScannedTextTest, MultiSignScanTest, ScanTest(FR-204 ×3), CoreScreensShots.scanMulti |
| FR-41a | 간판 전체 읽기("On the sign"): 사진 속 전체 글자 + 부분별 풀이 23장 | Sign.fullSign, SignText.fullParts, SignDto.full, SignTextDto.full, AnswerBody, strings answer.fullSign | SignTest, AssetContentRepositoryTest(v1_17), AnswerSheetTest(v1_17) |
| FR-17 (v1.16.6) | 하단 탭 5개(Map 추가) | Routes.TABS, TabScreen, MapRoute(onBack = null) | NavigationTest(Map 탭) |
| FR-11 (v1.16.4) | 오늘 완료 인사 | Greeting.TODAY, HomeSummaryCalculator, strings home.hello.today | StatsCalculatorsTest(Q-17), QaCopyTest |
| FR-51 (v1.16.5) | 틀린 적 있는 카드는 Not yet | StreakPolicy.finish | StreakPolicyTest(Q-19) |
| FR-89a (v1.16.5) | 알림 권한을 다시 물을 수 없을 때 설정 안내 | afterNotificationRequest, NotificationsOffDialog | ReminderPermissionTest |
| FR-123 (v1.16.3) | 토스트는 내비게이션 바 위 | toastBottom(route, navBar) | ToastPlacementTest |
| FR-192 (v1.16.3·1.16.8) | 지도 핀·이름 겹침·잘림 없음, 필터 시 카드 닫기 | PinLayout, MapBox, prototype pinLayout() | PinLayoutTest, MapTest(Q-04·Q-07) |
| QA 문구(v1.16.4) | 실제 탭 이름, 일본어 주제명, 언어 이름, 대만 용어, 계절 제목, 정렬 라벨, 미국식 철자, 튜토리얼 가타카나 | strings.json, gen_zh_tw.py(TW_PHRASES·OWN), signs.json, demoReading | QaCopyTest, OnboardingTest(Q-10), L10nTest |
| QA 화면(v1.16.3·1.16.8) | 자모 분해 자동 스크롤, 튜토리얼 점 대비, 제목 구 단위 줄바꿈, 계절 카드 이름 | AnswerBody(BringIntoView), pageDotColor, SignSwipeTypography(LineBreak.Heading), SignThumb(AutoSizeText·thumbMeaning) | AnswerSheetTest(Q-13), PageDotsTest, SignThumbFitTest |
| Q-03 (v1.16.5) | 명소 코스 표지 = 그 장소 간판(경복궁역 s205 추가) | signs.json s205, courses.json | AssetContentRepositoryTest(Q-03) |

