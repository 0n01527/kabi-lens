# Phase별 코드 리뷰 기록

각 Phase 구현 커밋 후 `docs/DESIGN.md` §9 체크리스트로 리뷰한다. **명백한 버그** 또는 **버그를 유발할 가능성이 큰 코드**는 같은 Phase 브랜치에서 수정·테스트·커밋한 뒤 main에 머지한다. 전체 리뷰는 별도로 진행한다.

| Phase | 발견 | 조치 |
|---|---|---|
| 1 | (1) 단위 테스트가 debug·release 두 번 실행돼 느림 — 버그 아님 (2) `allowBackup=true`인데 백업 범위 규칙 없음 — 상태 파일이 생기는 Phase 7에서 `dataExtractionRules`로 한정 예정 (3) Maven Central 429 대응 미러는 개발 환경 전용(`~/.gradle`)이라 저장소에 영향 없음 | 명백한 버그 없음. 수정 없이 통과 |
