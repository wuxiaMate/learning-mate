# LearningMate (wuxiaMate)

> 무협 세계관의 학습 메이트 — 카메라 AI로 **순공(순수 공부 시간)** 을 측정하고, 수련·내공·경지로 공부 습관을 키우는 웹 서비스

| 항목 | 내용 |
| --- | --- |
| 과정 | SSAFY 16기 관통 프로젝트 — 프로젝트 기획 |
| 팀 | wuxiaMate (김정호, 이상민) |
| 문서 | 기획서 v0.1 초안 (2026-12-08) |
| 산출물 | [WBS·간트차트](docs/WBS/LearningMate_WBS_간트차트.xlsx) · [기능명세서 v1.2](docs/SPEC/LearningMate_기능명세서.xlsx) · [유스케이스](docs/SPEC/LearningMate_유스케이스.html) · [ERD](docs/ERD/00-erd.html) · [화면 설계 (Wireframe)](Wireframe/index.html) |

## 저장소 구성과 빠른 시작

이 저장소에는 실행과 제출에 필요한 파일만 둡니다. 배포 가능한 버전은 `main`, 개발 통합은 `develop` 브랜치에서 관리합니다. 테스트 코드와 작업 기록(`work-log/`)은 저장소에 올리지 않습니다. 규칙은 [AGENTS.md](AGENTS.md)와 [.gitignore](.gitignore)에 있습니다.

```
.
├─ backend/            Spring Boot 백엔드 (Java 21, MyBatis, Flyway)
│  ├─ src/main/        API·도메인 코드, db/migration, MyBatis 매퍼
│  └─ sobaek/          소백(영물 길잡이) Python 안내 서비스
├─ frontend/           Vue 3 + Vite 웹 앱 (실행·빌드 파일만)
├─ tools/phone-use/    수련 카메라 AI 판정 서버 (MediaPipe, Docker)
├─ tools/dev-server/   develop 전용 개발 서버와 자동 반영
├─ tools/prod-server/  실서비스 서버 실행 설정 (HTTPS, 백업, 되돌리기)
├─ docs/
│  ├─ SPEC/            기능명세서(v1.2), 유스케이스
│  ├─ WBS/             WBS·간트차트
│  ├─ AGENT/           학습 에이전트 개발 문서, 정보처리기사 분석 자료, 화면·문제지 샘플
│  ├─ ERD/             ERD 문서와 관계도 (html)
│  └─ SQL/             개발 데이터 dev_seed_100.sql
├─ Wireframe/          현재 화면 캡처 77장과 목차(index.html)
├─ docker-compose.yml  로컬 MySQL 8.4, 소백, 카메라 AI 판정 서버
└─ .env.example        로컬 실행 환경 변수 양식
```

| 준비물 | 버전 |
| --- | --- |
| JDK | 21 (`JAVA_HOME` 지정) |
| Node.js | 22.18 이상 또는 24.12 이상 |
| Docker | Docker Compose 포함 |
| Python | 3.12 (AI 서비스를 쓸 때만) |

```powershell
# 1) 환경 변수: 양식을 복사한 뒤 비밀번호 등을 채운다
Copy-Item .env.example .env
Copy-Item backend/src/main/resources/application-local.example.yml backend/src/main/resources/application-local.yml

# 2) MySQL (저장소 루트)
docker compose up -d --wait mysql

# 3) 백엔드 → http://localhost:8080
Set-Location backend
.\mvnw.cmd spring-boot:run

# 4) 프론트 (새 PowerShell 창) → http://localhost:5173
Set-Location frontend
npm ci
npm run dev
```

자세한 실행 방법은 [7장](#7-시스템-구성과-기술-스택)의 백엔드 로컬 실행, 개발 데이터 넣기, AI 서비스 실행을 참고합니다. 프론트 화면과 폴더 설명은 [frontend/README.md](frontend/README.md)에 있습니다.

Windows에서는 Docker Desktop을 켠 뒤 [hawsanMate.cmd](hawsanMate.cmd)로 전체와 폰 접속 주소를 한 번에 실행할 수 있습니다(폰 접속은 PC와 폰에 Tailscale 필요). 다시 실행하면 켜져 있던 것을 끄고 재시작합니다. 창을 닫으면 서버와 Docker 컨테이너가 모두 꺼지고, 서버 로그는 `logs` 폴더에 남습니다. 빠진 준비물은 실행 창에 표시됩니다.

`develop`에 병합된 최신 버전을 팀원과 같은 주소에서 확인하는 개발 서버와 PR 자동 검사는 [tools/dev-server/README.md](tools/dev-server/README.md)에 있습니다.

## 목차

- [저장소 구성과 빠른 시작](#저장소-구성과-빠른-시작)

1. [프로젝트 개요](#1-프로젝트-개요)
2. [대상 사용자와 페르소나](#2-대상-사용자와-페르소나)
3. [핵심 시나리오와 화면 흐름](#3-핵심-시나리오와-화면-흐름)
4. [요구사항](#4-요구사항)
5. [유스케이스 다이어그램](#5-유스케이스-다이어그램)
6. [화면 설계](#6-화면-설계)
7. [시스템 구성과 기술 스택](#7-시스템-구성과-기술-스택)
8. [개발 일정 (WBS·간트차트)](#8-개발-일정-wbs간트차트)
9. [역할 분담](#9-역할-분담)
10. [산출물](#10-산출물)

---

## 1. 프로젝트 개요

### 1.1 배경

- 공부 타이머 앱은 타이머만 켜 두고 자리를 비워도 시간이 쌓임 → 기록된 시간과 실제 공부 시간이 어긋남
- 기록이 쌓여도 다음 공부로 이어지는 동기 부여 장치가 약함
- 계획·측정·기록·통계가 서로 다른 앱에 흩어져 흐름이 끊김

### 1.2 목표

| 목표 | 내용 |
| --- | --- |
| 정확한 순공 측정 | 카메라 AI가 집중·자리 비움·판정 불가를 판정, 자리 비움과 일시정지 시간은 순공에서 제외 |
| 개인정보 보호 | 카메라 화면은 판정 서버에서 분석한 뒤 바로 버리고, 판정 결과만 수련 기록으로 저장 |
| 습관 형성 | 수련 결과에 따라 내공 보상, 경지 상승, 문파 랭킹으로 꾸준함에 보상 |
| 하나의 학습 흐름 | 계획 → 수련(입관·출관) → 수련록 → 순공 통계를 한 서비스 안에서 연결 |
| 함께 공부 | 합동 수련방에서 초대 코드로 모여 서로의 접속·수련 상태를 확인 |

### 1.3 세계관 용어

| 용어 | 뜻 |
| --- | --- |
| 연무장 | 메인 화면 (캐릭터 상태, 오늘 현황, 오늘 일정, 다가오는 시험) |
| 폐관 수련 / 운기 조식 | 목표 시간이 있는 집중 / 목표 없는 집중 |
| 입관 / 출관 | 수련 시작 / 수련 종료 |
| 순공 | 실제로 집중한 시간 (자리 비움·일시정지 제외) |
| 내공 · 경지 | 수련 보상 점수 · 내공에 따른 단계 (삼류부터 시작) |
| 무호 · 문파 | 닉네임 · 소속 그룹 (현재 화산파) |
| 수련록 | 일정과 수련 기록을 함께 보는 월간 달력 |

---

## 2. 대상 사용자와 페르소나

| 구분 | 페르소나 A — 수험생 | 페르소나 B — 계획형 대학생 | 페르소나 C — 스터디 모임 |
| --- | --- | --- | --- |
| 상황 | 자격증 시험까지 D-30, 매일 6시간 목표 | 수업·과제 사이에 공부 시간을 쪼개 씀 | 온라인으로 함께 공부하는 3~4인 모임 |
| 불편 | 타이머 시간과 실제 공부 시간이 다름 | 계획을 세워도 지켰는지 확인이 어려움 | 서로 공부 중인지 알 수 없어 느슨해짐 |
| 기대 | 자리 비움을 뺀 정확한 순공, 시험 D-Day | 주간 계획표와 계획 대비 실제 순공 | 합동 수련방, 문파 랭킹 |
| 주 사용 기능 | 폐관 수련, 시험 관리, 순공 통계 | 계획·반복 계획, 오늘의 계획, 수련록 | 합동 수련방, 초대 코드, 랭킹 |

---

## 3. 핵심 시나리오와 화면 흐름

### 시나리오 1 — 첫 입문

1. 화산 정문에서 Google·카카오·네이버 중 하나로 로그인
2. 약관 동의 (필수: 이용약관·개인정보 수집·이용·만 14세 이상)
3. 무호 입력 → 사용 가능 여부 즉시 확인
4. 직업 선택 (대학생·직장인·취준생 등 15개)
5. 문파 선택(화산파) → 경지 삼류·내공 0으로 연무장 입장

### 시나리오 2 — 폐관 수련 (핵심)

1. 연무장에서 오늘의 일정 확인 → [폐관 수련]
2. 수련 준비: 이름·과목·시험·집중 시간·장소·배경음 선택 (마지막 환경으로 미리 채움)
3. 카메라 점검 → 입관
4. 수련 중: AI가 집중·자리 비움 판정, 일시정지·재개, 화면 이탈·연결 끊김 시 자동 일시정지
5. 출관 → 결과 화면: 실제 순공, 집중률, 달성률, 내공 보상

### 시나리오 3 — 기록과 성장 확인

1. 수련록 월간 달력에서 날짜를 눌러 일정과 수련 기록 확인 → 수련 상세 (구간 띠, 이벤트 기록)
2. 순공 통계: 주간·월간 그래프, 잔디 달력, 과목별·시간대별 순공
3. 문파 대 문파 랭킹, 문파 안 개인 랭킹 확인

### 화면 흐름 (Screen Flow)

```mermaid
flowchart LR
    gate[화산 정문<br/>로그인] --> cb[로그인 콜백]
    cb -->|처음 온 사용자| terms[약관 동의] --> nick[무호 정하기] --> job[직업 정하기] --> sect[문파 정하기] --> yard
    cb -->|탈퇴 30일 이내| recover[계정 복구] --> yard
    cb -->|기존 사용자| yard[연무장]
    cb -->|직업이 없는 기존 사용자| job2[직업 입력] --> yard

    yard --> prep[수련 준비<br/>카메라 점검] --> session[수련 중]
    session --> endc[출관 확인] --> result[출관 결과]
    result --> yard
    yard -.진행 중 수련.-> resume[수련 이어하기] --> session

    yard --> rec[수련록<br/>월간 달력] --> event[일정 추가·수정]
    yard --> helper[학습 도우미] --> exam[시험 일정]
    rec --> detail[수련 상세] --> edit[수련록 수정]
    yard --> stats[순공 통계·랭킹]
    yard --> room[문파 합동 수련] --> roomc[방 목록 / 방 만들기] --> consent[입장 준비] --> rm[수련방]
    yard --> setting[설정] --> subj[과목 관리]
    setting --> logout[로그아웃 / 회원 탈퇴]
```

---

## 4. 요구사항

- 상세 명세: [기능명세서 v1.2](docs/SPEC/LearningMate_기능명세서.xlsx) — 요구사항 46개, 화면 40개, 기능 168개 (삭제 7개 포함). v1.2에서 추가 기능 제안(4단계) 반영
- 우선순위: 개발 단계 기준 — **필수** = 1단계(공통 기반·개인 수련), **추가** = 2단계(개인 학습), **심화** = 3단계(그룹·보상)
- 구현: 2026-12-08 기준 구현 완료 수 / 기능 수 (삭제 3개 제외). 수련록 메모·오늘 내공·영웅담·퀘스트는 2026-12-13 검증 결과 반영.

### 4.1 기능 요구사항

| 번호 | 분류 | 요구사항명 | 요구사항 상세 | 우선순위 | 구현 |
| --- | --- | --- | --- | --- | --- |
| RQ-CM-001 | 공통 | 인증·권한 | 로그인 필요 API 보호, 남의 데이터 접근 차단 | 필수 | 2/2 |
| RQ-CM-002 | 공통 | 오류·동시성 | 공통 오류 응답 형식, 동시 수정 방지(version) | 필수 | 2/2 |
| RQ-CM-003 | 공통 | 입력·시간 규칙 | 입력 길이·공백 규칙, 한국 시간 기준 날짜 계산 | 필수 | 2/2 |
| RQ-AC-001 | 계정 | 소셜 로그인 | Google·카카오·네이버 로그인과 결과 처리 | 필수 | 4/4 |
| RQ-AC-002 | 계정 | 개발용 관리자 | local·dev 전용 바로 입장 | 필수 | 1/1 |
| RQ-AC-003 | 계정 | 약관 동의 | 가입 동의, 만 14세 제한, 약관 개정 재동의 | 필수 | 2/3 |
| RQ-AC-004 | 계정 | 무호·직업·문파 | 가입 시 무호(닉네임)·직업·문파 정하기, 기존 회원 직업 입력 | 필수 | 4/4 |
| RQ-AC-005 | 계정 | 로그인 유지 | 30일 로그인 유지, 소셜 계정마다 다른 계정 | 필수 | 1/1 |
| RQ-AC-006 | 계정 | 탈퇴·복구 | 탈퇴, 30일 안 복구, 새로 시작, 영구 삭제 | 필수 | 1/3 |
| RQ-SE-001 | 설정 | 계정·목표 설정 | 무호·직업 변경, 하루 목표 순공, 마케팅 동의, 로그아웃 | 필수 | 5/5 |
| RQ-YD-001 | 연무장 | 연무장 현황 | 수련 시작 진입, 기능 메뉴 | 필수 | 0/2 |
| RQ-TX-001 | 과목 | 과목 관리 | 과목 등록·수정·삭제, 수련 준비에서 즉석 추가 | 필수 | 0/4 |
| RQ-TR-001 | 수련 | 입관 | 수련 준비, 마지막 수련 환경, 카메라 점검·선택, 세션 시작 | 필수 | 0/5 |
| RQ-TR-002 | 수련 | 측정 | AI 상태 판정, 이벤트 전송, 끊김·화면 숨김·일시정지 처리 | 필수 | 0/8 |
| RQ-TR-003 | 수련 | 수련 이어하기 | 새로고침·재접속 복구, 다른 기기 수련 차단 | 필수 | 0/2 |
| RQ-TR-004 | 수련 | 출관 | 종료, 확인 창, 결과 계산, 자동 종료, 탈퇴·로그아웃 시 처리 | 필수 | 0/8 |
| RQ-TR-005 | 수련 | 수련 화면 | 타이머, 수련 풍경, 배경음, 몰입 보기 | 필수 | 0/3 |
| RQ-RC-001 | 수련록 | 수련록 조회 | 월간 달력, 기록 찾기, 수련 상세 | 필수 | 1/3 |
| RQ-RC-002 | 수련록 | 수련록 수정·보존 | 이름·과목·시험·메모 수정, 기록 삭제 없음 | 필수 | 1/2 |
| RQ-TL-001 | 타임랩스 | 타임랩스 | 촬영 설정, 기기 안 촬영·저장·재생 (서버 전송 없음) | 필수 | 0/6 |
| RQ-OP-001 | 운영 | 데이터 보호·복구 | 백업, 운영·스테이징 분리, 스키마 관리, 재계산 | 필수 | 1/4 |
| RQ-TX-003 | 과목 | 국가자격 시험일정 | 공공데이터 시험일정 조회·종목 검색·내 시험 추가, 서버 중계·캐시 | 추가 기능 | 0/4 |
| RQ-TX-002 | 과목 | 시험 관리 | 시험 등록·수정·삭제, D-Day, 연무장 다가오는 시험 | 추가 | 0/4 |
| RQ-SC-001 | 계획 | 계획 등록·수정 | 계획 CRUD, 자정 넘는 계획, 겹침 금지 | 추가 | 0/5 |
| RQ-SC-002 | 계획 | 반복 계획 | 매일·요일 반복, 이 날만 / 이후 모두 수정·삭제 | 추가 | 0/3 |
| RQ-SC-003 | 계획 | 일정 보기 | 주간표, 오늘의 계획, 수련 준비의 계획 연결 | 추가 | 0/3 |
| RQ-SC-005 | 계획 | 출관 시 계획 밀기 | 겹치는 미완료 계획을 뒤로 밀기, 결과 안내 | 추가 | 0/2 |
| RQ-ST-001 | 통계 | 순공 통계 | 오늘 현황, 주간·월간·기간, 잔디 달력, 과목·시간대별 | 추가 | 0/4 |
| RQ-GR-001 | 성장 | 내공 보상 | 보상 판정, 재판정, 예상 수련 내공 | 심화 | 0/3 |
| RQ-GR-002 | 성장 | 경지·캐릭터 | 경지 상승, 캐릭터 상태, 오늘 얻은 내공 | 심화 | 1/3 |
| RQ-GR-003 | 성장 | 내공 내역 | 수련별 내공과 사유, 수련록 내공 표시 | 심화 | 0/2 |
| RQ-ST-002 | 랭킹 | 화산파 랭킹 | 화산파 안 개인 순위(누적·이번 주), 내 순위 카드, 매시 집계, 부정 의심 확인 (문파 대 문파 삭제) | 심화 | 0/4 |
| RQ-RM-001 | 합동 수련 | 방 찾기·입장 | 방 찾기·참여한 방 목록, 방 만들기(비밀번호·하루 목표·최대 30명), 입장 준비(닉네임 규칙·상태 메시지), 여러 방 동시 입장 | 심화 | 0/4 |
| RQ-RM-002 | 합동 수련 | 방장·방 운영 | 방 설정 변경, 방장 넘기기·미접속 위임, 나가기·그만두기·닫힘, 탈퇴 시 방 정리 (초대 코드 삭제) | 심화 | 0/5 |
| RQ-RM-003 | 합동 수련 | 방 기록 | 방 활동 목록과 로그 보관 | 심화 | 0/2 |
| RQ-RM-004 | 합동 수련 | 실시간 연결 | 수련방 자리 배치, 내 자리 설정, 앱 접속 상태, 수련 중 방 보기, 끊김·재접속 | 심화 | 0/4 |
| RQ-RM-005 | 합동 수련 | 공지와 답변 | 방 소개, 방장 공지, 멤버 답변 | 추가 기능 | 0/3 |
| RQ-GR-004 | 성장 | 무인 성장 | 경지 1~8 × 3단계, 외관 변화, 익힌 동작 재생, 다음 경지 실루엣 | 추가 기능 | 0/4 |
| RQ-GR-005 | 성장 | 영웅담 | 세로 스크롤 웹툰 영웅담 1·2화, 내공으로 다음 화 열기 (조건 미정) | 추가 기능 | 2/2 |
| RQ-GR-006 | 성장 | 절기 수련 이벤트 | 수련 현황 날짜·절기 표시, 절기 날 내공 1.5배, 24절기 공공데이터 | 추가 기능 | 0/3 |
| RQ-QT-001 | 퀘스트 | 일일·주간 퀘스트 | 일일 7개 중 4개, 주간 40개 중 15개, 진행도, 보상 받기 | 추가 기능 | 6/6 |
| RQ-AI-001 | 도우미 | 영물 길잡이 | 연무장 영물에게 질문, 말풍선 답변·바로가기, LLM 답변 생성 | 추가 기능 | 0/4 |
| RQ-AI-002 | 도우미 | 학습 에이전트 | 두루마리 질문, 주간 시간표, 주 단위 커리큘럼·학습자료, 수련 일정에 담기 | 추가 기능 | 0/7 |

- 제외 기능 (v1.1 결정): 수동 측정 모드, 계획 완료 처리, 알림, 태그, 관리자 기능, 방 채팅, 계정 연결 등 (공개 방 목록은 v1.2에서 다시 추가)
- 삭제 기능: 자리 이탈 기준·자동 재개·화면 표시 설정 (RQ-SE-002), v1.2에서 문파 대 문파 랭킹·코드 입장·초대 코드·방장 2분 위임

### 4.2 비기능 요구사항

| 번호 | 분류 | 요구사항명 | 요구사항 상세 |
| --- | --- | --- | --- |
| NF1 | 개인정보 | 카메라 영상 보호 | 카메라 화면은 판정 서버로 보내 분석한 뒤 바로 버리고 저장하지 않음, 서버에는 판정 결과만 저장 |
| NF2 | 정확성 | 순공 계산 | 이벤트 시각·순번 기준 계산, 자리 비움·일시정지·2분 넘는 연결 공백 제외, 계산 버전 저장 |
| NF3 | 신뢰성 | 멱등 처리 | 입관·이벤트·출관 요청을 다시 보내도 기록 1건, 보상 1건 |
| NF4 | 보안 | 인증·권한 | 로그인 필요 API 401, 남의 데이터 404, 추측 불가한 UUID |
| NF5 | 동시성 | 동시 수정 방지 | 수정 요청의 version 비교, 충돌 시 409 |
| NF6 | 가용성 | 다양한 기기 | PC 웹·모바일 웹 모두 지원, 휴대폰 카메라로도 측정 |
| NF7 | 데이터 보호 | 백업·복구 | 정기 백업, 운영·스테이징 분리, 재계산·정합성 점검 |
| NF8 | UX | 사용자 편의성 | 오류 코드별 안내 문구, 요청 중 버튼 비활성, 단축키(Space·Esc·F) |

---

## 5. 유스케이스 다이어그램

```mermaid
flowchart LR
    visitor([방문자])
    member([수련생<br/>로그인 회원])
    host([방장])
    oauth([소셜 로그인 제공자<br/>Google·카카오·네이버])
    batch([서버 정기 작업])

    subgraph SYS[LearningMate]
        direction TB
        subgraph AC[계정]
            uc1((소셜 로그인))
            uc2((약관 동의·재동의))
            uc3((무호·직업·문파 정하기))
            uc4((회원 탈퇴·계정 복구))
        end
        subgraph TR[수련]
            uc5((수련 준비·입관))
            uc6((AI 상태 측정))
            uc7((일시정지·재개))
            uc8((출관·결과 확인))
            uc9((수련 이어하기))
            uc10((타임랩스 촬영·재생))
        end
        subgraph PL[학습 관리]
            uc11((과목·시험 관리))
            uc12((계획·반복 계획 관리))
            uc13((수련록 조회·수정))
            uc14((순공 통계 보기))
        end
        subgraph GR[성장·그룹]
            uc15((내공·경지 확인))
            uc16((문파 랭킹 보기))
            uc17((수련방 만들기·입장))
            uc18((함께 수련·상태 공유))
            uc19((방장 위임·방 설정))
        end
        subgraph OP[운영]
            uc20((수련 자동 종료))
            uc21((보상 재판정))
            uc22((탈퇴 계정 정리))
        end
    end

    visitor --- uc1
    uc1 --- oauth
    member --- uc2 & uc3 & uc4
    member --- uc5 & uc7 & uc8 & uc9 & uc10
    uc5 -.include.-> uc6
    member --- uc11 & uc12 & uc13 & uc14
    member --- uc15 & uc16 & uc17 & uc18
    host --- uc19
    host -.extends.- member
    batch --- uc20 & uc21 & uc22
```

| 액터 | 설명 |
| --- | --- |
| 방문자 | 로그인 전 사용자. 소셜 로그인, 공개 약관 보기만 가능 |
| 수련생 | 로그인한 회원. 수련·계획·기록·통계·합동 수련 모두 사용 |
| 방장 | 수련방을 만든 수련생. 초대 코드 재발급, 방장 넘기기, 방 설정 변경 |
| 소셜 로그인 제공자 | Google·카카오·네이버 인증 (외부 시스템) |
| 서버 정기 작업 | 수련 자동 종료(매분), 보상 재판정, 탈퇴 30일 지난 계정 정리(매일 새벽) |

---

## 6. 화면 설계

- 화면 설계 파일: [Wireframe](Wireframe/index.html) (실행 화면 77장, [추가] 묶음 08~16은 추가 기능)

| 묶음 | 화면 (화면 ID) | 와이어프레임 |
| --- | --- | --- |
| 입구 | 화산 정문·로그인 (AC-100), 약관 동의 (AC-110), 무호·직업·문파 정하기 (AC-120), 계정 복구 (AC-130) | 01-입구와-연무장 |
| 연무장 | 연무장 메인 (YD-100) | 01-입구와-연무장 |
| 수련 | 수련 준비 (TR-100), 수련 중 (TR-110), 출관 확인 (TR-110-P01), 출관 결과 (TR-120), 수련 이어하기 (TR-130) | 02-폐관-수련, 03-운기-조식 |
| 일정·과목 | 수련 일정 (SC-100), 계획 편집 (SC-110), 과목 관리 (TX-100), 과목·시험 편집 (TX-110) | 04-수련-현황과-일정 |
| 기록 | 수련록 (RC-100), 기록 찾기 (RC-100-P01), 수련 상세 (RC-110), 수련록 수정 (RC-120) | 05-수련록과-기록-찾기 |
| 통계·성장 | 순공 통계 (ST-100), 내공 획득 내역 (ST-110) | 06-순공-통계 |
| 문파·설정 | 문파 방 목록·만들기·입장 준비·수련방·공지 (RM-100~150), 설정 (SE-100), 회원 탈퇴 (SE-110) | 15-문파-그룹-스터디, 07-설정 |
| 추가 기능 | 국가자격 시험일정 (TX-100-P01), 화산파 랭킹 (ST-120), 무인 성장·영웅담 (GR-100·110), 퀘스트 (QT-100), 영물 길잡이 (AI-100), 학습 에이전트 (AI-110) | 08~14, 16 |

---

## 7. 시스템 구성과 기술 스택

```mermaid
flowchart LR
    subgraph Browser[브라우저 · PC / 모바일 웹]
        vue[Vue 3 SPA]
        idb[(IndexedDB<br/>타임랩스)]
        vue --- idb
    end
    subgraph Server[Spring Boot]
        api[REST API<br/>계정·수련·계획·기록·통계]
        job[정기 작업<br/>자동 종료·재판정·계정 정리]
        sig[실시간 연결<br/>WebSocket 상태 공유]
    end
    ai[카메라 AI 판정 서버<br/>MediaPipe]
    db[(MySQL 8.4)]
    oauth[소셜 로그인<br/>Google·카카오·네이버]

    vue <-- "카메라 화면 / 판정 결과 (화면 저장 안 함)" --> ai
    vue -- "판정 결과·이벤트만" --> api
    api -- MyBatis --> db
    job --> db
    vue -- OAuth --> oauth
    vue <-- 참여자 상태 --> sig
```

| 구분 | 기술 | 비고 |
| --- | --- | --- |
| Front-End | Vue 3.5, Vite 8, Pinia, Vue Router, axios | PC·모바일 웹 |
| Back-End | Spring Boot 4.2, Java 21, MyBatis | Spring Session JDBC 로그인 유지(30일), SQL은 XML 매퍼에서 관리 |
| Database | MySQL 8.4 · InnoDB · Flyway | Docker Compose로 로컬 실행 |
| 카메라 AI | Python 판정 서버 (MediaPipe) | WebSocket으로 초당 최대 2장 분석, 화면은 저장하지 않음 |
| 실시간 | WebSocket | 합동 수련방 (3단계) |
| 협업 | Git (main·develop·작업 브랜치), Figma | [CONTRIBUTING.md](CONTRIBUTING.md) |

- 설계 문서: [ERD](docs/ERD/00-erd.html), [ERD 관계도](docs/ERD/00-erd-map.html)

### 백엔드 로컬 실행

JDK 21과 Docker를 준비한 후 저장소 루트에서 MySQL을 띄우고 백엔드를 실행합니다. 루트의 [.env.example](.env.example)을 `.env`로 복사해 값을 채우면 Docker Compose, Spring, Python 서비스가 같은 값을 읽습니다.

```powershell
$env:DB_PASSWORD = 'wuxiamate'
docker compose up -d --wait mysql
Set-Location backend
.\mvnw.cmd spring-boot:run
```

macOS·Linux에서는 저장소 루트에서 `export DB_PASSWORD=wuxiamate` 후 Compose 명령을 실행하고, `backend`에서 `./mvnw spring-boot:run`을 실행합니다. 서버가 시작될 때 Flyway가 빈 `wuxiamate` DB에 스키마를 만듭니다. 개발 DB는 `127.0.0.1:3306`에서 열리고 기본 사용자와 비밀번호는 모두 `wuxiamate`입니다. 비밀번호는 `DB_PASSWORD`에서 바꿀 수 있습니다. 호스트의 3306 포트를 이미 사용하고 있다면 Compose의 `MYSQL_PORT`와 백엔드의 `DB_URL` 또는 로컬 설정 파일의 JDBC URL에 같은 포트를 지정합니다. 예를 들어 `MYSQL_PORT=13306`이면 URL은 `jdbc:mysql://127.0.0.1:13306/wuxiamate`입니다. 실제 소셜 로그인을 사용하려면 [로컬 설정 예시](backend/src/main/resources/application-local.example.yml)를 같은 폴더의 `application-local.yml`로 복사하고 제공자 값을 채웁니다.

MySQL은 새 볼륨을 사용합니다. 이전 PostgreSQL 볼륨은 기존 데이터의 원본으로 보관하며, MySQL로 넘어갈 데이터는 별도로 이관해야 합니다.

### 개발 데이터 넣기

사용자 100명이 몇 주 동안 사용한 상태의 개발 데이터를 넣을 수 있습니다. 실행하면 Flyway 이력을 뺀 기존 데이터가 지워지므로 로컬 개발 DB에서만 실행합니다.

```powershell
docker compose cp docs/SQL/dev_seed_100.sql mysql:/tmp/dev_seed_100.sql
docker compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql --default-character-set=utf8mb4 -u"$MYSQL_USER" "$MYSQL_DATABASE" < /tmp/dev_seed_100.sql'
```

### AI 서비스 실행 (선택)

카메라 AI와 영물 길잡이는 저장소 루트에서 Docker로 실행합니다.

| 서비스 | 하는 일 | 실행 |
| --- | --- | --- |
| 수련 카메라 AI 판정 | 브라우저가 보낸 화면에서 재실, 휴대폰 사용, 집중 상태를 판정 | `docker compose up -d --build --wait camera-ai` |
| 소백 (영물 길잡이) | 연무장 영물 질문 답변 | `docker compose up -d --build --wait sobaek` ([안내](backend/sobaek/README.md)) |

개인 수련에서 카메라를 켜면 AI 판정이 함께 동작합니다. 판정 서버가 꺼져 있으면 AI 판정 없이 시간만 잽니다. 자세한 내용은 [수련 카메라 기능과 검증 범위](tools/phone-use/README.md)를 참고합니다.

### 자동 백업과 스테이징 분리

매일 백업, 매달 복원 확인, 스테이징 DB·계정 만들기는 [운영 DB 백업과 스테이징 분리](tools/db/README.md)를 참고합니다. 잔액과 원장 등은 [정합성 점검 SQL](docs/SQL/integrity_checks.sql), 부정 의심 수련은 [확인 SQL](docs/SQL/suspicious_sessions.sql)로 확인합니다.

### 로컬 DB 백업·복원

실행 중인 MySQL에서 InnoDB 데이터와 스키마를 한 덤프로 저장합니다. Flyway 마이그레이션과 백업은 서로 다른 시간에 실행합니다. 아래 명령은 저장소 루트에서 실행합니다.

```powershell
$backupDir = Join-Path $env:LOCALAPPDATA 'LearningMate\backups'
New-Item -ItemType Directory -Force $backupDir | Out-Null
$backup = Join-Path $backupDir "wuxiamate-$(Get-Date -Format 'yyyyMMdd-HHmmss').sql"
docker compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" exec mysqldump --user="$MYSQL_USER" --single-transaction --no-tablespaces --set-gtid-purged=OFF --hex-blob --result-file=/tmp/wuxiamate.sql "$MYSQL_DATABASE"'
docker compose cp mysql:/tmp/wuxiamate.sql "$backup"
```

백업은 빈 복원 전용 DB `wuxiamate_restore`에 넣고 확인합니다. 명령은 컨테이너에 설정된 로컬 관리자 계정을 사용합니다.

```powershell
docker compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exec mysql -u root -e "$1"' mysql "CREATE DATABASE wuxiamate_restore CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin"
docker compose cp "$backup" mysql:/tmp/wuxiamate-restore.sql
docker compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exec mysql -u root wuxiamate_restore -e "$1"' mysql "source /tmp/wuxiamate-restore.sql"
docker compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exec mysql -u root wuxiamate_restore -e "$1"' mysql "SELECT version, success FROM flyway_schema_history ORDER BY installed_rank"
```

덤프가 적용된 Flyway 버전 이력도 함께 복원됩니다. 이전 PostgreSQL의 로그인 세션은 이관 대상에서 제외하므로 MySQL 전환 후 다시 로그인합니다.

---

## 8. 개발 일정 (WBS·간트차트)

- 파일: [LearningMate_WBS_간트차트.xlsx](docs/WBS/LearningMate_WBS_간트차트.xlsx) — WBS, 간트차트, 요약, 설정, 사용 가이드 시트
- 목표: **12/10(목) 기획 산출물 제출**, **12/11(금) 기능명세서 남은 기능 95개 구현 완료**, **12/17(목) 추가 기능 구현 완료** (4단계, 일정 초안)
- 현재: 기능 117개(삭제 3 제외) 중 22개 구현 완료 (공통·계정·설정 중심)

| WBS | 작업 | 기간 | 산출물 |
| --- | --- | --- | --- |
| 1 | 기획 산출물 | 12/04 ~ 12/10 | 기능명세서 v1.1·v1.2, ERD v0.7, WBS·간트, README, 유스케이스, 화면 설계 v0.5, 추가 기능 제안서 |
| 2 | 1단계 — 공통 기반·개인 수련 (필수) | 12/08 ~ 12/11 | 계정 잔여, 연무장, 과목, 수련(입관·측정·출관), 수련록, 타임랩스, 운영 — 기능 49개 |
| 3 | 2단계 — 개인 학습 (추가) | 12/09 ~ 12/11 | 시험, 계획·반복 계획, 순공 통계 — 기능 21개 |
| 4 | 3단계 — 그룹·보상 (심화) | 12/10 ~ 12/11 | 성장(내공·경지), 화산파 랭킹, 합동 수련방 — 기능 25개 |
| 5 | 4단계 — 추가 기능 (피드백 반영) | 12/10 ~ 12/17 | 화면 8종 완료(12/10), 공공데이터·LLM·퀘스트·랭킹·문파 API — 기능 39개 |
| 6 | 검수·마감 | 12/11 | 통합 테스트, 기능명세서 v1.3(구현 완료 표시) |

```mermaid
gantt
    title LearningMate 일정 (2026-12)
    dateFormat YYYY-MM-DD
    axisFormat %m/%d
    excludes weekends

    section 기획 산출물
    기능명세서 v1.1        :done,    s1, 2026-12-04, 2026-12-08
    WBS·간트차트           :active,  s2, 2026-12-08, 1d
    기획서 README          :active,  s3, 2026-12-08, 2d
    유스케이스 다이어그램   :         s4, 2026-12-09, 1d
    화면 설계 정리          :         s5, 2026-12-09, 2d
    기획 산출물 제출        :milestone, m1, 2026-12-10, 0d
    추가 기능 제안·명세·ERD :done,    s6, 2026-12-10, 1d

    section 1단계 필수
    계정·연무장·과목        :         d1, 2026-12-08, 2d
    입관·수련 화면          :         d2, 2026-12-08, 2d
    측정·출관              :crit,    d3, 2026-12-09, 2d
    이어하기·수련록·타임랩스·운영 :   d4, 2026-12-10, 2d

    section 2단계 추가
    시험·계획 등록          :         e1, 2026-12-09, 2d
    반복 계획·일정·통계     :         e2, 2026-12-10, 2d

    section 3단계 심화
    성장·랭킹              :         f1, 2026-12-10, 2d
    합동 수련방            :crit,    f2, 2026-12-10, 2d

    section 4단계 추가 기능
    추가 기능 화면 8종      :done,    h1, 2026-12-10, 1d
    공공데이터·절기·성장 연결 :       h2, 2026-12-14, 1d
    LLM·랭킹·퀘스트 API    :crit,    h3, 2026-12-14, 3d
    문파 방·멤버·공지 API   :crit,    h4, 2026-12-14, 3d
    추가 기능 통합 테스트   :         h5, 2026-12-17, 1d
    추가 기능 구현 완료     :milestone, m3, 2026-12-17, 0d

    section 검수·마감
    통합 테스트·명세서 갱신 :         g1, 2026-12-11, 1d
    남은 기능 구현 완료     :milestone, m2, 2026-12-11, 0d
```

- 위험 요소: AI 측정(RQ-TR-002)과 합동 수련방 실시간 연결(RQ-RM-004)은 높은 위험 — 일정이 밀리면 3단계(심화)부터 범위 조정

---

## 9. 역할 분담

- 2인 팀, 도메인 단위 풀스택 분담 (화면·API·DB를 한 사람이 끝까지) — 초안, 팀 협의 후 확정

| 이름 | 역할 | 담당 영역 (남은 기능 수) |
| --- | --- | --- |
| 김정호 | 팀장 · 수련 세션 핵심 | 계정 잔여(재동의·탈퇴·계정 정리), 수련 입관·측정·이어하기·출관, 운영, 성장(내공·경지), 합동 수련방 입장·실시간 연결 — 43개 |
| 이상민 | 학습 관리 · 기록 | 연무장, 과목·시험, 수련 화면, 수련록, 타임랩스, 계획·반복 계획, 순공 통계, 문파 랭킹, 방장·초대·방 기록 — 52개 |
| 공동 | 기획·검수 | 기획 산출물(README·WBS·간트·유스케이스·화면 설계), 통합 테스트, 기능명세서 갱신 |

- 기능별 담당자는 WBS 담당자 칸과 기능명세서 비고 칸에 함께 기록

---

## 10. 산출물

| 번호 | 산출물 | 위치 | 상태 |
| --- | --- | --- | --- |
| 1 | README.md (기획서) | 이 문서 | 초안 |
| 2 | WBS | [LearningMate_WBS_간트차트.xlsx](docs/WBS/LearningMate_WBS_간트차트.xlsx) — WBS 시트 | 작성 |
| 3 | 간트 차트 | 같은 파일 — 간트차트 시트 | 작성 |
| 4 | 유스케이스 다이어그램 | [5장](#5-유스케이스-다이어그램) · [LearningMate_유스케이스.html](docs/SPEC/LearningMate_유스케이스.html) | 초안 |
| 5 | 화면 설계 파일 | [Wireframe](Wireframe/index.html) | 실행 화면 77장 |
| 참고 | 기능명세서 | [LearningMate_기능명세서.xlsx](docs/SPEC/LearningMate_기능명세서.xlsx) | v1.2 |
| 참고 | DB 스키마 (ERD) | [00-erd.html](docs/ERD/00-erd.html) · [00-erd-map.html](docs/ERD/00-erd-map.html) | |
| 참고 | 개발 데이터 | [dev_seed_100.sql](docs/SQL/dev_seed_100.sql) | 사용자 100명 |
