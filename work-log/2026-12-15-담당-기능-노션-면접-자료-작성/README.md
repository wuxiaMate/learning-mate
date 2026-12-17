# 담당 기능 노션 면접 자료 작성

[기능 개발 인수 인계서 자료](https://app.notion.com/p/436df332015280568001f8e74fc253be)의 기존 공통 페이지를 참고해 [기능명세서 v1.2](../../docs/project%20plan/LearningMate_기능명세서_v1.2.xlsx) 나머지 일곱 영역을 작성했다. 코드 기준은 fde956c이며 기존 작업 트리의 명세서를 읽기 전용으로 사용했다.

| 생성한 페이지 | 명세 토글 | 면접 문답 | 테스트 메서드가 있는 항목 | 코드 발췌 |
| --- | ---: | ---: | ---: | ---: |
| [계정](https://app.notion.com/p/437df33201528114b28ec9201d8af91f) | 14 | 31 | 11 | 13 |
| [설정](https://app.notion.com/p/437df3320152817fa30ac3755cb2400c) | 7 | 15 | 4 | 4 |
| [과목·시험](https://app.notion.com/p/437df3320152812489dec2cc2a97285c) | 12 | 25 | 7 | 9 |
| [계획](https://app.notion.com/p/437df332015281dda640f537f99ccaf0) | 11 | 24 | 10 | 11 |
| [통계·랭킹](https://app.notion.com/p/437df332015281b6b1bece17edf526bf) | 9 | 20 | 8 | 7 |
| [합동수련방](https://app.notion.com/p/437df3320152818f8409c804cbc8d8eb) | 24 | 51 | 24 | 23 |
| [퀘스트](https://app.notion.com/p/437df33201528149860bd98c088a6e74) | 6 | 16 | 6 | 6 |
| 합계 | 83 | 182 | 70 | 73 |

## 작성과 재검토

1. 각 페이지에 [Google Noto Emoji](https://github.com/googlefonts/noto-emoji) 아이콘과 학습 순서를 배치했다. 기능 ID와 요구사항을 시트 순서대로 정리했다.
2. 필요성, 구현, 설계 근거와 상황별 차이, 검증 방법, 면접 문답을 항목별로 보강했다. 삭제된 5개 항목은 이전 요구와 설계 연습으로 분리했다. 재동의, 정기 탈퇴 정리, 공공데이터 중계처럼 구현 전체를 확인하지 못한 부분을 표시했다.
3. 통계 분할 예시를 실제 6시간 경계에 맞춰 수정하고 코드 범위를 다시 조정했다. 저장 후 상위 페이지의 하위 링크 7개와 각 아이콘 URL, 소개, 토글 수, ID, 제목, 요구사항, 전체 단계와 문답을 다시 대조했다. PNG 주소 7개가 모두 정상 응답했다. 공통 본문은 전후 동일하다.
4. 노션의 코드 73개를 파일과 줄 번호로 원본과 대조했다. 공백 차이를 제외하면 모두 일치했다. 관련 테스트 코드는 검증 근거로 표시했으며 아래 목록 외 DB 통합 테스트와 실기기 테스트는 실행하지 않았다.

## 실행 결과

- backend에서 `./mvnw.cmd -o "-Dtest=AppTimeTest,VersionGuardTest,QuestCatalogTest,RoomSeatChoiceTest" test` 실행, 12건 통과
- frontend에서 `./node_modules/.bin/vitest.cmd run auth-views.spec.js signup-views.spec.js quests.spec.js roomMedia.spec.js setup-rooms.spec.js` 실행, 5개 파일 51건 통과

저장소에는 이 README.md만 추가했다. 소스와 명세서를 변경하거나 파일을 이동·삭제하지 않았다.

## 2026-12-15 추가 개정

위 표는 최초 작성 시점의 수치다. 후속 요청으로 7개 페이지 83개 항목과 [공통 6번](https://app.notion.com/p/436df332015280ca9f16c8ae7f49954f#436df3320152801f8956f5b8a31130e2)을 다시 편집했다. 일곱 페이지의 면접 문답은 개정 후 348개다.

- 기능별 비유, 코드 실행 순서와 판정 기준을 추가하고 구현 개요부터 Java·Spring·SQL·클라이언트의 실제 동작으로 이어지는 질문을 구성했다.
- 계정 1번은 소셜 식별자 조합과 모니터 공유 조건, 3번은 콜백의 외부 호출과 DB 변경, 세션 및 401·502 분기를 다뤘다. [Spring WebUtils](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/web/util/WebUtils.html)와 서비스·DAO·마이그레이션을 대조했다.
- 노션 저장본에서 83개 명세 ID·제목, 단계 1~5, 예시, 각 4개 이상의 문답과 마지막 답변을 확인했다. 공통 1~5번 본문과 사용자가 정리한 계정 3번 명세 목록은 유지했다. 추가 개정에서는 애플리케이션 테스트를 다시 실행하지 않았다.
