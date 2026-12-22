# 새 Windows PC에서 통합 테스트 실행하기

[start-local-test.cmd](../start-local-test.cmd)는 MySQL, Spring, Vue, LiveKit, Redis, Egress와 카메라·소백 Python 워커를 한 PC에서 시작합니다. 저장소 루트에서 실행하는 절차입니다.

## 첫 실행 준비

1. Docker Compose가 포함된 Docker Desktop, JDK 21과 `JAVA_HOME`, Node.js 22.18 이상인 22.x 또는 24.12 이상, Python 3.12를 준비합니다. Docker Desktop을 시작합니다.
2. [프로젝트 빠른 시작](../README.md#저장소-구성과-빠른-시작)을 참고해 루트 `.env`와 백엔드 `application-local.yml`을 구성합니다. 기존 설정 파일이 있으면 기존 값을 유지합니다. 이 배치는 소백도 시작하므로 `.env` 또는 PowerShell 환경 변수에 `GMS_API_KEY`가 필요합니다. LiveKit과 분석 워커에 필요한 로컬 인증값은 직접 지정하지 않으면 실행기가 생성합니다.
3. 아래 명령으로 두 Python 가상환경과 의존성을 준비합니다. Python과 모델을 처음 준비할 때는 패키지 및 모델 다운로드가 필요합니다. 이전 PC의 가상환경 경로가 배치에 기본값으로 들어 있으므로 새 PC에서는 두 `python.exe` 경로를 지정합니다.

```powershell
py -3.12 -m venv tools/phone-use/.env.venv
py -3.12 -m venv backend/sobaek/.env.venv
$env:LEARNINGMATE_ROOM_PYTHON = Join-Path (Get-Location) 'tools\phone-use\.env.venv\Scripts\python.exe'
$env:LEARNINGMATE_SOBAEK_PYTHON = Join-Path (Get-Location) 'backend\sobaek\.env.venv\Scripts\python.exe'
& $env:LEARNINGMATE_ROOM_PYTHON -m pip install -r tools/phone-use/room-requirements.txt
& $env:LEARNINGMATE_SOBAEK_PYTHON -m pip install -r backend/sobaek/requirements.txt
```

## 같은 PowerShell에서 실행

새 PC에서 프로젝트 MySQL 컨테이너를 쓸 때는 `MYSQL_PORT`를 PowerShell에도 지정합니다. 아래는 `.env.example`의 `13306`을 사용하는 예입니다.

```powershell
$env:MYSQL_PORT = '13306'
.\start-local-test.cmd
```

`Ready: http://localhost:5173`이 뜨면 개발용 계정 A로 입장해서 개인 수련 카메라를 확인할 수 있습니다. `Ready`는 API 응답과 서비스 포트 준비를 확인한 결과입니다. 합동 수련방 카메라 화면의 현재 상태는 [수련 카메라 기능과 검증 범위](../tools/phone-use/README.md)를 참고합니다. 배치 창에서 Enter를 누르면 해당 배치가 시작한 앱 프로세스가 종료되고 Docker 서비스는 계속 실행됩니다.

## 알려진 실행 문제

| 증상 | 원인과 확인 방법 |
| --- | --- |
| 새 PC에서 `Python environment missing`으로 종료 | 두 가상환경의 `python.exe` 경로와 패키지 설치를 확인합니다. 현재 배치에는 새 PC용 Python 의존성 설치 단계가 없습니다. |
| GMS 키를 요구하며 종료 | 카메라와 함께 소백을 시작합니다. 현재 배치에는 소백을 건너뛰는 옵션이 없습니다. |
| MySQL 컨테이너가 실행 중인데 대기하다 종료 | Docker Compose는 루트 `.env`에서 포트를 읽습니다. 배치는 PowerShell에 `MYSQL_PORT`가 없으면 `3306`을 검사합니다. `.env`가 `13306`이면 PowerShell에도 같은 값을 지정합니다. 비밀번호를 바꿨다면 실제 DB와 Spring 설정의 값도 일치해야 합니다. |
| 모델을 준비하는 중 `Room worker` 또는 `Sobaek worker` 오류 | `.env.local-run/room-worker.error.log`와 `.env.local-run/sobaek-worker.error.log`를 확인합니다. 초기 다운로드나 모델 로딩이 대기 시간인 카메라 워커 90초 또는 소백 300초를 넘으면 배치가 종료됩니다. |
| 휴대폰에서 웹앱이나 LiveKit에 접속할 수 없음 | 현재 배치는 Vue와 LiveKit을 PC의 루프백 주소에 바인딩합니다. 휴대폰 촬영에는 휴대폰에서 접근할 수 있는 신뢰된 HTTPS와 LiveKit WSS 주소, 영상 연결용 네트워크 설정이 필요합니다. |
