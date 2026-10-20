# Phase별 코드 리뷰 기록

각 Phase 구현 커밋 후 `docs/DESIGN.md` §9 체크리스트로 리뷰한다. **명백한 버그** 또는 **버그를 유발할 가능성이 큰 코드**는 같은 Phase 브랜치에서 수정·테스트·커밋한 뒤 main에 머지한다. 전체 리뷰는 별도로 진행한다.

| Phase | 발견 | 조치 |
|---|---|---|
| 1 | (1) 단위 테스트가 debug·release 두 번 실행돼 느림 — 버그 아님 (2) `allowBackup=true`인데 백업 범위 규칙 없음 — 상태 파일이 생기는 Phase 7에서 `dataExtractionRules`로 한정 예정 (3) Maven Central 429 대응 미러는 개발 환경 전용(`~/.gradle`)이라 저장소에 영향 없음 | 명백한 버그 없음. 수정 없이 통과 |
| 2 | (1) **Phase 1에서 `gradlew`가 실행 권한 없이(644) 커밋됨** — macOS/Linux에서 `./gradlew` 실행 불가 버그 (2) `AssetContentRepository`의 지연 파싱이 처음 호출한 스레드(메인일 수 있음)에서 실행됨 — 화면 연결 시(Phase 8) IO 디스패처에서 호출하도록 유스케이스에서 보장 (3) Box 경계 검사 허용 오차 0.0001 — 콘텐츠 반올림 대비로 적절 | (1) Phase 2 커밋에서 755로 수정 완료 (2)(3) 버그 아님, 기록 |
| 3 | (1) `CardProgress`의 `require(box in 0..5)`가 저장 파일 값이 잘못되면 로딩 중 예외를 낼 수 있음 → Phase 7 매퍼에서 범위 보정(clamp) 필요 (2) 복습 간격이 달력 날짜가 아닌 24시간 단위 — HTML(`next=now()+INTERVAL*DAY`)과 동일하므로 의도대로 유지 (3) 이미 마스터한 카드를 다시 맞히면 세션 마스터 목록에 또 들어감 — HTML 동작과 같음, 테스트 이름을 실제 동작에 맞게 수정 | 버그 없음. (1)은 Phase 7 할 일로 등록 |
| 4 | **세션 장수가 0 이하로 들어오면 `List.take(음수)`가 `IllegalArgumentException`을 던짐** — 설정값이 손상되면 세션 시작 시 크래시 가능 | `size <= 0`이면 빈 큐 반환, 회귀 테스트 추가 |
