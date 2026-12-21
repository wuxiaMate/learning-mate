# 학습 에이전트 내부 서버

Spring의 `POST /api/study-agent/curricula`는 입력 검증, 시간표 칸 → 구간 변환, 시험 지식·학습 방식 고르기를 마친 재료를 이 프로세스에 보낸다. 이 서버는 재료로 프롬프트와 출력 스키마를 만들어 GMS Responses API(`gpt-6-luna`)를 한 번 부르고, 출력을 검증해 돌려준다. 특정 분야나 시험을 모르고 Spring이 보낸 데이터만 쓴다. 표준 라이브러리만 쓴다.

## 실행

```powershell
python backend/study-agent/server.py
```

`[학습 에이전트] 준비 완료` 메시지가 나오면 Spring을 같은 `STUDY_AGENT_INTERNAL_TOKEN`으로 실행한다. 이 서버가 꺼져 있거나 실패하면 Spring이 규칙 기반 커리큘럼으로 대신 응답하므로 기능은 계속 동작한다.

| 환경 변수 | 설정 위치 | 값 |
|---|---|---|
| `GMS_API_KEY` | Python | GMS 인증 키 (소백과 같은 값) |
| `STUDY_AGENT_INTERNAL_TOKEN` | Spring, Python | 두 프로세스에 같은 내부 인증 문자열. 32자 이상 |
| `STUDY_AGENT_WORKER_URL` | Spring | 기본 `http://127.0.0.1:8097` |
| `STUDY_AGENT_DAILY_LIMIT` | Spring | 사용자별 하루 생성 요청 수. 기본 10 (메모리 집계, 재시작 시 초기화) |
| `STUDY_AGENT_BIND_HOST`, `STUDY_AGENT_PORT` | Python | 기본 `127.0.0.1`, `8097` |
| `STUDY_AGENT_MODEL` | Python | 기본 `gpt-6-luna` |
| `STUDY_AGENT_REASONING` | Python | Responses API 추론 강도. 기본 `low`, 빈 값이면 보내지 않음 |
| `STUDY_AGENT_GMS_TIMEOUT` | Python | GMS 제한시간(초). 기본 35 (Spring 읽기 제한 40초보다 짧게) |

## 요청과 응답

- `POST /curricula`, `Authorization: Bearer <STUDY_AGENT_INTERNAL_TOKEN>`
- 토큰 불일치 401, 본문 32KB 초과·JSON 오류·재료 형식 오류 400, 동시 실행 4개 초과 503, GMS 실패·출력 검증 실패 502
- 응답: `weekGoal`, `diagnosis{attempts, weakSubjects, note}`, `items[{slotId, tag, subject, title, detail}]`, `searchKeywords`, `model`, `promptVersion`, `usage`
- 재시도하지 않는다. 사용자 요청문은 데이터로만 넣고, 닉네임·사용자 ID는 받지 않는다.

## 출력 검증

- 구간마다 항목 정확히 1개, 구간 ID 일치, 태그는 학습 방식 태그 안, 필수 태그 포함
- 제목에 URL·마크다운 링크·시각 금지, 길이 제한. 설명·목표의 링크는 지움
- 근거 있는 시험에서 진단된 약한 과목은 1번 이상 다룸

프롬프트나 학습 방식 파일을 바꾸면 `prompt.py`의 `PROMPT_VERSION`을 올린다.
