# 일일·주간 퀘스트 47개 · v1

[원본 파일](../../../backend/src/main/resources/quest/catalog-v1.json) · [개발 계획](../기능별-개발-계획.md) · [확정 정책](../결정사항.md)

일일은 7개 중 4개, 주간은 40개 중 15개다. 수련은 한 회차 순공 30분 이상, 종료된 한국 날짜에 반영한다. 아침과 밤은 한국 입관 시각으로 판정한다. 입장 과제는 수련 시간과 별도로 계산한다.

이전 [프론트 목록](../../../frontend/src/lib/quests.js)의 53개에서 계획 완료 4개와 타임랩스 2개를 제거했다. 밤 시작 시각과 장소·메모 이름을 정리했다. 유지한 47개의 ID·지표·목표·내공과 상대 순서는 그대로다. 질문 번호는 [확정 정책](../결정사항.md)에 대응한다. ‘미계산’은 현재 화면에 계산식이 없는 14개 후보를 가리킨다. 서버 판정과 내공 지급은 개발 예정이다.

## 일일 퀘스트

| 순번 | ID | 이름 | 지표 | 목표 | 내공 | 기준·현황 |
| ---: | --- | --- | --- | ---: | ---: | --- |
| 1 | `d-focus-30` | 순공 30분 쌓기 | `todayMinutes` | 30분 | +20 | 순공 합계 |
| 2 | `d-focus-90` | 순공 1시간 30분 쌓기 | `todayMinutes` | 90분 | +40 | 순공 합계 |
| 3 | `d-retreat` | 폐관 수련 1회 마치기 | `todaySessions` | 1회 | +20 | 폐관 횟수 · Q6 |
| 4 | `d-breathing` | 운기 조식 1회 하기 | `todayBreathing` | 1회 | +15 | 운기 횟수 · Q6 |
| 5 | `d-note` | 수련록에 한 줄 남기기 | `todayNotes` | 1건 | +10 | 메모 입력 없음 · Q1 |
| 6 | `d-morning` | 아침 9시 전에 수련 시작하기 | `todayMorning` | 1회 | +25 | 9시 전 시작 · Q7 |
| 7 | `d-goal` | 하루 순공 목표 채우기 | `todayGoal` | 1회 | +30 | 목표 달성 여부 · Q8 |

## 주간 퀘스트

| 순번 | ID | 이름 | 지표 | 목표 | 내공 | 기준·현황 |
| ---: | --- | --- | --- | ---: | ---: | --- |
| 1 | `w-focus-300` | 이번 주 순공 5시간 | `weekMinutes` | 300분 | +60 | 순공 합계 |
| 2 | `w-focus-600` | 이번 주 순공 10시간 | `weekMinutes` | 600분 | +120 | 순공 합계 |
| 3 | `w-focus-900` | 이번 주 순공 15시간 | `weekMinutes` | 900분 | +180 | 순공 합계 |
| 4 | `w-focus-1200` | 이번 주 순공 20시간 | `weekMinutes` | 1200분 | +240 | 순공 합계 |
| 5 | `w-days-3` | 3일 수련하기 | `weekDays` | 3일 | +40 | 서로 다른 수련일 · Q6·13 |
| 6 | `w-days-4` | 4일 수련하기 | `weekDays` | 4일 | +55 | 서로 다른 수련일 · Q6·13 |
| 7 | `w-days-5` | 5일 수련하기 | `weekDays` | 5일 | +70 | 서로 다른 수련일 · Q6·13 |
| 8 | `w-days-6` | 6일 수련하기 | `weekDays` | 6일 | +85 | 서로 다른 수련일 · Q6·13 |
| 9 | `w-days-7` | 7일 내내 수련하기 | `weekDays` | 7일 | +120 | 서로 다른 수련일 · Q6·13 |
| 10 | `w-sessions-5` | 폐관 수련 5회 | `weekSessions` | 5회 | +40 | 폐관 횟수 · Q6 |
| 11 | `w-sessions-10` | 폐관 수련 10회 | `weekSessions` | 10회 | +80 | 폐관 횟수 · Q6 |
| 12 | `w-sessions-15` | 폐관 수련 15회 | `weekSessions` | 15회 | +110 | 폐관 횟수 · Q6 |
| 13 | `w-sessions-20` | 폐관 수련 20회 | `weekSessions` | 20회 | +150 | 폐관 횟수 · Q6 |
| 14 | `w-breathing-2` | 운기 조식 2회 | `weekBreathing` | 2회 | +25 | 미계산 · 운기 횟수 |
| 15 | `w-breathing-4` | 운기 조식 4회 | `weekBreathing` | 4회 | +45 | 미계산 · 운기 횟수 |
| 16 | `w-breathing-6` | 운기 조식 6회 | `weekBreathing` | 6회 | +65 | 미계산 · 운기 횟수 |
| 17 | `w-morning-1` | 아침 수련 1회 | `weekMorning` | 1회 | +20 | 9시 전 시작 · Q7 |
| 18 | `w-morning-3` | 아침 수련 3회 | `weekMorning` | 3회 | +50 | 9시 전 시작 · Q7 |
| 19 | `w-morning-5` | 아침 수련 5회 | `weekMorning` | 5회 | +80 | 9시 전 시작 · Q7 |
| 20 | `w-night-1` | 밤 9시 이후 수련 1회 | `weekNight` | 1회 | +20 | 21시부터 시작 · Q7 |
| 21 | `w-night-3` | 밤 9시 이후 수련 3회 | `weekNight` | 3회 | +45 | 21시부터 시작 · Q7 |
| 22 | `w-waterfall` | 폭포 석굴에서 수련하기 | `placeWaterfall` | 1회 | +30 | 미계산 · WATERFALL |
| 23 | `w-cave` | 폐관 동굴에서 수련하기 | `placeCave` | 1회 | +30 | 미계산 · 폐관 동굴 · Q12 |
| 24 | `w-chamber` | 은거 석실에서 수련하기 | `placeChamber` | 1회 | +30 | 미계산 · 은거 석실 · Q12 |
| 25 | `w-pavilion` | 화산 운해정에서 수련하기 | `placePavilion` | 1회 | +30 | 미계산 · 화산 운해정 · Q12 |
| 26 | `w-subjects-2` | 과목 2개 이상 수련 | `weekSubjects` | 2개 | +30 | 서로 다른 과목 · Q10 |
| 27 | `w-subjects-3` | 과목 3개 이상 수련 | `weekSubjects` | 3개 | +45 | 서로 다른 과목 · Q10 |
| 28 | `w-subjects-4` | 과목 4개 이상 수련 | `weekSubjects` | 4개 | +60 | 서로 다른 과목 · Q10 |
| 29 | `w-long-60` | 한 번에 60분 수련 1회 | `weekLong60` | 1회 | +35 | 한 회차 60분 이상 · Q7 |
| 30 | `w-long-60x3` | 한 번에 60분 수련 3회 | `weekLong60` | 3회 | +80 | 한 회차 60분 이상 · Q7 |
| 31 | `w-long-90` | 한 번에 90분 수련 1회 | `weekLong90` | 1회 | +50 | 한 회차 90분 이상 · Q7 |
| 32 | `w-goal-2` | 하루 목표 2일 달성 | `weekGoalDays` | 2일 | +40 | 미계산 · 목표 달성일 · Q8·13 |
| 33 | `w-goal-4` | 하루 목표 4일 달성 | `weekGoalDays` | 4일 | +75 | 미계산 · 목표 달성일 · Q8·13 |
| 34 | `w-goal-6` | 하루 목표 6일 달성 | `weekGoalDays` | 6일 | +110 | 미계산 · 목표 달성일 · Q8·13 |
| 35 | `w-exam-2` | 시험 연결 수련 2회 | `weekExamSessions` | 2회 | +30 | 시험 연결 회차 · Q10 |
| 36 | `w-exam-5` | 시험 연결 수련 5회 | `weekExamSessions` | 5회 | +65 | 시험 연결 회차 · Q10 |
| 37 | `w-note-2` | 수련록 메모 2건 남기기 | `weekNotes` | 2건 | +25 | 미계산 · 메모 입력 없음 · Q1 |
| 38 | `w-note-5` | 수련록 메모 5건 남기기 | `weekNotes` | 5건 | +55 | 미계산 · 메모 입력 없음 · Q1 |
| 39 | `w-together-1` | 합동 수련방 1회 참여 | `weekTogether` | 1회 | +30 | 미계산 · 방 입장 · Q9 |
| 40 | `w-together-3` | 합동 수련방 3회 참여 | `weekTogether` | 3회 | +70 | 미계산 · 방 입장 · Q9 |

## 변경 코드

목록 버전은 `version`, 기간별 선정 수는 `drawCount`, 후보는 `quests`에 둔다. 수정한 주간 후보 예시다. 첫 지급 뒤 개정할 때는 과거 버전을 보존한다.

```json
[
  {
    "id": "w-night-1",
    "title": "밤 9시 이후 수련 1회",
    "metric": "weekNight",
    "goal": 1,
    "reward": 20
  },
  {
    "id": "w-cave",
    "title": "폐관 동굴에서 수련하기",
    "metric": "placeCave",
    "goal": 1,
    "reward": 30
  },
  {
    "id": "w-note-2",
    "title": "수련록 메모 2건 남기기",
    "metric": "weekNotes",
    "goal": 2,
    "reward": 25
  }
]
```
