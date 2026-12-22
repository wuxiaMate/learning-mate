# 학습 에이전트 내부 서버

Spring의 학습 에이전트가 부르는 내부 서버다. 유튜브 강의 검색, 공부법 조사, 안내 문구와 추가 학습자료 작성, PDF 인쇄를 맡는다. 계획의 날짜, 과목, 시간 배분은 Spring이 정하고 이 서버는 바꾸지 않는다. 사용자 정보는 저장하지 않는다.

## 실행

```powershell
pip install -r backend/study-agent/requirements.txt
```

서버는 `.env`를 직접 읽지 않으므로 같은 PowerShell 창에 값을 먼저 불러온다. `.env`를 고쳤으면 다시 불러온다.

```powershell
Get-Content .env | Where-Object { $_ -match '^\s*[A-Za-z_]+\s*=' } | ForEach-Object { $n, $v = $_ -split '=', 2; Set-Item "env:$($n.Trim())" $v.Trim() }
```

```powershell
python backend/study-agent/server.py
```

`[학습 에이전트] 준비 완료` 메시지에 강의 검색과 공부법 조사가 켜졌는지 함께 나온다. 그다음 Spring을 같은 `STUDY_AGENT_INTERNAL_TOKEN`으로 실행한다.

이 서버가 꺼져 있거나 실패해도 Spring이 저장된 강의와 기본 문구로 계획을 만든다.

| 환경 변수 | 설정 위치 | 값 |
|---|---|---|
| `GMS_API_KEY` | Python | GMS 인증 키 (소백과 같은 값) |
| `YOUTUBE_API_KEY` | Python | YouTube Data API v3 키. 없으면 강의 검색만 끔 |
| `SERPAPI_API_KEY` | Python | SerpApi 키. 없으면 공부법 조사만 끔 |
| `STUDY_AGENT_INTERNAL_TOKEN` | Spring, Python | 두 프로세스에 같은 내부 인증 문자열. 32자 이상 |
| `STUDY_AGENT_WORKER_URL` | Spring | 기본 `http://127.0.0.1:8097` |
| `STUDY_AGENT_DAILY_LIMIT` | Spring | 사용자별 하루 생성 요청 수. 기본 10 (메모리 집계, 재시작 시 초기화) |
| `STUDY_AGENT_BIND_HOST`, `STUDY_AGENT_PORT` | Python | 기본 `127.0.0.1`, `8097` |
| `STUDY_AGENT_MODEL` | Python | 기본 `gpt-6-luna` |
| `STUDY_AGENT_REASONING` | Python | Responses API 추론 강도. 기본 `low`, 빈 값이면 보내지 않음 |
| `STUDY_AGENT_GMS_TIMEOUT` | Python | GMS 제한시간(초). 기본 35 (Spring 읽기 제한 40초보다 짧게) |
| `STUDY_AGENT_DATA_DIR` | Python | 조사한 글(md)을 둘 폴더. 기본 `backend/study-agent/data` (깃 제외) |

## 요청

모두 `POST`이고 `Authorization: Bearer <STUDY_AGENT_INTERNAL_TOKEN>`이 필요하다.

| 경로 | 언제 | 하는 일 | AI |
|---|---|---|---|
| `/lectures` | 계획을 짤 때 | 과목마다 `시험명 과목 강의영상`을 조회수순으로 검색해, 제목에 시험명과 과목 이름이 모두 있고 20분 이상인 영상을 10개까지 길이와 함께 반환. 계획 시간에 맞는 영상은 Spring이 고름 | 안 씀 |
| `/orders` | 단원 순서를 정할 때 | 학습자가 쓴 바람대로 단원 순서를 바꿈. 바람을 쓰지 않으면 부르지 않음 (`prompts/order.py`) | 1회 |
| `/guides` | 계획을 짤 때 | 확정된 계획에 목표, 핵심 한 줄, 할 일, 완료 기준을 씀 (`prompts/output.py`) | 1회 |
| `/research` | 주 1회 | 구글 검색 3번으로 글 9개를 md로 저장하고 공부법을 정함 (`prompts/judge.py`) | 1회 |
| `/curricula` | 계획을 짤 때 | 정보처리기사 외 시험의 커리큘럼 작성 (`prompt.py`) | 1회 |
| `/extras` | 추가 학습자료를 만들 때 | 단원 자료에서 고른 단계 1~3개를 참고해 모르는 개념을 같은 블록 형식으로 씀. 제한시간 90초 (`prompts/extra.py`) | 1회 |
| `/pdf` | 문제지나 추가 학습자료를 내려받을 때 | 받은 단계나 문제를 이 PC의 Chrome 또는 Edge로 인쇄 (`paper.py`) | 안 씀 |

- 토큰 불일치 401, 본문 256KB 초과·형식 오류 400, 키 없음·동시 실행 초과 503, 외부 요청이나 출력 검증 실패 502
- 자동으로 다시 시도하지 않는다. 사용자 요청문은 데이터로만 넣고 닉네임과 사용자 ID는 받지 않는다.
- 공부법 조사는 robots.txt가 막은 글, 내부망 주소, 8초나 2MB를 넘는 글을 건너뛴다. md는 30일 뒤 지운다.

프롬프트를 바꾸면 같은 파일의 버전(`VERSION`, `prompt.py`는 `PROMPT_VERSION`)을 올린다.
