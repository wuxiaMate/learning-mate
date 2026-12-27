# LearningMate 전체 실행: MySQL, 소백 챗봇, 카메라 AI, 학습 에이전트, 백엔드, 프론트
# - 서버는 모두 이 창에서 실행하고 로그는 logs 폴더에 저장한다. 창을 닫으면 함께 꺼진다.
# - 이미 실행 중인 것은 그대로 두므로 여러 번 실행해도 된다.
# - 한글이 깨지지 않도록 이 파일은 UTF-8 BOM으로 저장한다.
$repo = Split-Path -Parent $PSScriptRoot
$backend = Join-Path $repo 'backend'
$frontend = Join-Path $repo 'frontend'
$vite = Join-Path $frontend 'node_modules\.bin\vite.cmd'
$backendUrl = 'http://localhost:8080/api/terms'
$frontendUrl = 'http://localhost:5173'
$logs = Join-Path $repo 'logs'

function Stop-Launch($Message) {
    Write-Host "`n$Message" -ForegroundColor Red
    exit 1
}

function Test-Url($Url) {
    & curl.exe -s -f -o NUL --max-time 3 $Url
    return $LASTEXITCODE -eq 0
}

# 새 창 없이 서버를 실행하고 출력은 logs 폴더에 저장한다. 키 입력은 서버로 넘기지 않는다.
function Start-Server($Log, $Command, $Directory) {
    $path = Join-Path $logs "$Log.log"
    Start-Process cmd.exe -NoNewWindow -PassThru -WorkingDirectory $Directory -ArgumentList "/d /s /c `"$Command < NUL > `"$path`" 2>&1`""
}

# 응답을 최대 5분 기다린다. 서버가 먼저 꺼지거나 시간이 지나면 로그 끝부분을 보여주고 중단한다.
function Wait-Url($Name, $Url, $Log, $Server) {
    $timer = [Diagnostics.Stopwatch]::StartNew()
    while ($timer.Elapsed.TotalMinutes -lt 5) {
        if (Test-Url $Url) { Write-Host "  $Name 준비 완료"; return }
        if ($Server -and $Server.HasExited) { break }
        Start-Sleep -Seconds 2
    }
    if ($Server) { Get-Content -LiteralPath (Join-Path $logs "$Log.log") -Encoding UTF8 -Tail 25 -ErrorAction SilentlyContinue | Out-Host }
    Stop-Launch "$Name 응답이 없습니다. 전체 로그: logs\$Log.log"
}

# JAVA_HOME, 설치된 JDK, STS에 들어 있는 Java 순서로 21 이상을 찾는다.
function Find-Java {
    $vendors = 'Java', 'Zulu', 'Eclipse Adoptium', 'Microsoft', 'Amazon Corretto', 'BellSoft'
    $candidates = @($env:JAVA_HOME) +
        @($vendors | ForEach-Object { Get-ChildItem (Join-Path $env:ProgramFiles "$_\*") -Directory -ErrorAction SilentlyContinue | ForEach-Object FullName }) +
        @(Get-ChildItem "$env:SystemDrive\ssafy\sts-*\plugins\org.eclipse.justj*\jre" -Directory -ErrorAction SilentlyContinue | ForEach-Object FullName)
    foreach ($path in $candidates) {
        if (!$path -or !(Test-Path -LiteralPath "$path\bin\javac.exe") -or !(Test-Path -LiteralPath "$path\release")) { continue }
        if ((Get-Content -LiteralPath "$path\release" -Raw) -match 'JAVA_VERSION="(\d+)' -and [int]$Matches[1] -ge 21) { return $path }
    }
}

# 백엔드와 학습 에이전트는 .env를 직접 읽지 않아 필요한 값만 골라 넘긴다.
function Get-EnvValue($Name) {
    $line = Get-Content -Encoding UTF8 (Join-Path $repo '.env') | Where-Object { $_ -match "^$Name=." } | Select-Object -First 1
    if ($line) { return $line.Split('=', 2)[1].Trim() }
}

Set-Location -LiteralPath $repo
New-Item -ItemType Directory -Force $logs | Out-Null

Write-Host "`n[1/5] 준비 상태 확인" -ForegroundColor Cyan
if (!(Test-Path '.env')) { Stop-Launch '.env 파일이 없습니다. 저장소 root 경로에 넣어 주세요.' }
if (!(Test-Path 'backend\src\main\resources\application-local.yml')) {
    Stop-Launch 'application-local.yml 파일이 없습니다. backend\src\main\resources 에 넣어 주세요.'
}
if (!(Get-Command npm.cmd -ErrorAction SilentlyContinue)) { Stop-Launch 'Node.js가 없습니다. 22.18 이상(22.x) 또는 24.12 이상을 설치해 주세요.' }
if (!(Get-Command docker.exe -ErrorAction SilentlyContinue)) { Stop-Launch 'Docker Desktop이 없습니다. 설치한 뒤 다시 시도해 주세요.' }
& docker.exe info *> $null
if ($LASTEXITCODE -ne 0) { Stop-Launch 'Docker Desktop이 꺼져 있습니다. 실행한 뒤 다시 시도해 주세요.' }

if (!(Get-EnvValue 'OPENAI_API_KEY')) {
    Write-Host '  .env에 OPENAI_API_KEY가 없어 소백 답변과 학습 자료 만들기를 쓸 수 없습니다. 나머지 기능은 실행합니다.' -ForegroundColor Yellow
}

Write-Host "`n[2/5] MySQL 시작" -ForegroundColor Cyan
& docker.exe compose up -d --wait mysql
if ($LASTEXITCODE -ne 0) { Stop-Launch 'MySQL을 시작하지 못했습니다. 위 메시지를 확인해 주세요.' }

Write-Host "`n[3/5] 소백 챗봇과 카메라 AI 시작 (처음에는 몇 분 걸립니다)" -ForegroundColor Cyan
# 빌드할 때마다 붙는 부가 정보를 끈다. 켜 두면 바뀐 것이 없어도 컨테이너를 매번 새로 만든다.
$env:BUILDX_NO_DEFAULT_ATTESTATIONS = '1'
& docker.exe compose up -d --build sobaek camera-ai
if ($LASTEXITCODE -ne 0) { Stop-Launch '소백 챗봇이나 카메라 AI를 시작하지 못했습니다. 위 메시지를 확인해 주세요.' }

Write-Host "`n[4/5] 학습 에이전트, 백엔드, 프론트 시작" -ForegroundColor Cyan
# 문제지 PDF와 추가 학습 자료를 만드는 서버. 없어도 나머지 기능은 쓸 수 있어 경고만 한다.
$env:STUDY_AGENT_INTERNAL_TOKEN = Get-EnvValue 'STUDY_AGENT_INTERNAL_TOKEN'
if (Get-NetTCPConnection -LocalPort 8097 -State Listen -ErrorAction SilentlyContinue) {
    Write-Host '  학습 에이전트가 이미 실행 중입니다.'
} elseif (!(Get-Command python.exe -ErrorAction SilentlyContinue)) {
    Write-Host '  Python이 없어 학습 에이전트를 건너뜁니다. 문제지 PDF와 추가 학습 자료를 만들 수 없습니다.' -ForegroundColor Yellow
} elseif ("$env:STUDY_AGENT_INTERNAL_TOKEN".Length -lt 32) {
    Write-Host '  .env에 STUDY_AGENT_INTERNAL_TOKEN(32자 이상)이 없어 학습 에이전트를 건너뜁니다. 문제지 PDF와 추가 학습 자료를 만들 수 없습니다.' -ForegroundColor Yellow
} else {
    Write-Host '  학습 에이전트를 실행합니다.'
    # 유튜브 키가 없으면 강의 검색만, SerpApi 키가 없으면 공부법 조사만 꺼진다.
    $agentKeys = 'OPENAI_API_KEY', 'YOUTUBE_API_KEY', 'SERPAPI_API_KEY'
    foreach ($key in $agentKeys) { Set-Item "Env:$key" "$(Get-EnvValue $key)" }
    # 로그의 한글이 깨지지 않고 바로 저장되게 한다.
    $env:PYTHONIOENCODING = 'utf-8'
    $env:PYTHONUNBUFFERED = '1'
    Start-Server 'study-agent' 'python backend\study-agent\server.py' $repo | Out-Null
    # 다른 서버에는 이 키들을 넘기지 않는다.
    foreach ($key in $agentKeys + 'PYTHONIOENCODING', 'PYTHONUNBUFFERED') { Remove-Item "Env:$key" -ErrorAction SilentlyContinue }
}
if (Test-Url $backendUrl) {
    Write-Host '  백엔드가 이미 실행 중입니다.'
} elseif ($java = Find-Java) {
    Write-Host '  백엔드를 실행합니다.'
    $env:JAVA_HOME = $java
    # 공공데이터 키는 시험 일정과 24절기에 쓴다.
    $env:DATA_GO_KR_SERVICE_KEY = Get-EnvValue 'DATA_GO_KR_SERVICE_KEY'
    # 지운 매퍼가 이전 빌드 결과에 남으면 백엔드가 켜지지 않아 매번 새로 복사하게 한다.
    Remove-Item -LiteralPath (Join-Path $backend 'target\classes\mapper') -Recurse -Force -ErrorAction SilentlyContinue
    # 테스트 컴파일을 건너뛴다. 로컬 테스트 코드가 깨져 있어도 백엔드는 실행되게 한다.
    $backendServer = Start-Server 'backend' '.\mvnw.cmd spring-boot:run -Dmaven.test.skip=true' $backend
} else {
    Write-Host '  Java 21 이상을 찾지 못했습니다. STS에서 BackendApplication을 실행해 주세요. 켜질 때까지 기다립니다.' -ForegroundColor Yellow
}
if (Test-Url $frontendUrl) {
    Write-Host '  프론트가 이미 실행 중입니다.'
} else {
    if (!(Test-Path -LiteralPath $vite)) {
        Write-Host '  프론트 패키지를 설치합니다.'
        Push-Location $frontend
        & npm.cmd ci
        Pop-Location
        if (!(Test-Path -LiteralPath $vite)) { Stop-Launch 'npm ci가 실패했습니다. 위 메시지를 확인해 주세요.' }
    }
    Write-Host '  프론트를 실행합니다.'
    $frontendServer = Start-Server 'frontend' 'npm run dev' $frontend
}

Write-Host "`n[5/5] 준비될 때까지 기다리는 중" -ForegroundColor Cyan
Wait-Url '백엔드' $backendUrl 'backend' $backendServer
Wait-Url '프론트' $frontendUrl 'frontend' $frontendServer
& docker.exe compose up -d --wait sobaek camera-ai
if ($LASTEXITCODE -ne 0) { Stop-Launch '소백 챗봇이나 카메라 AI가 준비되지 않았습니다. 확인: docker compose logs sobaek camera-ai' }

Write-Host "`n모두 준비됐습니다. $frontendUrl 에서 테스트 계정 A로 입장하세요." -ForegroundColor Green
Write-Host '서버 로그: logs 폴더의 backend.log, frontend.log, study-agent.log'
Start-Process $frontendUrl
