# develop 전용 개발 서버: 최신 develop을 받아 실행하고, 새로 병합되면 자동으로 다시 반영한다.
# - 내 작업 폴더와 별개인 learning-mate-dev 폴더에서만 받고 빌드한다. 브랜치는 만들지 않는다.
# - 빌드나 실행에 실패하면 이전 버전을 계속 쓴다.
# - 이 창을 닫으면 자동 반영만 멈추고 서버는 계속 켜져 있다. 서버까지 끄려면 devServer-stop.cmd를 쓴다.
# - 한글이 깨지지 않도록 이 파일은 UTF-8 BOM으로 저장한다.
param(
    [ValidateSet('start', 'stop')][string]$Action = 'start',
    [switch]$Once,        # 한 번만 확인하고 끝낸다
    [switch]$NoTailscale, # 이 PC에서만 연다
    [string]$Source,      # 받아 올 저장소. 비우면 이 저장소의 origin
    [int]$IntervalSeconds = 60
)
$repo = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$devHome = Join-Path (Split-Path -Parent $repo) 'learning-mate-dev'
$checkout = Join-Path $devHome 'repo'
$envFile = Join-Path $devHome '.env'
$currentFile = Join-Path $devHome 'current.env'
$nextFile = Join-Path $devHome 'next.env'
$logFile = Join-Path $devHome 'deploy.log'
$project = 'wuxiamate-dev'
$port = 8180
$httpsPort = 8443
$core = 'mysql', 'backend', 'camera-ai', 'web'
$helpers = 'sobaek', 'study-agent'

function Write-Log($Message, $Color = 'Gray') {
    $line = "$(Get-Date -Format 'MM-dd HH:mm:ss') $Message"
    Write-Host $line -ForegroundColor $Color
    if (Test-Path -LiteralPath $devHome) { Add-Content -LiteralPath $logFile -Value $line -Encoding UTF8 }
}

function Stop-Launch($Message) {
    Write-Log $Message 'Red'
    exit 1
}

function Find-Tailscale {
    $command = (Get-Command tailscale.exe -ErrorAction SilentlyContinue).Source
    if (!$command) { $command = Join-Path $env:ProgramFiles 'Tailscale\tailscale.exe' }
    if (Test-Path -LiteralPath $command) { return $command }
}

# 파일에서 값 하나를 읽는다. 없으면 빈 문자열
function Get-EnvValue($Path, $Name) {
    if (!(Test-Path -LiteralPath $Path)) { return '' }
    $line = Get-Content -LiteralPath $Path -Encoding UTF8 | Where-Object { $_ -match "^$Name=." } | Select-Object -First 1
    if ($line) { return $line.Split('=', 2)[1].Trim() }
    return ''
}

function New-Secret {
    $bytes = New-Object byte[] 32
    $random = [Security.Cryptography.RandomNumberGenerator]::Create()
    $random.GetBytes($bytes)
    $random.Dispose()
    return -join ($bytes | ForEach-Object { $_.ToString('x2') })
}

# 처음 한 번 개발 서버용 설정 파일을 만든다. 외부 서비스 키만 저장소의 .env에서 가져오고 비밀번호는 새로 만든다.
function New-EnvFile {
    $lines = @('# 개발 서버 설정. dev-server.ps1이 처음 실행될 때 만든다. Git에 올리지 않는다.')
    foreach ($name in 'DB_PASSWORD', 'MYSQL_ROOT_PASSWORD', 'SOBAEK_INTERNAL_TOKEN', 'STUDY_AGENT_INTERNAL_TOKEN') {
        $lines += "$name=$(New-Secret)"
    }
    foreach ($name in 'OPENAI_API_KEY', 'YOUTUBE_API_KEY', 'SERPAPI_API_KEY', 'DATA_GO_KR_SERVICE_KEY', 'VAPID_PUBLIC_KEY', 'VAPID_PRIVATE_KEY') {
        $lines += "$name=$(Get-EnvValue (Join-Path $repo '.env') $name)"
    }
    [IO.File]::WriteAllLines($envFile, $lines)
}

function Invoke-Compose($VersionFile, [string[]]$Arguments) {
    & docker.exe compose --project-name $project --env-file $envFile --env-file $VersionFile `
        --file (Join-Path $checkout 'tools\dev-server\compose.yml') @Arguments | Out-Host
    return $LASTEXITCODE -eq 0
}

function Invoke-Snapshot($VersionFile, $Mode) {
    return Invoke-Compose $VersionFile @('exec', '-T', 'mysql', 'bash', '/scripts/db-snapshot.sh', $Mode)
}

# 폴더 내용으로 이미지 이름표를 만든다. 바뀌지 않은 서버는 다시 빌드하거나 재시작하지 않는다.
function Get-Tag([string[]]$Paths) {
    $ids = $Paths | ForEach-Object { & git.exe -C $checkout rev-parse "HEAD:$_" }
    $sha = [Security.Cryptography.SHA256]::Create()
    $hash = $sha.ComputeHash([Text.Encoding]::ASCII.GetBytes($ids -join ' '))
    $sha.Dispose()
    return (-join ($hash | ForEach-Object { $_.ToString('x2') })).Substring(0, 12)
}

function Switch-Version($Commit) {
    & git.exe -C $checkout checkout --quiet --force --detach $Commit
    return $LASTEXITCODE -eq 0
}

function Write-VersionFile($Commit) {
    $server = 'tools/dev-server'
    [IO.File]::WriteAllLines($nextFile, @(
        "DEV_COMMIT=$Commit"
        "APP_VERSION=$($Commit.Substring(0, 7))"
        "BACKEND_TAG=$(Get-Tag 'backend/pom.xml', 'backend/src', "$server/backend.Dockerfile")"
        "CAMERA_TAG=$(Get-Tag 'tools/phone-use')"
        "SOBAEK_TAG=$(Get-Tag 'backend/sobaek')"
        "AGENT_TAG=$(Get-Tag 'backend/study-agent', "$server/study-agent.Dockerfile")"
        "DEV_PORT=$port"
        "APP_BASE_URL=$appUrl"
    ))
}

# 지금 버전과 직전 버전이 아닌 개발 서버 이미지만 지운다.
function Remove-OldImages($PreviousFile) {
    $keep = @($currentFile, $PreviousFile) | Where-Object { Test-Path -LiteralPath $_ } | ForEach-Object {
        foreach ($name in 'APP_VERSION', 'BACKEND_TAG', 'CAMERA_TAG', 'SOBAEK_TAG', 'AGENT_TAG') { Get-EnvValue $_ $name }
    }
    & docker.exe image ls --filter 'reference=wuxiamate-dev-*' --format '{{.Repository}}:{{.Tag}}' |
        Where-Object { $keep -notcontains $_.Split(':')[1] } |
        ForEach-Object { & docker.exe image rm $_ *> $null }
}

# 소백과 학습 에이전트는 없어도 나머지를 쓸 수 있어 실패해도 경고만 한다.
function Start-Services($VersionFile) {
    if (!(Invoke-Compose $VersionFile (@('up', '-d', '--no-build', '--wait', '--wait-timeout', '420') + $core))) { return $false }
    if (!(Invoke-Compose $VersionFile (@('up', '-d', '--no-build') + $helpers))) {
        Write-Log '소백이나 학습 에이전트를 켜지 못했습니다. 나머지 기능은 쓸 수 있습니다.' 'Yellow'
    }
    return $true
}

# 새 버전 반영
# 1. 이미지를 먼저 빌드한다. 실패하면 켜져 있는 서버를 건드리지 않는다.
# 2. 바뀐 서버만 새 이미지로 바꾸고 응답을 확인한다.
# 3. 응답이 없으면 직전 버전으로 되돌린다. 백엔드가 바뀌었으면 DB도 반영 직전 상태로 되돌린다.
function Update-Server($Commit) {
    $previous = Get-EnvValue $currentFile 'DEV_COMMIT'
    $short = $Commit.Substring(0, 7)
    Write-Log "$short 버전을 준비합니다." 'Cyan'
    if (!(Switch-Version $Commit)) { Write-Log "$short 버전을 받지 못했습니다." 'Red'; return $false }
    if (!(Test-Path -LiteralPath (Join-Path $checkout 'tools\dev-server\compose.yml'))) {
        Write-Log 'develop에 tools/dev-server가 없습니다. 개발 서버 설정을 먼저 develop에 병합해 주세요.' 'Red'
        return $false
    }
    Write-VersionFile $Commit

    if (!(Invoke-Compose $nextFile 'build')) {
        Write-Log "$short 빌드에 실패했습니다. 이전 버전을 계속 씁니다." 'Red'
        if ($previous) { [void](Switch-Version $previous) }
        return $false
    }
    # DB 변경이 도중에 실패하면 실패 기록이 남아 이전 백엔드도 켜지지 않으므로 미리 저장한다.
    $saved = $previous -and (Get-EnvValue $currentFile 'BACKEND_TAG') -ne (Get-EnvValue $nextFile 'BACKEND_TAG')
    if ($saved -and !((Invoke-Compose $nextFile 'up', '-d', '--wait', 'mysql') -and (Invoke-Snapshot $nextFile 'save'))) {
        Write-Log "DB를 저장하지 못해 $short 버전을 반영하지 않습니다." 'Red'
        [void](Switch-Version $previous)
        return $false
    }
    if (!(Start-Services $nextFile)) {
        Write-Log "$short 버전이 응답하지 않습니다. 백엔드 로그 끝부분입니다." 'Red'
        [void](Invoke-Compose $nextFile @('logs', '--tail', '40', 'backend'))
        if ($saved) {
            [void](Invoke-Compose $nextFile @('stop', 'backend'))
            if (!(Invoke-Snapshot $nextFile 'restore')) { Write-Log 'DB를 되돌리지 못했습니다. 저장본은 mysql 컨테이너의 /backup에 있습니다.' 'Red' }
        }
        if ($previous -and (Switch-Version $previous)) {
            if (Start-Services $currentFile) { Write-Log "이전 버전($($previous.Substring(0, 7)))으로 되돌렸습니다." 'Yellow' }
            else { Write-Log '이전 버전도 켜지지 않았습니다. docker logs로 원인을 확인해 주세요.' 'Red' }
        }
        return $false
    }

    $previousFile = Join-Path $devHome 'previous.env'
    if ($previous -and $previous -ne $Commit) { Copy-Item -LiteralPath $currentFile -Destination $previousFile -Force }
    Move-Item -LiteralPath $nextFile -Destination $currentFile -Force
    Remove-OldImages $previousFile
    Write-Log "$short 버전을 반영했습니다. $(& git.exe -C $checkout log -1 --format=%s)" 'Green'
    return $true
}

# git 로그의 한글이 깨지지 않게 한다.
[Console]::OutputEncoding = [Text.Encoding]::UTF8
if (!(Get-Command docker.exe -ErrorAction SilentlyContinue)) { Stop-Launch 'Docker Desktop이 없습니다. 설치한 뒤 다시 시도해 주세요.' }
& docker.exe info *> $null
if ($LASTEXITCODE -ne 0) { Stop-Launch 'Docker Desktop이 꺼져 있습니다. 실행한 뒤 다시 시도해 주세요.' }
$tailscale = Find-Tailscale

if ($Action -eq 'stop') {
    # 자동 반영 창이 서버를 다시 켜지 않도록 먼저 닫는다.
    Get-CimInstance Win32_Process -Filter "Name = 'powershell.exe'" |
        Where-Object { $_.ProcessId -ne $PID -and "$($_.CommandLine)" -like "*$PSCommandPath*" } |
        ForEach-Object { Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue }
    if ($tailscale -and !$NoTailscale) { & $tailscale serve --https=$httpsPort off *> $null }
    $running = & docker.exe ps --quiet --filter "label=com.docker.compose.project=$project"
    if ($running) { & docker.exe stop $running | Out-Null }
    Write-Log '개발 서버를 껐습니다. DB 데이터는 남아 있습니다.' 'Green'
    exit 0
}

# 창 두 개가 동시에 반영하지 않게 한다.
$mutex = New-Object Threading.Mutex($false, 'Local\wuxiamate-dev-server')
try { $owned = $mutex.WaitOne(0) } catch [Threading.AbandonedMutexException] { $owned = $true }
if (!$owned) { Stop-Launch '개발 서버 창이 이미 열려 있습니다.' }

New-Item -ItemType Directory -Force $devHome | Out-Null
if (!(Test-Path -LiteralPath $envFile)) { New-EnvFile }
if (!$Source) { $Source = & git.exe -C $repo remote get-url origin }
if (!(Test-Path -LiteralPath (Join-Path $checkout '.git'))) {
    Write-Log 'develop 전용 폴더를 만듭니다.' 'Cyan'
    # 줄바꿈을 바꾸지 않아야 GitHub와 똑같은 파일로 빌드한다.
    & git.exe clone --quiet --no-checkout --config core.autocrlf=false --config core.longpaths=true $Source $checkout
    if ($LASTEXITCODE -ne 0) { Stop-Launch '저장소를 받지 못했습니다. 인터넷 연결을 확인해 주세요.' }
}
& git.exe -C $checkout remote set-url origin $Source

$appUrl = "http://localhost:$port"
if (!$NoTailscale) {
    $status = if ($tailscale) { & $tailscale status --json | Out-String | ConvertFrom-Json }
    if ($status.BackendState -eq 'Running' -and $status.CertDomains) {
        # 같은 Tailscale 네트워크에서만 열린다. 테스트 계정은 비밀번호가 없으므로 공개 주소(Funnel)로 바꾸지 않는다.
        & $tailscale serve --bg --https=$httpsPort "http://127.0.0.1:$port" | Out-Null
        if ($LASTEXITCODE -eq 0) { $appUrl = "https://$($status.Self.DNSName.TrimEnd('.')):$httpsPort" }
    }
    if ($appUrl -like 'http:*') { Write-Log 'Tailscale이 연결되지 않아 이 PC에서만 열 수 있습니다.' 'Yellow' }
}

$failed = ''
$started = $false
$offline = $false
while ($true) {
    & git.exe -C $checkout fetch --quiet --prune origin develop
    if ($LASTEXITCODE -ne 0) {
        if (!$offline) { Write-Log 'GitHub에 연결하지 못했습니다. 계속 다시 시도합니다.' 'Yellow' }
        $offline = $true
    } else {
        $offline = $false
    }
    $latest = & git.exe -C $checkout rev-parse --verify --quiet FETCH_HEAD
    $current = Get-EnvValue $currentFile 'DEV_COMMIT'
    $ok = $true
    if (!$offline -and $latest -and $latest -ne $current -and $latest -ne $failed) {
        $ok = Update-Server $latest
        if ($ok) { $started = $true } else { $failed = $latest }
    }
    # 껐다가 다시 켠 경우: 새 버전이 없거나 실패했으면 쓰던 버전을 켠다.
    if (!$started -and ($current = Get-EnvValue $currentFile 'DEV_COMMIT')) {
        if (Switch-Version $current) { $started = Start-Services $currentFile }
    }
    if ($started -and !$announced) {
        $announced = $true
        Write-Log "주소: $appUrl" 'Green'
        Write-Host '이 창을 닫으면 자동 반영만 멈춥니다. 서버까지 끄려면 devServer-stop.cmd를 실행하세요.'
    }
    if ($Once) { if ($ok -and $started) { exit 0 } else { exit 1 } }
    Start-Sleep -Seconds $IntervalSeconds
}
