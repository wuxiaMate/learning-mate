# LearningMate 통합 실행: 켜져 있던 것 종료 → 전체 실행 → 폰 주소 열기
# - 다시 실행하면 재시작: 소백 챗봇과 카메라 AI는 다시 시작, MySQL은 그대로 유지
# - 창 하나에서 실행, 창을 닫으면 서버와 Docker 컨테이너까지 모두 종료
# - 한글이 깨지지 않도록 UTF-8 BOM으로 저장
param([int]$StopAfter)
$repo = Split-Path -Parent $PSScriptRoot
$ports = 5173, 8080, 8097, 4173
$launchers = 'hawsanMate.cmd', 'tools\restart-all.ps1', 'tools\start-all.ps1', 'tools\phone-tunnel.ps1' | ForEach-Object { Join-Path $repo $_ }

function Stop-Launch($Message) {
    Write-Host "`n$Message" -ForegroundColor Red
    exit 1
}

function Test-Contains($Text, $Part) {
    return "$Text".IndexOf($Part, [StringComparison]::OrdinalIgnoreCase) -ge 0
}

# 지금 실행 중인 창과 그 부모 프로세스 번호: 자기 자신을 종료하지 않기 위한 제외 목록
function Get-SelfIds($Processes) {
    $ids = @()
    $id = $PID
    while ($id -and $ids -notcontains $id) {
        $ids += $id
        $id = ($Processes | Where-Object ProcessId -eq $id).ParentProcessId
    }
    return $ids
}

# 이 저장소의 프론트, 폰용 화면, 백엔드, 학습 에이전트 여부
function Test-Server($Process) {
    $line = $Process.CommandLine
    return (Test-Contains $line (Join-Path $repo 'frontend\node_modules')) -or
        (Test-Contains $line 'com.wuxiamate.BackendApplication') -or
        (Test-Contains $line 'backend\study-agent\server.py')
}

# 서버를 실행한 cmd 여부: 로그 경로로 구분, 뒤 조건은 서버마다 창을 열던 이전 방식
function Test-ServerShell($Process) {
    return $Process.Name -eq 'cmd.exe' -and ((Test-Contains $Process.CommandLine (Join-Path $repo 'logs\')) -or
        $Process.CommandLine -match '/k title LearningMate (Study Agent|Backend|Frontend) &')
}

# 이전에 연 실행 창과 종료 감시 여부
function Test-Launcher($Process) {
    return $Process.Name -in 'cmd.exe', 'powershell.exe' -and
        [bool]($launchers | Where-Object { Test-Contains $Process.CommandLine $_ })
}

function Get-Listeners {
    return @(Get-NetTCPConnection -State Listen -ErrorAction SilentlyContinue | Where-Object LocalPort -in $ports)
}

# 하위 프로세스까지 종료
function Stop-Tree($Processes) {
    foreach ($process in $Processes) { & taskkill.exe /PID $process.ProcessId /T /F *> $null }
}

# 켜져 있던 것 종료
# 1. 다른 프로그램이 포트를 쓰면 아무것도 끄지 않고 중단
# 2. 종료 감시를 먼저 종료: 새로 켜는 서버를 끄지 못하게 함
# 3. 이전 실행 창과 서버 종료
# 4. 포트가 비워질 때까지 최대 20초 대기, 남아 있으면 중단
function Stop-Previous {
    $processes = @(Get-CimInstance Win32_Process)
    $self = Get-SelfIds $processes
    $servers = @()
    foreach ($listener in Get-Listeners) {
        $process = $processes | Where-Object ProcessId -eq $listener.OwningProcess
        if (!(Test-Server $process)) {
            Stop-Launch "$($listener.LocalPort) 포트를 다른 프로그램($($process.Name), PID $($listener.OwningProcess))이 쓰고 있습니다. 그 프로그램을 끈 뒤 다시 실행해 주세요."
        }
        $servers += $process
    }
    $targets = @(@($processes | Where-Object { (Test-Launcher $_) -or (Test-ServerShell $_) }) + $servers |
        Where-Object { $self -notcontains $_.ProcessId } | Sort-Object ProcessId -Unique)
    if (!$targets) { Write-Host '  켜져 있는 것이 없습니다.'; return }
    Stop-Tree ($targets | Sort-Object { $_.CommandLine -notmatch '-StopAfter \d+' })

    $timer = [Diagnostics.Stopwatch]::StartNew()
    while ($left = Get-Listeners) {
        if ($timer.Elapsed.TotalSeconds -gt 20) {
            Stop-Launch "$(($left.LocalPort | Sort-Object -Unique) -join ', ') 포트를 비우지 못했습니다. 열려 있는 LearningMate 창을 닫고 다시 실행해 주세요."
        }
        Start-Sleep -Milliseconds 500
    }
    Write-Host '  이전 실행을 종료했습니다.'
}

# 종료 감시: 실행 창이 닫힌 뒤 남은 것 정리
# 1. 실행 창이 끝날 때까지 대기
# 2. 창과 함께 꺼지지 않은 서버 종료
# 3. Docker 컨테이너 중지, DB 데이터는 유지
function Stop-AfterClose($Id) {
    Wait-Process -Id $Id -ErrorAction SilentlyContinue
    $processes = @(Get-CimInstance Win32_Process)
    $listening = @(Get-Listeners).OwningProcess
    Stop-Tree ($processes | Where-Object { (Test-ServerShell $_) -or ($listening -contains $_.ProcessId -and (Test-Server $_)) })
    & docker.exe compose stop mysql sobaek camera-ai *> $null
}

# 기존 스크립트를 별도 프로세스로 실행: 환경 변수(키)가 다음 단계로 넘어가지 않게 분리
function Invoke-Step($Script) {
    & powershell.exe -NoProfile -ExecutionPolicy Bypass -File (Join-Path $PSScriptRoot $Script)
}

Set-Location -LiteralPath $repo
if ($StopAfter) { Stop-AfterClose $StopAfter; exit }

if (!(Get-Command docker.exe -ErrorAction SilentlyContinue)) { Stop-Launch 'Docker Desktop이 없습니다. 설치한 뒤 다시 시도해 주세요.' }
& docker.exe info *> $null
if ($LASTEXITCODE -ne 0) { Stop-Launch 'Docker Desktop이 꺼져 있습니다. 실행한 뒤 다시 시도해 주세요.' }

Write-Host "`n=== 이전 실행 종료 ===" -ForegroundColor Yellow
Stop-Previous
& docker.exe compose stop sobaek camera-ai
if ($LASTEXITCODE -ne 0) { Stop-Launch '소백 챗봇과 카메라 AI를 멈추지 못했습니다. 위 메시지를 확인해 주세요.' }

Start-Process powershell.exe -WindowStyle Hidden -ArgumentList "-NoProfile -ExecutionPolicy Bypass -File `"$PSCommandPath`" -StopAfter $PID"

Write-Host "`n=== 전체 실행 ===" -ForegroundColor Yellow
Invoke-Step 'start-all.ps1'
if ($LASTEXITCODE -ne 0) { exit 1 }

$Host.UI.RawUI.WindowTitle = 'hawsanMate'
Write-Host "`n=== 폰 주소 열기 ===" -ForegroundColor Yellow
Invoke-Step 'phone-tunnel.ps1'
Write-Host "`n폰 접속은 꺼져 있지만 PC에서는 http://localhost:5173 으로 쓸 수 있습니다." -ForegroundColor Yellow
Write-Host '이 창을 닫으면 모두 종료됩니다.'
while ($true) { Start-Sleep -Seconds 3600 }
