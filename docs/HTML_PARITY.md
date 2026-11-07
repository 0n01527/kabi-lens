# HTML 프로토타입 ↔ Android 대조 체크리스트 (Phase 29, v1.2 갱신 · v1.10~v1.13 추가)

기준: `design/prototype.html` v1.2 (파스텔 하늘색 네오팝 테마). HTML이 우선한다. v1.2 대조는 2026-10-24에 다시 캡처해 확인했다.
방법: Playwright(Chromium)로 프로토타입 화면을 `#phone` 영역만 캡처하고, Robolectric(NATIVE 그래픽)으로 같은 화면을 캡처해 나란히 비교했다.
- 프로토타입 캡처: `tools/` 없이 임시 스크립트로 생성
- 앱 캡처: `./gradlew :app:testDebugUnitTest --tests '*Shots*'` → `build/shots/`
  - 기본 / `ja-` / `font130-` / `xa-` 변형이 있다.

| 화면 | 항목 | HTML | Android | 결과 |
|---|---|---|---|---|
| SCR-10 홈 | 머리말·연속일 알약·주간 원(🔥/점선) | 동일 | 동일 | 일치 |
| SCR-10 홈 | 히어로 사진 1장 + 제목·부제(예상 시간) + 시작 버튼 | 동일 | 동일 | 일치(v1.2) |
| SCR-10 홈 | 진도 3칸(아이콘·숫자·라벨) | 라벨 10px 대문자 | 같음, 좁으면 자동 축소 | 일치(+LR-09) |
| SCR-20 세션 | 상단 닫기·소리(34px), 진행 막대, 3:4 카드 가운데, 더미 3장(12/23/33px, .95/.90/.85, 회전 없음) | 동일 수치 | `DeckStack`·`aspectRatio(3/4)` | 일치(v1.2) |
| SCR-20 세션 | 간판 바깥 6px 강조 테두리 + "READ THIS", REVIEW/AGAIN 배지(NEW 없음), 출처 | 동일 | 동일 | 일치(v1.2) |
| SCR-20 세션 | 버튼 3개(아직 62/Undo 48/읽음 62), 끌기 중 1.15배 | 동일 | 동일 | 일치(v1.2) |
| SCR-21 뒷면 | PEEKED 배지, 한글 44/34px(700), 읽기·[발음], 발음 64px, 음성 스위치, 뜻, "Tap to flip back" | 동일 | 동일, 작은 화면은 전체 축소 | 일치(+NFR-04) |
| SCR-22 시트 | 막 .45, 사진 띠 150px, 머리(학사모)·손잡이, 음절 블록, 태그, 팁, Got it(코랄 외곽선) | 동일 | 동일 | 일치 |
| SCR-22 시트 | 아래로 100px 끌면 닫힘, 뒤로/Enter/Esc | 동일 | 동일 | 일치 |
| SCR-24 결과 | 🎉/💪, 3칸 타일(색 머리띠), 색종이 46조각 | 동일 | 동일 | 일치 |
| SCR-24 결과 | 연속일 카드 테두리 | `border-color: var(--streak)` 주황 | 검정이었음 | **수정**: 주황 테두리·진한 주황 그림자 |
| SCR-30 저장 | 칩 가로 스크롤(모든 칩 외곽선, 선택 칩 하늘색+굵은 외곽선), 정렬 아이콘, 썸네일 2열, Practice 버튼(하늘색) | 동일 | 동일 | 일치(v1.2) |
| SCR-31 상세 | 4:3 사진, 정답 본문(☆는 상단), 학습 카드, 출처 링크 | 동일 | 동일 | 일치 |
| SCR-40 진도 | 3칸, 주간 막대(오늘 그라데이션), 주제 2색 막대 | 빈 날 6px 막대 | 빈 날 막대 없었음(P22에서 수정) | 일치 |
| SCR-50 설정 | 그룹 5개, 토글, 값+›, 알림 꺼짐 시 시각 흐림 | 동일 | 동일 | 일치 |
| SCR-51 자모표 | 같은 폭 탭 3개, 4열 칸(자모+읽기), 받침 7행(대표 자모·받침들·예시 단어 [발음]·소리 아이콘, 탭하면 예시 단어 재생) | 동일 | 동일 | 일치(v1.2) |
| SCR-53 크레딧 | 실사 사진 설명, 140개 목록(한글 18/뜻 12/출처 11), 음성 3종(미다운로드 표시), 글꼴 | 동일 | 동일 | 일치(v1.2) |
| 공통 | 뒤로 가기·닫기 버튼 왼쪽 위(사진 확대 닫기 포함) | 동일 | 동일 | 일치(v1.2) |
| 공통 | 토스트 1.8초, 칭찬 플래시 0.7초, 효과음 660→990Hz/330Hz | 동일 | 동일 | 일치 |

## 의도적으로 다른 점

- **음성 스위치 높이:** HTML은 약 40px, 앱은 48dp예요. 접근성 터치 영역(NFR-04) 때문이에요.
- **긴 문구 처리:** 자동 축소와 카드 뒷면 축소는 HTML에 없는 동작이에요. LR-09와 글자 크기 130% 대응으로 넣었어요.
- **주간 막대 폭:** 34dp로 48dp보다 좁아요. 차트라서 예외로 두었고, 이유는 `A11yAuditTest`에 적어 두었어요. (v1.11에서 주간 막대는 학습 캘린더로 바뀌어 앱에는 없어요.)
- **"Prototype tools" 패널:** 앱에서는 debug 빌드 전용 개발 메뉴예요. 설정의 Version을 길게 누르면 열려요.
  - 테마 전환과 모션 줄이기는 시스템 설정을 따라요.

## v1.8~v1.10 대조 (2026-10-31)
프로토타입은 v1.8 플랫 디자인을 CSS 덮어쓰기 블록으로 반영했다(흰 바탕·1px 선·평평한 버튼·검정/회색 칩·밑줄 탭·대문자 해제).

| 화면 | 항목 | HTML | Android | 결과 |
|---|---|---|---|---|
| 전체 | 흰 바탕, 1px 선, 딱딱한 그림자 없음, 언어별 진한 포인트 + 흰 글자 버튼 | 동일 | 동일 | 일치 |
| SCR-02 주제 선택 | 연령대 칩 5개(선택 안 해도 진행) | 동일 | 동일 | 일치 |
| SCR-10 홈 | "Picked for your age" 코스 줄(순위·비율 없음) | 동일 | 동일 | 일치 |
| SCR-50 설정 | Age range 행, AI sign reading(키·오늘 남은 횟수) | 키 저장은 켜기/끄기로 흉내 | 가림 입력·Keystore 암호화 | 의도된 차이 |
| SCR-60 카메라 | 앱에 없는 간판 → AI 카드(하루 5회, 같은 간판 캐시) | 6번째 표본 "하늘라면", 1.2초 뒤 가짜 답(통신 없음) | Gemini flash-lite 실제 호출 | 의도된 차이 |


## v1.11 대조 (2026-10-31)
v1.11 디자인 전문가 검토는 안드로이드 앱(1.11.0)에 먼저 넣고, 같은 날 HTML 프로토타입과 아이폰 웹앱에도 반영했다(v1.11.1). Playwright로 첫 실행 → 나이 → 주제 → 세션 → 홈 → 지도 → 코스 시작, 진도 캘린더·단상 → 상세, 설정, 일본어·중국어, 카메라 문구를 돌려 콘솔 오류 0을 확인했다.

| 화면 | 항목 | HTML | Android | 결과 |
|---|---|---|---|---|
| SCR-01 온보딩 | 튜토리얼 본문 짧은 줄 3개 | `white-space:pre-line` | 문자열 `\n` | 일치 |
| SCR-02 주제 선택 | 1단계 나이(고르기 전 Continue 꺼짐·안내) → 2단계 주제(← 뒤로) | 동일 | 동일 | 일치 |
| SCR-10 홈 | 요일 줄 없음, 진도 칸이 인사말 바로 아래, 주제 8개, "See all" 없음 | 동일 | 동일 | 일치 |
| SCR-10 홈 | 코스 카드 사진 + 장소 + 비율 한 줄, 줄 머리 "🗺️ Map" | 동일 | 동일 | 일치 |
| SCR-11 지도 | 전국 지도 + 서울·부산 확대, 지역 원·명소 네모, TOP 3 배지, 필터, 핀 → 카드 → 코스 | SVG + HTML 핀 | Canvas + Compose 핀 | 일치(같은 외곽선·좌표) |
| SCR-40 진도 | 학습 캘린더(요일 단어, 이전 달만), TOP 3 단상 → 상세 | 동일 | 동일 | 일치 |
| SCR-50 설정 | 행 색 아이콘, 이모지 묶음 제목, 테마 행, 오른쪽 정렬, 버전(v1.13: 1.13.0) | 동일 | 동일 | 일치 |
| SCR-60 카메라 | 개인정보 문구 두 줄 | 동일 | 동일 | 일치 |
| 문자열 | 쓰지 않게 된 키 8개(home.progress·home.seeAll·progress.week·progress.byTopic·stat.studied·week.initials·home.reviews·home.newSigns) 삭제 → en/ja/zh 273키 | — | — | 정리 |

## v1.12~v1.13 대조 (2026-10-31)
번체 중국어와 까비를 앱(1.13.0)과 HTML 프로토타입·아이폰 웹앱에 같은 날 넣었다. Playwright로 簡体/繁體 전환, 까비가 나오는 화면을 돌려 콘솔 오류 0을 확인했다.

| 화면 | 항목 | HTML | Android | 결과 |
|---|---|---|---|---|
| 언어 | 繁體中文(zh-TW), 비취 테마, 번체 글꼴 | `html:lang(zh-TW)`, Noto Sans TC | values-zh-rTW/HK/MO, JADE | 일치 |
| SCR-00 스플래시 | 까비(읽는 중) + "Kabi Lens" | SVG(`design/kabi`) | PNG drawable | 일치 |
| SCR-10 홈 | 상단 "Kabi Lens", 인사말 옆 까비 | 동일 | 동일 | 일치 |
| SCR-01·02 온보딩 | 까비 기본(튜토리얼·나이 단계) | 동일 | 동일 | 일치 |
| 빈 화면 | 이모지 대신 까비 기본 | 동일 | 동일 | 일치 |
| SCR-24 결과·칭찬 | 까비 웃음 | 동일 | 동일 | 일치 |
| SCR-60 카메라 | 판독 중 읽는 표정, 찾음 웃음, 실패·없음 헷갈림, AI 묻는 중·답·실패 | 동일 | 동일 | 일치 |
| SCR-50 설정 | ℹ️ About 첫 줄 까비 + Kabi Lens + 소개 | 동일 | 동일 | 일치 |
| 출처 | 까비·아이콘 출처 줄(웃는 까비) | 동일 | 동일 | 일치 |
| 아이콘 | 홈 화면 아이콘 | 웹앱 apple-touch-icon(까비) | 적응형 아이콘·알림 아이콘 | 일치 |
| AI 키 오류 | 잘못된 키 → 헷갈린 까비 | 표본(키 켜기/끄기만) | 있음 | HTML 생략(표본) |

## v1.15 대조 (2026-11-01)
| 항목 | 내용 | HTML | 앱 | 결과 |
|---|---|---|---|---|
| 계절 판별 | 3~5 봄, 6~8 여름, 9~11 가을, 12~2 겨울 | `seasonOf(now())` | `Season.of(clock.today())` | 일치 |
| 까비 계절 옷 | 모든 표정 위 덧그림 | `.kso` SVG(`design/kabi/season`) | `kkabi_season_<key>` PNG | 일치 |
| SCR-10 홈 | 🍁 이번 계절 간판 · 가을 + Learn these, 사진 카드 6장 → 한 번에 학습 | `seasonSection()`, `startSession({season})` | `SeasonRow`, `HomeAction.Season` | 일치 |
| SCR-24 결과 | 꽃잎·물방울·나뭇잎·눈송이, 동작 줄이기면 없음 | `.confetti i.sp/su/au/wi` | `Confetti()` 계절 모양 | 일치 |
| SCR-40 캘린더 | 오늘 동그라미 계절 색 + 작은 표시 | `.d.td.sea` | `DayCell` accent + `cal:season` | 일치 |
| SCR-50 설정 | Learning › Seasonal touches(기본 켜짐) | `data-toggle="seasonal"` | `settings:seasonal` | 일치 |
| 계절 바꿔 보기 | 프로토타입 도구 Season ⟳ | 있음 | 없음(날짜를 따름) | HTML 전용 도구 |

## v1.16 대조 (2026-11-02)
| 항목 | 내용 | HTML | 앱 | 결과 |
|---|---|---|---|---|
| SCR-60 추측 | "Not sure. Is it one of these?" + "약국?" 카드 + AI 카드 | 표본 7번째(약곡, 흐린 약국) `scanMaybe()` | `ScanOutcome.maybe`, `MatchRow(guess)` | 일치 |
| SCR-60 AI 확인 | "AI checked it: this sign is in Kabi Lens" + 간판 카드 | 표본(Ask AI 누르면) | `AiAnswer.Read.matches` | 일치(HTML은 흉내) |
| 확답 규칙 | 단어 규칙·오답률 측정 | 없음(표본만) | `SignMatcher`, `ScanAccuracyTest` | HTML 생략 |

## v1.16.2~v1.17 대조 (2026-11-07)
| 항목 | 내용 | HTML | 앱 | 결과 |
|---|---|---|---|---|
| 하단 탭 | Learn · Saved · Map · Progress · Profile | `tabs()` 5칸 | `TabScreen` 5칸 | 일치 |
| 지도 핀 | 겹침·잘림 없는 배치(밀기 + 빈 자리 + 막는 이름 옮기기) | `pinLayout()`(JS) | `PinLayout`(core) | 일치(같은 알고리즘, 5개 언어 브라우저 검사 겹침 0) |
| 계절 카드 | 긴 이름 줄이기, 설명 끝 괄호 빼기 | `fitKo()`, `thumbCap()` | `AutoSizeText`, `thumbMeaning()` | 일치 |
| 튜토리얼 점 | 다른 쪽 점 회색(#8B95A1) | `.ob-dots i:not(.on)` | `pageDotColor` | 일치 |
| 오늘 완료 인사 | "Today’s done! Up for a few more?" | `home.hello.today` | `Greeting.TODAY` | 일치 |
| 간판 전체 | "On the sign" 블록 + 풀이 | `answerBody()` `.ans-full` | `AnswerBody` `answer:full` | 일치 |
| SCR-60 여러 간판 | "Signs in this photo", 번호 상자, 고르면 "We read · Sign n", 앱에 없으면 부분만 AI | 표본 8번째 '상가' `scanArcade()` + `ARCADE`(앱 결과 그대로) | `PhotoSpots`, `selectSpot`, `crop` | 일치(HTML은 표본) |
| 조준 틀 | 틀 안만 읽기 | 안내 문구만 | `FrameMapper`, `ScanFocus` | HTML 생략(실제 카메라 없음) |
| 아이콘 | 팻말 "KL" | 해당 없음 | mipmap | 앱 전용 |

