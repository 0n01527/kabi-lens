# Sign Swipe (간판 스와이프) — PRD + SRS 통합 문서 v1.0

| 항목 | 내용 |
|---|---|
| 문서 버전 | **v1.0** (2026-10-21) — Android 네이티브(Kotlin) 개발 착수용 확정본 |
| 기준 화면 | **`design/prototype.html` (Prototype v1.0)** — 이 HTML이 화면·동작의 최우선 기준이다. 문서와 HTML이 다르면 HTML을 따른다. |
| 콘텐츠 원본 | `content/signs.json`, `content/hangul_chart.json`, `content/strings.json`, `assets/signs/*.webp`, `voice_cache/*` |
| 플랫폼 | Android 네이티브 앱, Kotlin, Jetpack Compose (iOS·웹은 범위 밖) |
| 지원 언어 | UI·설명 언어: **영어(기본), 일본어**. 이후 언어는 코드 변경 없이 추가 (§9) |
| 용도 | 개인 학습용(비상업). 공개 배포 전 음성·이미지 라이선스 재검토 필요 (§15) |
| 후속 문서 | 구현 설계서 `docs/DESIGN.md`, 구현 계획서 `docs/IMPLEMENTATION_PLAN.md` |

> 문서 표기: **FR** 기능 요구사항, **LR** 다국어 요구사항, **NFR** 비기능 요구사항, **DR** 데이터 요구사항, **SCR/DLG** 화면/대화상자. "필수"는 v1.0 출시에 반드시 포함, "선택"은 시간이 남으면 포함.

---

## Part A. PRD (제품 요구사항)

### 1. 개요

#### 1.1 배경
한국을 찾는 외국인 상당수는 한글 자모를 어느 정도 익혔지만, 실제 거리에서 간판을 빠르게 읽지는 못한다. 교재의 단어와 거리의 간판(명동역, 편의점, 찜질방…)은 다르고, 받침·연음·경음화처럼 글자와 발음이 달라지는 규칙에서 막힌다.

#### 1.2 제품 비전
"거리의 간판을 한 장씩 넘기며, 하루 5분이면 한국 거리가 읽힌다." 실제 거리 장면 사진을 화면 가득 보여 주고, 틴더처럼 오른쪽(읽음)·왼쪽(아직) 스와이프로 판단하게 한 뒤, 모르는 간판은 바로 가르치고 간격 반복으로 다시 보여 준다.

#### 1.3 목표
| ID | 목표 | 측정 |
|---|---|---|
| G1 | 첫 실행 후 1분 안에 첫 카드를 스와이프한다 | 스플래시→첫 스와이프 시간 (로컬 측정) |
| G2 | 하루 1세션(기본 10장, 약 3분)을 끝까지 마치는 습관 | 세션 완료율, 연속 학습일 |
| G3 | 외국인이 실제로 마주치는 간판 20종을 읽을 수 있다 | 마스터한 간판 수 |
| G4 | 영어·일본어 사용자가 **자기 문화의 말로** 이해한다 | 현지어 검수 체크리스트 통과 (§9.4) |

#### 1.4 범위 밖 (v1.0)
로그인·계정·클라우드 동기화, 카메라 OCR, 결제·광고, 서버, 실시간 TTS API 호출, 사용자 간 경쟁/랭킹, iOS·웹 앱, 다크 테마(§10 참고), 태블릿 전용 레이아웃.

### 2. 대상 사용자

#### 2.1 핵심 사용자
한글 자모를 대략 아는(천천히 읽을 수 있는) 외국인. 한국 여행을 앞두었거나 한국에 머무는 중.

#### 2.2 페르소나
| 페르소나 | 언어 | 상황 | 필요 |
|---|---|---|---|
| **Emma** (27, 미국) | 영어 | 2주 뒤 서울 여행. 앱으로 한글은 뗐지만 실제 간판은 느리다 | 짧은 시간에 "읽히는" 경험, 로마자 도움, 원어민 발음 |
| **さくら** (34, 일본) | 일본어 | K-뷰티·먹거리 여행을 자주 감. 한자어가 많다는 건 안다 | 가타카나 읽기 도움, **한자어 연결**(화장실=化粧室)로 빨리 외우기 |
| **Lucas** (22, 교환학생) | 영어 | 서울 거주 중. 지하철·편의점·약국 간판이 급하다 | 생활 간판 우선, 복습 알림 |

#### 2.3 사용 맥락
지하철·카페 등 이동 중 한 손 사용, 5분 내외, 네트워크가 없을 수 있음(해외 로밍 꺼짐) → **완전 오프라인**.

### 3. 핵심 사용자 시나리오
1. **첫 실행**: 스플래시(1초) → 온보딩 3장(스와이프·건너뛰기 가능) → 주제 선택(1개 이상) → 바로 첫 세션.
2. **매일 학습**: 홈에서 "오늘의 거리"(복습 n · 새 간판 n · 약 n분) 확인 → 시작 → 사진 전체 화면 카드를 좌우로 스와이프 → 결과 화면에서 정답률·연속 학습일 확인.
3. **모를 때**: 카드를 탭해 뒷면(정답·발음) 확인 → 그래도 모르면 왼쪽 스와이프 → 정답 패널에서 음절을 눌러 자모 분해, 발음 듣기, ☆ 저장 → "Got it".
4. **실수 복구**: 잘못 스와이프하면 Undo로 한 장 되돌린다.
5. **복습**: 저장 탭에서 저장한 간판만 연습, 진도 탭에서 주제별 진도 확인·주제 학습.
6. **일본어 사용자**: 설정 › 표시 언어 › 日本語 → 모든 UI·설명이 일본어, 로마자 대신 가타카나 읽기, 팁은 한자어 연결로 설명.

### 4. 기능 범위 (v1.0 = HTML 프로토타입 v1.0의 모든 앱 기능)
| 영역 | 기능 | 화면 |
|---|---|---|
| 시작 | 스플래시, 온보딩 3장, 주제 선택, 튜토리얼 다시 보기 | SCR-00/01/02 |
| 홈 | 인사말, 주간 연속 학습 표시, 오늘의 거리 카드, 시작/계속/연습 버튼, 진도 요약, 주제별 학습 | SCR-10 |
| 학습 | 카드 더미, 전체 화면 사진 카드, 좌우 스와이프, 탭 뒤집기, 강조 박스, Undo, 콤보, 진행 막대, 음소거, 세션 중단 | SCR-20/21, DLG-01 |
| 정답 | 정답 패널, 음절→자모 분해, 발음(음성 선택), 팁, 저장, 전체 사진 | SCR-22 |
| 결과 | 결과 요약, 연속 학습일, 복습할 간판, 다시 학습 | SCR-24 |
| 저장 | 주제 필터, 정렬 3종, 저장 간판 연습 | SCR-30 |
| 상세 | 사진, 정답 정보, 학습 통계, 출처 | SCR-31 |
| 진도 | 요약 통계, 이번 주 막대그래프, 주제별 진도·학습 | SCR-40 |
| 설정 | 표시 언어, 세션 장수, 강조 박스, 읽기 보조, 주제, 소리, 자동 재생, 음성, 속도, 알림, 자모표, 튜토리얼, 크레딧, 초기화, 버전 | SCR-50/51/52/53, DLG-02/03 |
| 공통 | 오프라인 음성(Typecast/Gemini/기기 TTS), 매일 알림, 로컬 저장, 다국어(en/ja) | — |

프로토타입 전용 도구(좌측 패널의 화면 점프, Light/Dark, Next day, Sample progress, Reduce motion, Reset, 키보드 안내)는 **앱 기능이 아니다**. 단, "Next day"·"Sample progress"는 개발용 디버그 메뉴(선택, §8.12)로 둘 수 있다.

### 5. 성공 지표 (로컬 집계, 서버 전송 없음)
세션 완료율 ≥ 70%, 7일 연속 학습자 비율, 세션당 평균 정답률, Undo 사용률(낮을수록 제스처가 명확), 크래시 0건(개발 단계 수동 확인).

### 6. 출시 범위와 로드맵
- **v1.0**: 이 문서의 필수 요구사항 전부, 영어·일본어.
- **v1.1+**: 언어 추가(중국어 간체/번체, 스페인어 등, §9.6 절차), 간판 콘텐츠 확대, 다크 테마, 태블릿 레이아웃.

---

## Part B. SRS (소프트웨어 요구사항 명세)

### 7. 시스템 개요

#### 7.1 구성
```
┌──────────────────────── Android App (단일 APK, 오프라인) ────────────────────────┐
│ UI (Jetpack Compose)  ──▶  Use cases (학습 로직)  ──▶  Ports (인터페이스)         │
│                                                    ├─ 콘텐츠: assets/content/*.json │
│                                                    ├─ 이미지: assets/signs/*.webp   │
│                                                    ├─ 음성: assets/voice/{typecast,gemini}/ + Android TTS │
│                                                    ├─ 저장: 앱 내부 저장소 JSON 파일  │
│                                                    ├─ 알림: WorkManager + Notification │
│                                                    └─ 시계·언어·햅틱·효과음          │
└──────────────────────────────────────────────────────────────────────────────┘
```
구조(경량 헥사고날), 의존성 주입, TDD 원칙은 `docs/DESIGN.md`에서 정의한다.

#### 7.2 기술 결정
| 항목 | 결정 | 이유 |
|---|---|---|
| 언어/UI | Kotlin 2.x, Jetpack Compose, Material 3 | 네이티브, 선언형 UI로 HTML 구조를 그대로 옮기기 쉬움 |
| 최소/대상 SDK | minSdk 26 (Android 8.0), target/compile 35 | 국내외 기기 대부분 커버, PlaybackParams·NotificationChannel 사용 |
| 화면 이동 | Navigation Compose | 화면 ID(SCR)와 라우트 1:1 |
| 저장 | 내부 저장소 JSON 파일 + kotlinx.serialization (원자적 쓰기) | 데이터가 작고 단순, 스키마 버전 관리 쉬움 |
| 음성 | assets의 mp3를 MediaPlayer로 재생, 없으면 Android TextToSpeech(ko-KR) | 실시간 API 호출 금지(크레딧·오프라인) |
| 알림 | WorkManager 1회성 작업을 매일 재예약 + NotificationCompat | Doze에서도 안정적, 테스트 가능 |
| 앱 언어 | AndroidX AppCompat per-app language (`setApplicationLocales`) | Android 13 언어 설정과 연동, 12 이하도 지원 |
| 네트워크 | **INTERNET 권한 없음** | 오프라인·개인정보 보호 보장 |

#### 7.3 가정과 제약
- 간판 콘텐츠 20장은 앱에 포함(assets). 사진은 프로토타입용 AI 생성 장면 + 한글 간판 합성.
- Gemini 음성(67개)은 앱에 포함. Typecast 음성은 개발자 PC에서 내려받은 경우에만 빌드에 포함(선택). 둘 다 없거나 해당 단어가 없으면 기기 TTS.
- 한 명이 개발한다(구현 계획서 기준).

### 8. 기능 요구사항

#### 8.1 시작·온보딩 (SCR-00, 01, 02)
| ID | 요구사항 | 필수 |
|---|---|---|
| FR-01 | 스플래시: 로고(초록 타일 "간"), 앱 이름, 태그라인을 1초 표시 후 온보딩 완료 여부에 따라 온보딩(SCR-01) 또는 홈(SCR-10)으로 이동한다. 뒤로가기 스택에 남지 않는다. | 필수 |
| FR-02 | 온보딩 3장: 각 장은 일러스트(1: 사진 콜라주, 2: 스와이프 데모, 3: 뒤집기 데모), 제목, 본문, 점 표시기, 버튼으로 구성. 1~2장은 "Continue", 3장은 "Get started". 1~2장 오른쪽 위 "Skip". 좌우 스와이프(50dp 이상)로 장 이동. | 필수 |
| FR-03 | 온보딩 완료/건너뛰기: 처음 실행이면 주제 선택(SCR-02)으로, 설정의 "튜토리얼 다시 보기"에서 왔으면 설정으로 돌아간다. | 필수 |
| FR-04 | 주제 선택: 7개 주제 타일(대표 사진 + 이모지 + 이름, 선택 시 체크). 1개 이상 선택해야 "Start learning" 활성화. 7개 모두 선택은 "전체"로 저장. "Skip for now"는 전체 주제. 저장 후 온보딩 완료로 기록하고 즉시 세션 시작, 학습할 카드가 없으면 홈으로. | 필수 |

#### 8.2 홈 (SCR-10)
| ID | 요구사항 | 필수 |
|---|---|---|
| FR-10 | 상단: 앱 이름, 연속 학습일 알약(🔥 n, 0이면 흐리게). 마지막 완료일이 오늘·어제가 아니면 연속이 끊긴 것이므로 0으로 표시한다(프로토타입은 다음 완료 때까지 이전 값을 보여 주는 한계가 있어 앱에서 보완). 알약 탭 → 토스트 "Study every day to keep your streak 🔥". | 필수 |
| FR-11 | 인사말 3종: 오늘 학습 대상 없음 → "All caught up! 🎉", 세션을 한 번이라도 했으면 → "Ready for today’s signs?", 처음 → "Let’s read your first Korean signs!" | 필수 |
| FR-12 | 주간 행: 월~일 7칸, 학습을 끝낸 날은 🔥 채움, 오늘이 미완료면 점선 테두리. 요일 머리글은 언어별 문자열. | 필수 |
| FR-13 | 오늘의 거리 카드: 사진 3장 모자이크(진행 중 세션의 다음 카드 3장 → 없으면 다음 세션 큐 앞 3장 → 3장 미만이면 무작위 3장). 오늘 세션 완료 시 "✓ DONE TODAY" 배지. | 필수 |
| FR-14 | 카드 문구와 버튼은 상태별로: (a) 학습 대상 없음: "Come back tomorrow" / "Practice anyway with signs you know" / 버튼 "Practice anyway"(파랑) (b) 진행 중 세션: "Continue your session" / "n cards left" / "Continue" (c) 기본: "Today’s street" / "복습 n · 새 간판 n · 약 n분"(n분 = max(1, round(장수×0.3))) / "Start · N cards". N = min(세션 장수, 복습 수 + min(새 간판 수, 남는 자리)). | 필수 |
| FR-15 | 진도 요약 3칸: Mastered / Learning / New(전체 20장 기준). | 필수 |
| FR-16 | "Study by topic": 주제 타일 앞 4개, 탭하면 그 주제만으로 세션 시작. "See all" → 진도(SCR-40). | 필수 |
| FR-17 | 하단 탭 4개: Learn(홈) · Saved · Progress · Profile. 현재 탭 강조. | 필수 |

#### 8.3 학습 세션 (SCR-20, SCR-21)
| ID | 요구사항 | 필수 |
|---|---|---|
| FR-20 | 상단 바: 닫기(X) → DLG-01, 진행 막대(완료 장수/전체, 최소 4%), 소리 켜기/끄기 토글(토스트 표시), 콤보 표시(연속 2장 이상 "⚡n"). | 필수 |
| FR-21 | **카드 더미**: 맨 위 카드 뒤에 다음 카드 최대 3장이 겹쳐 보인다. 아래쪽 기준으로 (14dp, 0.95배, -2°), (27dp, 0.90배, 2.5°), (39dp, 0.85배, -1°) 만큼 내려가고 작아지고 기울어지며, 뒤로 갈수록 흰빛이 더 덮인다(18/32/45%). 남은 카드가 적으면 그만큼만 보인다. | 필수 |
| FR-22 | **전체 사진 카드(앞면)**: 간판이 있는 거리 사진이 카드 전체를 채운다(3:4, centerCrop). 위·아래 그림자 그라데이션, 왼쪽 위 종류 배지(NEW/REVIEW/AGAIN), 아래 왼쪽 주제(이모지+이름)·난이도(★☆☆), 아래 오른쪽 사진 출처. | 필수 |
| FR-23 | **읽을 간판 강조**: 설정이 켜져 있으면 `target_box`(사진 대비 비율) 위치에 민트 테두리 박스가 2초 주기로 빛나고, 박스 위(박스가 사진 위쪽 12% 안이면 아래)에 "● READ THIS" 라벨. 사진을 어둡게 가리지 않는다. | 필수 |
| FR-24 | **탭 = 뒤집기(엿보기)**: 8dp 미만 이동·300ms 미만 터치는 카드를 Y축으로 뒤집는다(0.4초). 뒷면: "👀 PEEKED" 배지, 한글(5자 이상이면 작게), 읽기 보조(설정 켜짐 시: 영어 로마자/일본어 가타카나 + 실제 발음 [ ]), 발음 버튼, 음성 선택 스위치, 뜻, "Tap to flip back". 뒤집을 때 자동 재생 설정이면 0.3초 뒤 발음 재생. 다시 탭하면 앞면. | 필수 |
| FR-25 | **스와이프**: 드래그하면 카드가 손가락을 따라 이동(세로는 0.3배), 회전 = 가로이동/카드폭×15°(±15° 제한). 진행률 pr = min(|dx|/(0.3×폭), 1)에 따라 해당 방향 도장(오른쪽 "I CAN READ" 초록, 왼쪽 "NOT YET" 빨강) 불투명도, 해당 버튼 1+0.15×pr 확대, 뒤 카드들이 한 칸씩 앞으로 보간. | 필수 |
| FR-26 | 판정: |dx| ≥ 카드폭의 30% 또는 (속도 ≥ 1000dp/s, 방향 일치, |dx| > 20dp)이면 해당 방향으로 날아감(260ms, 폭×1.7, 22° 회전). 아니면 탄성 복귀(300ms). | 필수 |
| FR-27 | 버튼 3개: Not yet(흰 바탕 코랄 테두리 원, 왼쪽과 동일), Undo(작은 원, 되돌릴 것이 없으면 비활성), Can read(민트 원, 오른쪽과 동일). 버튼 아래 라벨. | 필수 |
| FR-28 | 처음 3장 동안 카드 아래 힌트 "Tap the card to peek · swipe to answer"(장마다 1씩 감소). | 필수 |
| FR-29 | 판정 직후: 짧은 햅틱(10ms), 소리 켜짐이면 효과음(오른쪽 660→990Hz 상승음, 왼쪽 330Hz). 오른쪽이면 다음 카드가 뒤에서 올라오고, 엿보지 않았으면 칭찬 문구("Nice!/Great!/You got it!" 순환, 3연속마다 "⚡ n in a row!")가 0.7초 떴다 사라진다. 왼쪽이면 정답 패널(SCR-22)을 연다. 마지막 카드 처리 후 결과(SCR-24)로. | 필수 |
| FR-29a | 하드웨어 키보드(접근성·에뮬레이터): → 읽음, ← 아직, Space 뒤집기, Z/Backspace Undo, 정답 패널에서 Enter/Esc = Got it. | 선택 |
| FR-29b | 모션 줄이기: 시스템 "애니메이션 제거"가 켜져 있으면 날아가기 대신 150ms 페이드, 반짝임·흔들림 애니메이션 생략. | 필수 |

#### 8.4 학습 로직 (출제·간격 반복·Undo)
| ID | 요구사항 | 필수 |
|---|---|---|
| FR-30 | 카드별 상태: box(0~5), next(다음 복습 시각), seen, known, unknown, mastered, saved, savedAt. 처음은 box 0, next 0. | 필수 |
| FR-31 | 복습 간격(일): box 0→0, 1→0(같은 날), 2→1, 3→3, 4→7, 5→21. | 필수 |
| FR-32 | **읽음(오른쪽)**: known+1. 엿보지 않았으면 box<5면 box+1, box=5면 mastered=true(세션 마스터 목록에 추가). 엿봤으면 box 유지. next = 지금 + 간격[box]. 콤보: 엿보지 않았으면 +1, 엿봤으면 0. 최고 콤보 갱신. | 필수 |
| FR-33 | **아직(왼쪽)**: unknown+1, box=1, mastered=false, next=지금, 콤보 0. 이 세션에서 그 카드를 처음 본 것이면 **5장 뒤(현재 위치+6, 큐 끝을 넘지 않음)**에 "AGAIN"으로 다시 넣는다(한 세션 최대 2회 출제). 세션 오답 목록에 1회만 추가. | 필수 |
| FR-34 | 공통: seen+1, 세션 결과[카드]=known/unknown(같은 카드가 다시 나오면 마지막 결과로 덮어씀), 오늘 학습량(days[오늘])+1, 엿보기 상태 초기화. | 필수 |
| FR-35 | **일반 세션 큐**: 대상 = 활성 주제의 카드. ① 복습 대상(본 적 있음, 미마스터, next ≤ 지금)을 next 오름차순 ② 새 카드(본 적 없음)를 난이도 오름차순·ID 오름차순 ③ 복습을 세션 장수까지, 남는 자리에 새 카드(세션당 최대 10장). 큐가 비면 토스트 "Nothing to study here yet". | 필수 |
| FR-36 | **특수 세션**: (a) 주제 학습: 해당 주제만 대상으로 FR-35 규칙 (b) 연습(Practice anyway): 본 적 있는 카드를 무작위로 세션 장수만큼 (c) 저장 간판 연습: 지정한 카드들을 무작위로 세션 장수만큼(활성 주제 제한 무시). (b)(c)의 종류 배지는 본 적 있으면 REVIEW, 없으면 NEW. | 필수 |
| FR-37 | 세션 장수: 5/10/15 (기본 10). | 필수 |
| FR-38 | **Undo**: 직전 1장만 되돌린다(연속 Undo 불가). 카드 학습 상태를 판정 전 스냅샷으로 복원, 다시 넣었던 AGAIN 카드 제거, 세션 결과·오답·마스터 목록·오늘 학습량·콤보·최고 콤보 복원, 위치를 그 카드로. 카드는 날아간 방향에서 다시 들어오며 토스트 "Undone". | 필수 |
| FR-39 | **세션 종료**: 오늘 첫 완료면 연속 학습일 갱신(어제 완료했으면 +1, 아니면 1), 오늘을 완료일로 기록. 총 세션 수 +1. 결과(읽음 수, 아직 수, 마스터 수, 최고 콤보, 오답 목록, 연속일 증가 여부, 연속일)를 결과 화면에 넘긴다. | 필수 |
| FR-39a | **세션 중단(DLG-01 Quit)**: 지금까지의 판정은 이미 저장됨. 세션은 남겨 두어 홈에서 "Continue"로 이어 한다. 앱이 종료·재시작돼도 이어 하기가 유지된다. | 필수 |
| FR-39b | 날짜 기준: 기기 시간대의 자정. 연속 학습일·주간 표시·오늘 학습량 모두 같은 기준. | 필수 |

#### 8.5 정답 패널 (SCR-22)
| ID | 요구사항 | 필수 |
|---|---|---|
| FR-40 | 왼쪽 스와이프 후 아래에서 올라오는 패널(높이 최대 78%). 위에 사진 띠(탭 → 전체 사진), 배경 반투명 막(탭 → 다음). 머리: "🎓 Let’s learn this one". | 필수 |
| FR-41 | 본문: 음절 블록(탭하면 그 음절을 초성+중성+종성 자모로 분해해 "약 = ㅇ + ㅑ + ㄱ" 표시), 발음 버튼, ☆ 저장 버튼(토스트 Saved ⭐ / Removed from saved), 읽기 보조·[발음], 음성 선택 스위치, 뜻, 설명, 태그(주제, 난이도), 팁(💡). | 필수 |
| FR-42 | 닫기: "Got it" 버튼, 막 탭, 패널을 아래로 100dp 이상 끌기, 뒤로가기 → 다음 카드(마지막이었다면 결과 화면). | 필수 |
| FR-43 | 열릴 때 자동 재생 설정이면 0.28초 뒤 발음 재생. | 필수 |

#### 8.6 결과 (SCR-24)
| ID | 요구사항 | 필수 |
|---|---|---|
| FR-50 | 정답률 = 읽음/(읽음+아직)×100 반올림. 70% 이상: 🎉 "Session complete!" + 색종이, 미만: 💪 "Nice effort!". | 필수 |
| FR-51 | 3칸 타일: Read(✓n), Not yet(n), Accuracy(n%). | 필수 |
| FR-52 | 오늘 첫 완료라 연속일이 늘었으면 🔥 "n day streak!" 카드(이전 값에서 n으로 0.6초 뒤 바뀜) + "Come back tomorrow to keep it going." | 필수 |
| FR-53 | "Review these": 이번 세션 오답 간판 썸네일 2열(탭 → 상세). 없으면 "Perfect round — nothing to review!". | 필수 |
| FR-54 | 하단: "Continue" → 홈, "Study again" → 새 일반 세션. 시스템 뒤로가기 = Continue. | 필수 |

#### 8.7 저장 간판 (SCR-30)·상세 (SCR-31)
| ID | 요구사항 | 필수 |
|---|---|---|
| FR-60 | 주제 필터 칩(All + 7개, 가로 스크롤), 정렬 버튼 → 정렬 대화상자(Recently saved / A–Z(가나다) / Hardest first(아직 횟수 내림차순, 같으면 가나다)). | 필수 |
| FR-61 | 썸네일 2열(사진, 한글, 뜻) → 상세. 저장이 하나도 없으면 ⭐ 빈 화면, 필터 결과만 없으면 "No saved signs in this topic." | 필수 |
| FR-62 | 목록이 있으면 하단 "Practice these · n" → 해당 목록으로 연습 세션(FR-36c). | 필수 |
| FR-63 | 상세: 뒤로(온 곳으로: 저장/결과), ☆ 토글, 4:3 사진(탭 → 전체 사진), 정답 본문(FR-41, ☆ 제외), 학습 카드("Level b/5 · Seen n× · Next: 날짜/Today/Mastered/Not studied yet", 정답률 막대와 %), 출처. 날짜는 사용자 언어 형식(예: Oct 24 / 10月24日). | 필수 |
| FR-64 | 전체 사진 보기: 검은 배경에 사진 전체(비율 유지), 닫기, 출처. 아무 곳이나 탭하면 닫힘. | 필수 |

#### 8.8 진도 (SCR-40)
| ID | 요구사항 | 필수 |
|---|---|---|
| FR-70 | 3칸 통계: Streak · Studied(마스터+학습 중) · Mastered. | 필수 |
| FR-71 | 학습 기록이 있으면: "This week" 막대 7개(오늘 포함 최근 7일, 높이 = 그날 판정 수 / max(5, 최대값)), 오늘 막대 강조, 막대 탭 → "n cards" 말풍선 1.5초. | 필수 |
| FR-72 | "By topic": 주제마다 대표 사진, 이름, (마스터+학습 중)/전체, 2색 막대(마스터 초록 + 학습 중 시안). 탭 → 그 주제 세션. | 필수 |
| FR-73 | 기록이 없으면 📈 빈 화면 + "Start" 버튼(일반 세션). | 필수 |

#### 8.9 설정 (SCR-50)·주제 (SCR-52)·크레딧 (SCR-53)·자모표 (SCR-51)
| ID | 요구사항 | 기본값 | 필수 |
|---|---|---|---|
| FR-80 | App language: English / 日本語 선택 대화상자. 바꾸면 즉시 전체 UI·콘텐츠 언어 변경. | 기기 언어가 일본어면 ja, 그 외 en | 필수 |
| FR-81 | Cards per session: 5 / 10 / 15 | 10 | 필수 |
| FR-82 | Highlight the sign to read (FR-23 켜기/끄기) | 켬 | 필수 |
| FR-83 | 읽기 보조 표시(영어: Show romanization / 일본어: 読みがな(カタカナ)を表示) | 켬 | 필수 |
| FR-84 | Topics → SCR-52: 주제 타일 토글, 최소 1개(마지막 1개를 끄려 하면 토스트), 전부 켜면 "All"로 저장. 행에는 All 또는 "n selected". | 전체 | 필수 |
| FR-85 | Sound effects & voice: 끄면 효과음·자동 재생 중지(발음 버튼을 직접 누르면 재생). | 켬 | 필수 |
| FR-86 | Auto-play pronunciation (뒤집기·정답 패널 열림 시) | 켬 | 필수 |
| FR-87 | Voice: 내려받은 음성만 목록에 표시(Typecast 필재 / Gemini Kore / Phone). | Typecast, 없으면 Gemini, 없으면 Phone | 필수 |
| FR-88 | Speech speed: 0.5x / 0.75x / 1.0x (음높이 유지) | 0.75x | 필수 |
| FR-89 | Daily reminder 토글 + Reminder time(08:00/12:00/18:00/20:00/22:00, 토글이 꺼지면 비활성). 켜면 토스트 "Reminder set for 20:00", Android 13+에서는 알림 권한을 요청하고 거부되면 토글을 다시 끈다. | 끔, 20:00 | 필수 |
| FR-90 | Hangul chart → SCR-51: 탭 3개(Consonants 19 / Vowels 21 / Final consonants 7). 자음·모음은 4열 칸(자모 + 언어별 읽기), 받침은 행(대표 자모 ← 같은 소리 받침들). 탭하면 이름(기역, 아…)을 발음. | — | 필수 |
| FR-91 | Show tutorial again → 온보딩 1장부터, 끝나면 설정으로 복귀. | — | 필수 |
| FR-92 | Photo & voice credits → SCR-53: 사진 설명 문단, 간판 20개 목록(썸네일, 한글, 뜻, 작가, 라이선스), 음성 출처 3종(내려받지 않은 음성은 표시), 글꼴·아이콘 라이선스. | — | 필수 |
| FR-93 | Reset progress → DLG-02 → 학습 상태(box·next·seen·known·unknown·mastered), 연속일·통계·진행 중 세션 삭제. **저장(☆)은 유지**. 토스트 "Progress reset". | — | 필수 |
| FR-94 | Version 표시(빌드 versionName). | — | 필수 |

#### 8.10 음성 (발음)
| ID | 요구사항 | 필수 |
|---|---|---|
| FR-100 | 음성 3종: Typecast(필재), Gemini(Kore), Phone(기기 TTS). 앱 안의 음성 파일만 재생하며 **실행 중 네트워크 TTS 호출은 하지 않는다**. | 필수 |
| FR-101 | 음성 선택 스위치(SCR-21, SCR-22, SCR-31): 버튼 3개(이름 + 부제). 해당 음성 파일이 없으면 점선·비활성·"not downloaded". 누르면 즉시 선택 저장 후 현재 간판을 그 음성으로 재생. | 필수 |
| FR-102 | 재생 순서: 선택 음성에 그 단어 파일이 있으면 재생(설정 속도) → 파일이 없거나 재생 실패 → 기기 TTS(ko-KR, 설정 속도). 새 재생은 이전 재생을 멈춘다. 재생 중 발음 버튼은 맥동 표시. | 필수 |
| FR-103 | 기기에 한국어 TTS가 없을 때: 사용자가 직접 누른 경우 처음 1회 DLG-03(설정 열기 → `ACTION_INSTALL_TTS_DATA` 또는 TTS 설정), 이후 토스트 "Korean voice not available". 자동 재생은 조용히 생략. | 필수 |
| FR-104 | 자동 재생은 소리 설정이 꺼져 있으면 하지 않는다. 직접 누른 재생은 소리 설정과 무관하게 재생한다. | 필수 |

#### 8.11 알림
| ID | 요구사항 | 필수 |
|---|---|---|
| FR-110 | 매일 설정 시각(기기 시간대)에 알림 1회: 제목 "Time for today’s signs 🔥", 본문 "Five minutes keeps your streak alive."(언어별). 탭하면 홈. | 필수 |
| FR-111 | 오늘 이미 세션을 완료했으면 그날 알림은 보내지 않는다. | 필수 |
| FR-112 | 기기 재부팅·시간대 변경·앱 업데이트 후에도 예약이 유지된다(WorkManager). 토글을 끄면 예약 취소. | 필수 |

#### 8.12 저장·복원, 기타
| ID | 요구사항 | 필수 |
|---|---|---|
| FR-120 | 설정, 학습 상태, 통계(연속일, 마지막 완료일, 세션 수, 일별 판정 수, 완료일), 진행 중 세션, 온보딩 완료 여부를 기기에 저장하고 재시작 시 복원한다. | 필수 |
| FR-121 | 저장은 판정·설정 변경 직후 수행하며 쓰기 도중 종료돼도 이전 상태가 보존된다(원자적 쓰기). 파일이 손상되면 기본값으로 시작하고 손상 파일은 백업한다. | 필수 |
| FR-122 | 시스템 뒤로가기: 세션 → DLG-01, 정답 패널 → Got it, 대화상자 → 닫기, 상세 → 온 곳, 주제/크레딧/자모표 → 설정, 탭 화면 → 홈, 홈 → 앱 종료. | 필수 |
| FR-123 | 토스트: 하단 알약 모양, 1.8초, 탭 바 화면에서는 탭 바 위, 세션에서는 버튼 위. | 필수 |
| FR-124 | 디버그 빌드 전용 개발 메뉴: 날짜 +1일, 샘플 진도 채우기(HTML Prototype tools와 같은 데이터). 릴리스 빌드에는 포함하지 않는다. | 선택 |

### 9. 다국어 요구사항 (Localization)

#### 9.1 원칙
- **직역 금지.** 각 언어 사용자가 자기 문화에서 자연스럽게 쓰는 말로 쓴다. 영어 문장을 옮기는 것이 아니라, 같은 의도를 그 언어로 새로 쓴다.
- 학습 대상은 언제나 **한국어 간판(한글)**이고, 설명 언어만 바뀐다.
- 비유·예시는 그 나라 사람에게 익숙한 것으로 바꾼다. 예: 찜질방 — 영어 "Korean sauna / 24-hour bathhouse", 일본어 "スーパー銭湯に近い"; 한복 대여 — 일본어 "着物レンタルと同じ感覚"; 치맥 — 각 언어로 풀어서.
- 일본어 사용자에게는 **한자어 연결**을 적극 사용한다(화장실=化粧室, 시장=市場, 편의점=便宜+店). 영어 사용자에게는 영어 외래어·발음 비교를 쓴다.

#### 9.2 요구사항
| ID | 요구사항 | 필수 |
|---|---|---|
| LR-01 | 지원 언어 en(기본·대체 언어), ja. 앱 언어는 설정(FR-80)과 Android 13 앱별 언어 설정 모두로 바꿀 수 있고, 둘은 같은 값을 쓴다. | 필수 |
| LR-02 | 첫 실행 언어: 기기 언어가 ja면 ja, 그 외(ko 포함) en. | 필수 |
| LR-03 | 모든 UI 문구는 `content/strings.json` 한 곳에서 관리하고, 빌드 도구가 `res/values/strings.xml`(en), `res/values-ja/strings.xml`을 생성한다. 코드에 사용자 문구를 직접 쓰지 않는다. | 필수 |
| LR-04 | 간판 콘텐츠는 `signs.json`의 `l10n.{lang}`에 reading(읽기 보조), meaning, description, tip을 언어별로 둔다. 자모표 읽기는 `hangul_chart.json`의 `reading.{lang}`. 해당 언어 값이 없으면 en, 그것도 없으면 빈 값(화면에서 줄 생략). | 필수 |
| LR-05 | 읽기 보조: en = 개정 로마자 표기(Revised Romanization), ja = 가타카나 근사 표기. 실제 발음 [ ]은 한글로 모든 언어 공통. | 필수 |
| LR-06 | 복수형: 영어는 one/other 구분(Android plurals), 일본어는 단일 형태. | 필수 |
| LR-07 | 날짜·요일·숫자·퍼센트는 사용자 언어 로캘로 표기. 주간 요일 머리글은 언어별 문자열(MTWTFSS / 月火水木金土日). | 필수 |
| LR-08 | 글꼴: 한글 Noto Sans KR, 일본어 Noto Sans JP(시스템 글꼴 우선, 없을 때 앱 포함 글꼴). 일본어 화면에서 한글·가나가 섞여도 글리프 누락 없음. | 필수 |
| LR-09 | 문구 길이: 일본어·영어 모두 버튼 1줄, 제목 최대 2줄에 맞도록 레이아웃이 줄바꿈·축소를 허용한다. 독일어 등 긴 언어를 대비해 의사 로캘(en-XA)로 레이아웃 깨짐 검사. | 필수 |
| LR-10 | 언어를 바꿔도 학습 상태·설정·진행 중 세션은 유지된다. | 필수 |
| LR-11 | 알림 문구, 접근성 설명(contentDescription), 대화상자, 토스트까지 모두 현지화한다. | 필수 |

#### 9.3 용어집 (예시, 전체는 strings.json)
| 개념 | en | ja |
|---|---|---|
| 읽음 / 아직 | Can read / Not yet | 読めた / まだ |
| 도장 | I CAN READ / NOT YET | 読めた! / まだ… |
| 연속 학습일 | Streak | 連続日数 |
| 받침 | final consonant (batchim) | パッチム |
| 마스터 | Mastered | マスター |
| 세션 결과(좋음) | Session complete! | おつかれさま! |
| 정답 패널 제목 | Let’s learn this one | これを覚えよう |

#### 9.4 현지화 검수 체크리스트
1. 원어민이 읽었을 때 번역 투가 없는가(직역 표현, 어색한 존댓말/반말 혼용).
2. 일본어는 です/ます를 기본으로 하되, 칭찬·응원 문구는 친근한 말투(いいね!, その調子!)로 통일했는가.
3. 문화 비유가 그 나라 사람에게 실제로 통하는가.
4. 한자어 연결이 정확한가(잘못된 한자 금지).
5. 버튼·제목이 잘리지 않는가(실기기 캡처).

#### 9.5 언어 추가 절차 (코드 변경 없음)
`strings.json`에 언어 키 추가 → `signs.json` 각 간판 `l10n`에 블록 추가 → `hangul_chart.json` `reading`에 추가 → 지원 언어 목록 설정(`content/locales.json`)에 등록 → 빌드(문자열 생성) → 누락 키 테스트 통과 확인.

### 10. 비기능 요구사항
| ID | 요구사항 |
|---|---|
| NFR-01 성능 | 콜드 스타트 → 스플래시 표시 1초 이내, 스와이프 중 60fps(프레임 드롭 5% 미만, 중급 기기 기준), 카드 판정 후 다음 카드 표시 300ms 이내. 다음 3장의 사진은 미리 디코딩. |
| NFR-02 오프라인 | 모든 기능이 네트워크 없이 동작. INTERNET 권한 없음. |
| NFR-03 신뢰성 | 학습 기록 유실 0(원자적 쓰기), 크래시 0(개발 단계 수동 시나리오 + 자동 테스트). |
| NFR-04 접근성 | 터치 영역 48dp 이상, 모든 아이콘 버튼 contentDescription, TalkBack으로 카드 판정 가능(버튼·사용자 지정 동작), 글자 크기 130%에서 잘림 없음, 색만으로 의미 구분하지 않음(아이콘·라벨 병행), 모션 줄이기 존중. |
| NFR-05 크기 | APK 40MB 이하(사진 webp, 음성 mp3 64kbps). |
| NFR-06 개인정보 | 데이터는 기기 내부에만 저장, 수집·전송 없음. 백업 시 학습 기록만 Android 자동 백업 허용. |
| NFR-07 유지보수 | 경량 헥사고날 구조, 의존성 주입, TDD(`docs/DESIGN.md`). 도메인 로직 테스트 커버리지 90% 이상, 전체 70% 이상. |
| NFR-08 호환성 | Android 8.0~15, 화면 폭 320~480dp(세로 고정), 제스처·3버튼 내비게이션 모두. |
| NFR-09 테마 | v1.0은 HTML 기본(밝은 네오팝) 테마만. 시스템 다크 모드에서도 밝은 테마 유지. |

### 11. 데이터 요구사항

#### 11.1 간판 콘텐츠 `content/signs.json` (앱 assets로 복사)
| 필드 | 형식 | 예 | 설명 |
|---|---|---|---|
| id | string | s01 | 고유 ID |
| text | string | 약국 | 정답 한글 |
| romanization | string | yakguk | 개정 로마자(공통 참고값) |
| pronunciation | string | [약꾹] | 실제 발음, 없으면 빈 값 |
| category | enum | health | food, transport, shopping, health, service, public, sights |
| difficulty | 1~3 | 2 | |
| is_loanword | bool | false | |
| image | path | signs/s01.webp | 750×1000 webp |
| target_box | [x,y,w,h] | [0.255,0.278,0.504,0.112] | 0~1 비율 |
| l10n.{lang} | object | {reading, meaning, description, tip} | 언어별 설명(LR-04) |
| image_credit | object | {title, author, license, license_url, source_url, modified} | 출처 |

#### 11.2 자모표 `content/hangul_chart.json`
consonants[19], vowels[21]: `{jamo, say, reading:{en, ja}}`, finals[7]: `{jamo, members, say}`. say는 발음 재생용 한글 이름.

#### 11.3 문자열 `content/strings.json`
`{ "<lang>": { "<key>": "문구" | {"one","other"} } }`. 자리표시자 `{n}`, `{t}`, `{d}`, `{i}`, `{voice}`, `{model}` → Android `%1$d` 등으로 변환.

#### 11.4 음성 `assets/voice/{typecast|gemini}/manifest.json` + mp3
`{voice, model, files: {"약국": "8487e664d8b1a17b.mp3", …}}`. 간판 20개 + 자모 이름 47개 = 67개 텍스트.

#### 11.5 사용자 데이터 (내부 저장소 `files/state/*.json`, schemaVersion 포함)
| 파일 | 내용 |
|---|---|
| settings.json | lang, size, showReading, autoPlay, sound, rate, voice, topics[], reminder, reminderTime, highlight |
| progress.json | {signId: {box, next, seen, known, unknown, mastered, saved, savedAt}} |
| stats.json | streak, lastDoneDay, sessions, days{yyyy-mm-dd: n}, doneDays[] |
| session.json | 진행 중 세션(큐, 위치, 결과, 오답, 마스터, 회차 수, 힌트, 콤보, 최고 콤보, 마지막 판정 스냅샷) — 없으면 파일 없음 |
| app.json | onboardingDone, ttsWarned |

### 12. 화면 명세 (Android)
화면의 배치·색·글꼴·간격·애니메이션은 **`design/prototype.html`을 그대로** 따른다. 아래는 Android 구현에서 확정해야 할 사항만 적는다.

#### 12.1 디자인 토큰 (HTML `:root`와 동일)
| 토큰 | 값 | 용도 |
|---|---|---|
| ink | #0F172A | 굵은 외곽선(2~3dp), 팝 그림자(아래 3dp/5dp, 흐림 없음) |
| known (민트) | #34D399 / 진한 #047857 | 읽음, 주요 버튼 |
| unknown (코랄) | #F43F5E / 진한 #BE123C | 아직, 정답 패널 |
| brand (시안) | #22D3EE / 진한 #0E7490 | 발음 버튼, 정보 |
| xp/streak (앰버) | #F59E0B | 연속일, 저장 별 |
| 배경 | #F8FAFC + 16dp 간격 점 무늬(rgba(148,163,184,.22), 반지름 1.2dp) | 모든 화면 |
| surface / line / text / textSub | #FFFFFF / #E2E8F0 / #0F172A / #64748B | |
| 글꼴 | Plus Jakarta Sans(라틴), Noto Sans KR(한글), Noto Sans JP(일본어) | 제목 800~900 굵기 |
| 버튼(btn3d) | 높이 50dp, 모서리 16dp, 2.5dp 외곽선, 아래 5dp 단단한 그림자, 누르면 5dp 내려감 | |

#### 12.2 화면 목록과 이동
| ID | 화면 | 라우트 | 진입 | 이탈 |
|---|---|---|---|---|
| SCR-00 | 스플래시 | splash | 앱 시작 | 1초 후 onboarding/home |
| SCR-01 | 온보딩 | onboarding?fromSettings | 첫 실행, 설정 | categories / settings |
| SCR-02 | 주제 선택 | categories | 온보딩 | session / home |
| SCR-10 | 홈 | home | 탭 | session, progress, 탭 |
| SCR-20/21 | 세션(앞/뒷면) | session | 홈·결과·저장·진도 | result, DLG-01 → home |
| SCR-22 | 정답 패널 | (세션 위 시트) | 왼쪽 스와이프 | 다음 카드/result |
| SCR-24 | 결과 | result | 세션 끝 | home, session, detail |
| SCR-30 | 저장 | saved | 탭 | detail, session |
| SCR-31 | 상세 | detail/{id}?from | 저장, 결과 | 뒤로 |
| SCR-40 | 진도 | progress | 탭, See all | session |
| SCR-50 | 설정 | settings | 탭 | 51, 52, 53, onboarding |
| SCR-51 | 자모표 | chart | 설정 | 뒤로 |
| SCR-52 | 주제 설정 | topics | 설정 | 뒤로 |
| SCR-53 | 크레딧 | credits | 설정 | 뒤로 |
| DLG-01/02/03 | 세션 중단 / 초기화 / 음성 없음 | 대화상자 | | |
| DLG-선택 | 언어·장수·음성·속도·시각·정렬 선택 | 대화상자(옵션 목록 + 체크 + Cancel) | | |

#### 12.3 구현 시 주의
- 상태 표시줄: 모든 화면 밝은 배경 + 어두운 아이콘(edge-to-edge, 시스템 바 영역 패딩).
- 하단 탭 바 높이 64dp, 선택 탭은 민트 연한 배경 + 외곽선 + 팝 그림자.
- 세션 화면 카드 영역: 좌우 14dp, 상단 바 아래, 높이 = 화면 높이에서 상단 바·버튼 영역·카드 더미 여유(39dp)·힌트를 뺀 값(HTML 360×800 기준 476dp).
- 사진은 `ContentScale.Crop`, 강조 박스 좌표는 사진 표시 영역(크롭 후) 기준으로 계산한다.
- 3D 뒤집기는 `graphicsLayer { rotationY; cameraDistance }`로 구현하고 90°를 넘으면 뒷면을 그린다.

### 13. 외부 인터페이스
| 인터페이스 | 내용 |
|---|---|
| Android TextToSpeech | 언어 ko-KR 사용 가능 여부 확인, 속도 = 설정 속도 |
| MediaPlayer | assets mp3, `PlaybackParams.speed`(pitch 1.0) |
| Notification | 채널 "Daily reminder"(언어별 이름), 중요도 기본, POST_NOTIFICATIONS 권한(33+) |
| WorkManager | 다음 알림 시각까지 지연된 1회 작업, 실행 후 다음 날로 재예약 |
| Vibrator | 10ms 햅틱(설정과 무관, 시스템 햅틱 설정 존중) |
| 효과음 | 앱 포함 짧은 효과음(읽음/아직) 또는 AudioTrack 합성(HTML과 같은 주파수) |

### 14. 검증과 추적성

#### 14.1 테스트 전략 (상세는 DESIGN.md §7)
| 단계 | 대상 | 도구 |
|---|---|---|
| 단위(JVM) | 학습 로직 전부(FR-30~39), 큐 생성, Undo, 연속일, 자모 분해, 문자열 포맷, 로캘 선택, 설정 규칙 | JUnit, kotlinx-coroutines-test, 가짜 어댑터 |
| 어댑터 | JSON 저장(원자적 쓰기·손상 복구), 콘텐츠 파서, 음성 선택·대체 | Robolectric |
| UI | 화면별 상태 렌더링, 제스처 판정, 내비게이션, 접근성 라벨, en/ja 문구 | Compose UI Test + Robolectric |
| 현지화 | 모든 키 en/ja 존재, 자리표시자 일치, 모든 간판 l10n 존재 | 빌드 검사 테스트 |
| 수동 | HTML과 나란히 비교, 실기기 스와이프 감각, TalkBack | 체크리스트 |

#### 14.2 추적 매트릭스 (요약)
| 요구사항 | 화면 | 테스트 (실제 클래스, v1.0 구현 기준) |
|---|---|---|
| FR-01~04 | SCR-00~02 | OnboardingTest, NavigationTest, ScenariosE2ETest(TC-E01) |
| FR-10~17 | SCR-10 | StatsCalculatorsTest, HomeTest, NavigationTest |
| FR-20~29b | SCR-20/21 | SwipeTest, DeckGeometryTest, SessionScreenTest, GestureDeckTest, SessionViewModelTest, SessionRouteTest, SessionKeysTest |
| FR-30~39b | — | LeitnerPolicyTest, QueueBuilderTest, SessionEngineTest, UndoTest, StreakPolicyTest, LearningUseCasesTest, RecoveryE2ETest |
| FR-40~43 | SCR-22 | HangulDecomposerTest, AnswerSheetTest, SessionRouteTest |
| FR-50~54 | SCR-24 | ResultTest, NavigationTest |
| FR-60~64 | SCR-30/31 | StatsCalculatorsTest, SavedTest, DetailTest |
| FR-70~73 | SCR-40 | StatsCalculatorsTest, ProgressTest |
| FR-80~94 | SCR-50~53 | SettingsUseCasesTest, SettingsTest, HelpScreensTest, ScenariosE2ETest(TC-E05) |
| FR-100~104 | 공통 | PronounceTest, AssetVoiceCatalogTest, SessionViewModelTest |
| FR-110~112 | — | LocaleAndReminderTest, SettingsUseCasesTest, ReminderTest |
| FR-120~124 | — | JsonFileStoreTest, JsonRepositoriesContractTest, RecoveryE2ETest, ScenariosE2ETest(TC-UI15), ComponentsTest, DevToolsTest |
| LR-01~11 | 전체 | StringsResourcesTest, LocaleAndReminderTest, AssetContentRepositoryTest, L10nTest, LocaleTabsTest, JaScreensShots, PseudoLocaleShots |
| NFR-01~09 | 전체 | PerformanceTest, ArchitectureTest, A11yAuditTest, FontScaleTest, LargeFontShots, 릴리스 빌드(R8) |

세부 항목별 표는 `docs/TRACEABILITY.md`, HTML 대조 결과는 `docs/HTML_PARITY.md`에 있어요. 커버리지(Kover, v1.0): core 줄 96.9%, app 줄 94.0%.

### 15. 미결 사항과 위험
| ID | 내용 | 대응 |
|---|---|---|
| R1 | Typecast 계정이 "unusual activity"로 막혀 음성을 아직 못 받음 | Gemini·기기 TTS로 동작, Typecast는 받으면 빌드에 포함 |
| R2 | 사진이 AI 생성이라 일부 배경 간판 글자가 어색함 | 학습 대상 간판은 정확히 합성. 공개 배포 전 실사진으로 교체 |
| R3 | 공개 배포 시 Typecast 무료 플랜(비상업)·Gemini 약관·사진 라이선스 재검토 | 개인 학습용으로 한정 |
| R4 | 일본어 문구 원어민 검수 필요 | §9.4 체크리스트, 출시 전 검수 |
| R5 | 기기 TTS에 한국어가 없는 기기 | 앱 포함 음성 우선이라 영향 작음, DLG-03 안내 |

### 부록 A. 용어
- **엿보기(peek)**: 판정 전에 카드를 탭해 뒷면 정답을 본 것. 엿본 뒤 "읽음"은 단계를 올리지 않는다.
- **세션**: 한 번에 넘기는 카드 묶음(5/10/15장 + 다시 나오는 카드).
- **Leitner 상자**: 0~5단계, 맞히면 올라가고 틀리면 1로.

### 부록 B. 변경 이력
| 버전 | 날짜 | 내용 |
|---|---|---|
| v0.1~v0.3 | 2026-10-07 | 최초 작성(Flutter 가정), 화면 설계 수준 보강, 프로토타입 연동 |
| v0.4~v0.6 | 2026-10-07 | 실사진·UI/UX 리서치 반영, Typecast 음성 정책, 개인 학습용 확정 |
| **v1.0** | 2026-10-21 | **Android 네이티브(Kotlin) 확정**, Prototype v1.0 기준으로 전면 갱신: 네오팝 디자인, 카드 더미, 관광지 간판 20장, Typecast/Gemini/기기 음성 선택, 영어·일본어 다국어(문화 맞춤 현지화), 저장·알림·뒤로가기 규칙 명시 |
