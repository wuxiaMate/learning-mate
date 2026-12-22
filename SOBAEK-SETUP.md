# 새 PC에서 소백 실행하기

Windows PowerShell에서 연무장을 열고 소백에게 질문하기까지의 절차입니다. MySQL, 소백 Python 워커, Spring, Vue를 모두 같은 PC에서 실행합니다. 합동 수련방의 영상 분석과 녹화 설정은 소백 테스트에 필요하지 않습니다.

## 1. 준비물

- JDK 21과 `JAVA_HOME`
- Node.js 22.18 이상인 22.x 또는 24.12 이상
- Python 3.12
- Docker Desktop과 Docker Compose
- 발급받은 SSAFY GMS API 키

새 PC에서 필요한 브랜치를 체크아웃한 뒤 저장소 루트에서 시작합니다. 처음 실행할 때는 Maven, npm, Python 패키지와 Qwen 모델을 내려받을 수 있도록 네트워크 연결이 필요합니다.

## 2. 로컬 설정 파일 만들기

아래 절차처럼 Spring과 Python 워커를 각 창에서 직접 실행할 때는 `.env`에 내부 토큰을 설정합니다. 기존 PC에서 [배치 파일](start-local-test.cmd)로 실행하면 배치가 내부 토큰을 매번 생성해 Spring과 워커에 함께 넘기므로 `.env`에 토큰을 추가할 필요가 없습니다. GMS 키는 배치 실행에도 필요합니다.

기존 설정이 있으면 복사 명령을 건너뛰고 필요한 값만 확인합니다.

```powershell
if (!(Test-Path -LiteralPath .env)) {
    Copy-Item .env.example .env
}
if (!(Test-Path -LiteralPath backend/src/main/resources/application-local.yml)) {
    Copy-Item backend/src/main/resources/application-local.example.yml backend/src/main/resources/application-local.yml
}
```

루트 `.env`의 `GMS_API_KEY` 항목에 발급받은 GMS 키를 넣습니다.

`MYSQL_PORT`에는 비어 있는 포트를 지정합니다. 예시 파일의 기본값은 `13306`입니다. `DB_PASSWORD`는 새 MySQL과 Spring이 공통으로 읽습니다. `.env`와 `application-local.yml`은 Git에서 제외됩니다.

## 3. MySQL 시작하기

Docker Desktop을 켠 뒤 저장소 루트에서 실행합니다.

```powershell
docker compose up -d --wait mysql
docker compose ps mysql
```

MySQL 상태가 `healthy`로 표시되면 다음 단계로 넘어갑니다. Spring이 처음 실행될 때 Flyway가 데이터베이스 스키마를 적용합니다.

## 4. 소백 Python 워커 실행하기

이 단계는 배치를 사용하지 않고 워커를 직접 실행할 때 적용합니다. PowerShell에서 `[guid]::NewGuid().ToString('N')`을 실행해 만든 값을 루트 `.env`의 `SOBAEK_INTERNAL_TOKEN` 항목에 넣습니다. 키와 토큰 값은 따옴표나 인라인 주석 없이 입력합니다.

저장소 루트에서 가상 환경을 만들고 패키지를 설치합니다. 가상 환경은 최초 한 번만 만들면 됩니다.

```powershell
py -3.12 -m venv backend/sobaek/.env.venv
& .\backend\sobaek\.env.venv\Scripts\python.exe -m pip install -r backend/sobaek/requirements.txt
```

같은 PowerShell 창에서 루트 `.env`의 두 값을 워커 프로세스에 전달해 실행합니다. Python 워커는 환경 변수를 읽으므로 아래 값을 불러오는 단계도 함께 실행합니다.

```powershell
foreach ($line in Get-Content -LiteralPath .env -Encoding UTF8) {
    if ($line -cmatch '^\s*(GMS_API_KEY|SOBAEK_INTERNAL_TOKEN)\s*=\s*(.+?)\s*$') {
        [Environment]::SetEnvironmentVariable($Matches[1], $Matches[2].Trim(), 'Process')
    }
}
$env:SOBAEK_BIND_HOST = '127.0.0.1'
$env:SOBAEK_PORT = '8096'
& .\backend\sobaek\.env.venv\Scripts\python.exe backend/sobaek/server.py
```

`소백 검색 서비스 준비 완료 (127.0.0.1:8096)`가 출력되면 이 창을 열어 둡니다. 첫 실행에는 Hugging Face에서 Qwen 모델을 내려받으므로 오래 걸릴 수 있습니다. 워커는 PyTorch에서 CUDA가 사용 가능하면 GPU를 사용하고, 그 외에는 CPU를 사용합니다.

## 5. Spring 실행하기

새 PowerShell 창을 열고 저장소 루트에서 실행합니다. Spring은 앞서 복사한 `application-local.yml`을 통해 루트 `.env`를 읽습니다.

```powershell
Set-Location backend
$env:SPRING_PROFILES_ACTIVE = 'local'
.\mvnw.cmd spring-boot:run
```

`Started BackendApplication`이 표시되면 [약관 API](http://localhost:8080/api/terms)를 열어 응답을 확인합니다. Spring이 소백에 접속하는 기본 주소는 `http://127.0.0.1:8096`입니다.

## 6. 프런트엔드 실행 및 테스트

새 PowerShell 창을 열고 저장소 루트에서 실행합니다.

```powershell
Set-Location frontend
npm.cmd ci
npm.cmd run dev
```

1. [LearningMate](http://localhost:5173)를 열고 로그인 화면에서 **테스트 계정 A**로 입장합니다.
2. 연무장에서 소백을 누르고 **이번 주 시간표 어디서 봐?**라고 질문합니다.
3. 답변과 **수련 일정 열기** 버튼이 표시되는지 확인합니다. 버튼을 눌러 수련 일정 화면이 열리는지 봅니다.

## 문제가 생기면

| 증상 | 확인할 곳 |
| --- | --- |
| Spring이 MySQL에 연결하지 못함 | `docker compose ps mysql`에서 컨테이너 상태를 확인합니다. `.env`의 `MYSQL_PORT`와 `DB_PASSWORD`가 실행 중인 DB와 일치해야 합니다. 기존 DB 볼륨은 최초 생성 때 설정한 비밀번호를 사용합니다. |
| 소백 워커가 준비 완료 메시지를 출력하지 않음 | 워커를 띄운 창에서 키·토큰 누락, Python 패키지 설치 오류, Hugging Face 모델 다운로드 오류를 확인합니다. |
| 소백이 답변할 수 없다는 안내가 뜸 | 워커가 `127.0.0.1:8096`에서 실행 중인지, Spring과 워커가 같은 `SOBAEK_INTERNAL_TOKEN`을 쓰는지 확인합니다. 설정을 수정했다면 두 프로세스를 다시 시작합니다. |
| 테스트 계정이 보이지 않거나 로그인이 실패함 | `npm.cmd run dev`로 프런트엔드를 실행했는지, Spring에 `local` 프로필이 적용됐는지 확인합니다. Spring을 다른 포트에서 실행했다면 프런트엔드 실행 전에 `LEARNINGMATE_BACKEND` 환경 변수에 해당 주소를 지정합니다. |

테스트를 마치면 각 실행 창에서 `Ctrl+C`를 누릅니다. MySQL을 중지할 때는 저장소 루트에서 `docker compose stop mysql`을 실행합니다.
