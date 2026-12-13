# catalog-v1.json · FC-QT-900-006

[원본](../../../backend/src/main/resources/quest/catalog-v1.json) · [작업 기록](../README.md)

기본 목록의 최초 적용일 effectiveFrom을 추가한다. 서버에서 기간별 목록 검증과 회원별 고정 추첨에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```json
{
  "version": "v1",

  "effectiveFrom": "1970-01-01",
  "daily": {
    "drawCount": 4,
    "quests": [
      { "id": "d-focus-30", "title": "순공 30분 쌓기", "metric": "todayMinutes", "goal": 30, "reward": 20 },
      { "id": "d-focus-90", "title": "순공 1시간 30분 쌓기", "metric": "todayMinutes", "goal": 90, "reward": 40 },
      { "id": "d-retreat", "title": "폐관 수련 1회 마치기", "metric": "todaySessions", "goal": 1, "reward": 20 },
      { "id": "d-breathing", "title": "운기 조식 1회 하기", "metric": "todayBreathing", "goal": 1, "reward": 15 },
      { "id": "d-note", "title": "수련록에 한 줄 남기기", "metric": "todayNotes", "goal": 1, "reward": 10 },
      { "id": "d-morning", "title": "아침 9시 전에 수련 시작하기", "metric": "todayMorning", "goal": 1, "reward": 25 },
      { "id": "d-goal", "title": "하루 순공 목표 채우기", "metric": "todayGoal", "goal": 1, "reward": 30 }
    ]
  },
  "weekly": {
    "drawCount": 15,
    "quests": [
      { "id": "w-focus-300", "title": "이번 주 순공 5시간", "metric": "weekMinutes", "goal": 300, "reward": 60 },
      { "id": "w-focus-600", "title": "이번 주 순공 10시간", "metric": "weekMinutes", "goal": 600, "reward": 120 },
      { "id": "w-focus-900", "title": "이번 주 순공 15시간", "metric": "weekMinutes", "goal": 900, "reward": 180 },
      { "id": "w-focus-1200", "title": "이번 주 순공 20시간", "metric": "weekMinutes", "goal": 1200, "reward": 240 },
      { "id": "w-days-3", "title": "3일 수련하기", "metric": "weekDays", "goal": 3, "reward": 40 },
      { "id": "w-days-4", "title": "4일 수련하기", "metric": "weekDays", "goal": 4, "reward": 55 },
      { "id": "w-days-5", "title": "5일 수련하기", "metric": "weekDays", "goal": 5, "reward": 70 },
      { "id": "w-days-6", "title": "6일 수련하기", "metric": "weekDays", "goal": 6, "reward": 85 },
      { "id": "w-days-7", "title": "7일 내내 수련하기", "metric": "weekDays", "goal": 7, "reward": 120 },
      { "id": "w-sessions-5", "title": "폐관 수련 5회", "metric": "weekSessions", "goal": 5, "reward": 40 },
      { "id": "w-sessions-10", "title": "폐관 수련 10회", "metric": "weekSessions", "goal": 10, "reward": 80 },
      { "id": "w-sessions-15", "title": "폐관 수련 15회", "metric": "weekSessions", "goal": 15, "reward": 110 },
      { "id": "w-sessions-20", "title": "폐관 수련 20회", "metric": "weekSessions", "goal": 20, "reward": 150 },
      { "id": "w-breathing-2", "title": "운기 조식 2회", "metric": "weekBreathing", "goal": 2, "reward": 25 },
      { "id": "w-breathing-4", "title": "운기 조식 4회", "metric": "weekBreathing", "goal": 4, "reward": 45 },
      { "id": "w-breathing-6", "title": "운기 조식 6회", "metric": "weekBreathing", "goal": 6, "reward": 65 },
      { "id": "w-morning-1", "title": "아침 수련 1회", "metric": "weekMorning", "goal": 1, "reward": 20 },
      { "id": "w-morning-3", "title": "아침 수련 3회", "metric": "weekMorning", "goal": 3, "reward": 50 },
      { "id": "w-morning-5", "title": "아침 수련 5회", "metric": "weekMorning", "goal": 5, "reward": 80 },
      { "id": "w-night-1", "title": "밤 9시 이후 수련 1회", "metric": "weekNight", "goal": 1, "reward": 20 },
      { "id": "w-night-3", "title": "밤 9시 이후 수련 3회", "metric": "weekNight", "goal": 3, "reward": 45 },
      { "id": "w-waterfall", "title": "폭포 석굴에서 수련하기", "metric": "placeWaterfall", "goal": 1, "reward": 30 },
      { "id": "w-cave", "title": "폐관 동굴에서 수련하기", "metric": "placeCave", "goal": 1, "reward": 30 },
      { "id": "w-chamber", "title": "은거 석실에서 수련하기", "metric": "placeChamber", "goal": 1, "reward": 30 },
      { "id": "w-pavilion", "title": "화산 운해정에서 수련하기", "metric": "placePavilion", "goal": 1, "reward": 30 },
      { "id": "w-subjects-2", "title": "과목 2개 이상 수련", "metric": "weekSubjects", "goal": 2, "reward": 30 },
      { "id": "w-subjects-3", "title": "과목 3개 이상 수련", "metric": "weekSubjects", "goal": 3, "reward": 45 },
      { "id": "w-subjects-4", "title": "과목 4개 이상 수련", "metric": "weekSubjects", "goal": 4, "reward": 60 },
      { "id": "w-long-60", "title": "한 번에 60분 수련 1회", "metric": "weekLong60", "goal": 1, "reward": 35 },
      { "id": "w-long-60x3", "title": "한 번에 60분 수련 3회", "metric": "weekLong60", "goal": 3, "reward": 80 },
      { "id": "w-long-90", "title": "한 번에 90분 수련 1회", "metric": "weekLong90", "goal": 1, "reward": 50 },
      { "id": "w-goal-2", "title": "하루 목표 2일 달성", "metric": "weekGoalDays", "goal": 2, "reward": 40 },
      { "id": "w-goal-4", "title": "하루 목표 4일 달성", "metric": "weekGoalDays", "goal": 4, "reward": 75 },
      { "id": "w-goal-6", "title": "하루 목표 6일 달성", "metric": "weekGoalDays", "goal": 6, "reward": 110 },
      { "id": "w-exam-2", "title": "시험 연결 수련 2회", "metric": "weekExamSessions", "goal": 2, "reward": 30 },
      { "id": "w-exam-5", "title": "시험 연결 수련 5회", "metric": "weekExamSessions", "goal": 5, "reward": 65 },
      { "id": "w-note-2", "title": "수련록 메모 2건 남기기", "metric": "weekNotes", "goal": 2, "reward": 25 },
      { "id": "w-note-5", "title": "수련록 메모 5건 남기기", "metric": "weekNotes", "goal": 5, "reward": 55 },
      { "id": "w-together-1", "title": "합동 수련방 1회 참여", "metric": "weekTogether", "goal": 1, "reward": 30 },
      { "id": "w-together-3", "title": "합동 수련방 3회 참여", "metric": "weekTogether", "goal": 3, "reward": 70 }
    ]
  }
}
```
