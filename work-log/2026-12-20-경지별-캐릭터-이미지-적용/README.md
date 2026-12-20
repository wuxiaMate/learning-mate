# 경지별 캐릭터 이미지 적용

최신 origin/develop에서 feat/realm-characters를 생성했다. 연무장과 성장 창에서 현재 무인의 외형을 일치시키고 다음 경지를 미리 보여 준다.

## 처리 흐름

수련 종료 또는 퀘스트 보상 수령 → 성장 저장소의 누적 내공 갱신 → 기존 성장 단계 계산 → 경지별 그림 표시. 성장 창은 다음 경지가 있을 때만 해당 이미지를 검게 표시한다. 기존 단계 기준과 동작은 유지했다.

## 변경 파일

- [growth.js](성장/growth.js.md) — 경지 코드에서 동일한 이름의 WebP 주소를 구한다. 하수·중수·고수는 같은 그림을 쓴다.
- [YardView.vue](연무장/YardView.vue.md) — 성장 정보가 도착하면 중앙 무인을 표시한다. 퀘스트 보상으로 승급하면 초상과 동시에 바뀐다. 경지 코드를 전달해 키와 발 위치를 맞춘다.
- [CharacterStatus.vue](연무장/CharacterStatus.vue.md) — 조회 전에는 빈 초상 자리를 유지한다. 경지 코드를 스타일에 전달해 삼류 얼굴의 잘림을 방지한다.
- [GrowthPanel.vue](성장/GrowthPanel.vue.md) — 현재 경지로 동작을 재생하고 다음 경지는 실루엣으로 표시한다. 생사경에서는 기존 조건에 따라 미리보기를 숨긴다.
- [mobile.css](연무장/mobile.css.md) — 경지별 배율로 전신의 키를 조정하고 발을 바닥에 맞추고 원형 초상의 확대율과 위치를 조정했다. 삼류에는 225% 확대율을 적용한다.
- [yard-features.css](성장/yard-features.css.md) — 두 화면에서 공유하는 경지별 배율과 발 아래 여백을 정의하고 발을 회전 중심으로 설정했다. 실루엣은 카드 중앙에 맞춘다.
- [realm-characters.spec.js](검증/realm-characters.spec.js.md) — 모의 성장 응답을 바꿔 여덟 경지의 이미지 경로와 로딩, 동작, 마지막 실루엣 숨김과 퀘스트 승급을 확인한다. 투명 여백을 뺀 키가 1~5단계에서 4% 이상씩 커지고 이후에는 5단계의 2% 이내인지 확인한다.

## 새 이미지

C:/ssafy/캐릭터의 화산열공 1~8단계 캐릭터 PNG를 순서대로 1024×1024 투명 WebP로 변환했다. 원본을 유지했고 파일 이동과 삭제는 없다.

- 1단계 삼류 [samryu.webp](../../frontend/src/assets/images/characters/samryu.webp)
- 2단계 이류 [iryu.webp](../../frontend/src/assets/images/characters/iryu.webp)
- 3단계 일류 [ilryu.webp](../../frontend/src/assets/images/characters/ilryu.webp)
- 4단계 절정 [jeoljeong.webp](../../frontend/src/assets/images/characters/jeoljeong.webp)
- 5단계 초절정 [chojeoljeong.webp](../../frontend/src/assets/images/characters/chojeoljeong.webp)
- 6단계 화경 [hwagyeong.webp](../../frontend/src/assets/images/characters/hwagyeong.webp)
- 7단계 현경 [hyeongyeong.webp](../../frontend/src/assets/images/characters/hyeongyeong.webp)
- 8단계 생사경 [saengsagyeong.webp](../../frontend/src/assets/images/characters/saengsagyeong.webp)

## 경지별 체격 재조정

기존 삼류 75%, 나머지 100% 설정을 교체했다. 원본 비율을 유지하고 중앙 305px 영역에서 불투명도가 230을 넘는 픽셀이 12개보다 많은 행을 기준으로 머리부터 발까지의 높이를 추정했다. 발 아래 여백을 경지마다 보정했다. 초상은 기존 배율을 유지한다.

![연무장 비교](화면예시/growth-1-5.png)

| 경지 | 배율 | 모바일 연무장 인물 높이 추정 |
| --- | ---: | ---: |
| 삼류 | 68% | 177px |
| 이류 | 77% | 204px |
| 일류 | 84% | 227px |
| 절정 | 92% | 247px |
| 초절정 | 100% | 261px |
| 화경 | 98% | 262px |
| 현경 | 100% | 260px |
| 생사경 | 99% | 261px |

Chrome 390×844에서 8종을 비교했다. Playwright realm-characters.spec.js 모바일과 데스크톱 각 2건 통과. npm run build -- --outDir node_modules/.tmp/realm-size-check 성공.

## 최초 구현 검증

- frontend에서 npm run build -- --outDir node_modules/.tmp/realm-final-1220 성공. 기존 dist/assets 정리 권한 오류로 별도 경로를 사용했다.
- npm run test:unit -- --testTimeout=30000 통과. 최초 로그인 테스트 시간 초과 후 13개 파일 113건 모두 통과했다.
- E2E_MOBILE=1 환경에서 Playwright realm-characters.spec.js와 quests.spec.js 총 10건 통과. Chrome 모의 API를 사용했고 실서버 연동은 확인하지 않았다.
- 변경 JS·Vue 파일 ESLint 통과. 모바일 390×844에서 초상 8종과 삼류·생사경 전신을 확인했다. 삼류 턱 잘림을 수정했다.

| 경지 | 연무장 | 무인 성장 |
| --- | --- | --- |
| 삼류 | [연무장](화면예시/0-yard.png) | [성장 창](화면예시/0-growth.png) |
| 생사경 | [연무장](화면예시/80000-yard.png) | [성장 창](화면예시/80000-growth.png) |

## 2026-12-21 feat/lsm 반영

기존 feat/lsm의 9bc891f 위에 캐릭터 구현(ee332f9)과 성장 명세 대조 기록(89de86d)을 순서대로 적용했다. 적용 직후 원래 작업과 29개 파일의 내용이 일치했다. 사용자 작업 중인 AGENTS.md와 명세서 원본은 제외했다. 푸시 대상은 origin/feat/lsm이다.

- 임시 출력 폴더를 사용한 프론트엔드 배포 빌드 성공
- Vitest 전체 115건 통과(시간 제한 30초)
- Playwright 캐릭터·퀘스트 모의 API 테스트 10건 통과
