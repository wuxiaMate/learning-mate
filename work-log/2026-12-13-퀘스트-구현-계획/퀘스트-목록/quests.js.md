# 화면용 목록과 수련 필터

[원본 파일](../../../frontend/src/lib/quests.js) · [개발 계획](../기능별-개발-계획.md) · [확정 정책](../결정사항.md)

두 배열과 추첨 수를 서버 리소스에서 읽는다. 화면의 예시 계산도 30분 이상인 회차만 사용한다. 한국 입관 시각과 종료일을 따로 준비하므로 자정에 요일이 바뀌더라도 밤 수련을 판정할 수 있다. 예시 기록에 종료 시각이 없을 때만 시작 시각과 순공을 사용한다.

조회 API 연결 전까지 프론트 빌드에 저장소의 JSON이 필요하다. 지급 시에는 서버가 본인의 종료 세션을 다시 읽는다.

```javascript
// 수정 — 공용 목록과 기간별 표시 기록
import { MINUTE, SERVICE_TIME_ZONE, clockFormatter, startOfWeek, zonedDateKey } from './dates.js'
import catalog from '../../../backend/src/main/resources/quest/catalog-v1.json' with { type: 'json' }

// 퀘스트 조회 API 연결 전까지 서버 리소스의 목록과 추첨 수를 그대로 사용한다.
export const { drawCount: DAILY_COUNT, quests: DAILY_QUESTS } = catalog.daily
export const { drawCount: WEEKLY_COUNT, quests: WEEKLY_QUESTS } = catalog.weekly

// 조회 API 연결 전 화면용 기록이다. 서버 보상의 근거로 사용하지 않는다.
const kstClock = clockFormatter(SERVICE_TIME_ZONE)
export function questWeekRecords(records, today) {
  const from = startOfWeek(today)
  return records
    .filter(
      (record) => (!record.status || record.status === 'ENDED') && record.duration >= 30 * MINUTE,
    )
    .map((record) => {
      // 기존 예시 기록에는 종료 시각이 없어 시작 시각과 순공으로 계산한다.
      const start = new Date(record.startedAt).getTime()
      const end = record.endedAt ? new Date(record.endedAt).getTime() : start + record.duration
      return { ...record, day: zonedDateKey(end, SERVICE_TIME_ZONE), time: kstClock.format(start) }
    })
    .filter(({ day }) => day >= from && day <= today)
}
// ... 기존 추첨과 표시 함수 생략
```
