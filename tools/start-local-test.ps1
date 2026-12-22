$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
$repo = Split-Path -Parent $PSScriptRoot
$localDir = Join-Path $repo '.env.local-run'
$children = @()
$exitCode = 0

# Match the local port before launching another process or accepting readiness.
function Test-LocalPort([int]$Port) {
    $client = [Net.Sockets.TcpClient]::new()
    try {
        $connection = $client.ConnectAsync('127.0.0.1', $Port)
        return $connection.Wait(250) -and $client.Connected
    } catch {
        return $false
    } finally {
        $client.Dispose()
    }
}

# Launch each process from its own working directory and keep its logs for failures.
function Start-LocalProcess($Name, $Executable, $Arguments, $Directory) {
    Write-Host "Starting $Name..."
    Start-Process -FilePath $Executable -ArgumentList $Arguments -WorkingDirectory $Directory `
        -RedirectStandardOutput (Join-Path $localDir "$Name.log") `
        -RedirectStandardError (Join-Path $localDir "$Name.error.log") -WindowStyle Hidden -PassThru
}

# A listening worker is ready after it initializes its model. HTTP checks also verify the Vite proxy.
function Wait-LocalService($Name, $Process, [int]$Port, [int]$Timeout, $ProbeUrl) {
    $timer = [Diagnostics.Stopwatch]::StartNew()
    while ($timer.Elapsed.TotalSeconds -lt $Timeout) {
        if ($Process -and $Process.HasExited) { break }
        if (Test-LocalPort $Port) {
            if (!$ProbeUrl) { return }
            try {
                $response = Invoke-WebRequest -UseBasicParsing -Uri $ProbeUrl -TimeoutSec 2
                if ($response.StatusCode -eq 200) { return }
            } catch {
                # The proxy may listen before its route is ready.
            }
        }
        Start-Sleep -Seconds 1
    }
    throw "$Name did not start on port $Port. Check logs in $localDir and Docker Desktop."
}

# Read only the GMS setting from the ignored root .env, without executing the file.
function Get-LocalGmsKey {
    if ($env:GMS_API_KEY) { return $env:GMS_API_KEY }
    $envFile = Join-Path $repo '.env'
    if (Test-Path -LiteralPath $envFile -PathType Leaf) {
        foreach ($line in Get-Content -LiteralPath $envFile -Encoding UTF8) {
            if ($line -match '^\s*(?:export\s+)?GMS_API_KEY\s*=\s*(?:"([^"]*)"|''([^'']*)''|([^#"'']*?))\s*(?:#.*)?$') {
                $value = ($Matches[1] + $Matches[2] + $Matches[3]).Trim()
                if ($value) { return $value }
            }
        }
    }
    throw 'Set GMS_API_KEY in the .env file next to start-local-test.cmd or in your environment.'
}

try {
    Set-Location -LiteralPath $repo
    $docker = (Get-Command docker.exe).Source
    $npm = (Get-Command npm.cmd).Source
    Get-Command java.exe | Out-Null
    $backend = Join-Path $repo 'backend'
    $sobaek = Join-Path $backend 'sobaek'
    $frontend = Join-Path $repo 'frontend'
    $room = Join-Path $repo 'tools\phone-use'
    $creator = Join-Path $env:PUBLIC 'Documents\ESTsoft\CreatorTemp'
    $roomPython = $env:LEARNINGMATE_ROOM_PYTHON
    if (!$roomPython) { $roomPython = Join-Path $creator 'learningmate-phone-ai-1214\Scripts\python.exe' }
    $sobaekPython = $env:LEARNINGMATE_SOBAEK_PYTHON
    if (!$sobaekPython) { $sobaekPython = Join-Path $creator 'sobaek-hf-test\venv\Scripts\python.exe' }
    foreach ($python in $roomPython, $sobaekPython) {
        if (!(Test-Path -LiteralPath $python -PathType Leaf)) {
            throw "Python environment missing: $python. Set LEARNINGMATE_ROOM_PYTHON or LEARNINGMATE_SOBAEK_PYTHON to the matching venv's python.exe."
        }
    }
    foreach ($port in 18081, 8090, 8096, 5173) {
        if (Test-LocalPort $port) { throw "Port $port is already in use. Close its existing test process and retry." }
    }
    New-Item -ItemType Directory -Force -Path $localDir | Out-Null
    $gmsKey = Get-LocalGmsKey
    $priorGms = $env:GMS_API_KEY
    Remove-Item Env:GMS_API_KEY -ErrorAction SilentlyContinue

    # Reuse the room credentials from this workstation's STS launch when available.
    $stsFile = 'C:\ssafy\backend\Spring\.metadata\.plugins\org.eclipse.debug.core\.launches\backend - BackendApplication.launch'
    if (Test-Path -LiteralPath $stsFile) {
        $launch = [xml](Get-Content -LiteralPath $stsFile -Raw)
        foreach ($entry in $launch.SelectNodes('//mapAttribute[@key="org.eclipse.debug.core.environmentVariables"]/mapEntry')) {
            if ($entry.key -in 'LIVEKIT_API_KEY', 'LIVEKIT_API_SECRET', 'ROOM_ANALYSIS_SECRET' -and
                ![Environment]::GetEnvironmentVariable($entry.key)) {
                [Environment]::SetEnvironmentVariable($entry.key, $entry.value)
            }
        }
    }
    if (!$env:LIVEKIT_API_KEY) { $env:LIVEKIT_API_KEY = 'learningmate-local' }
    if (!$env:LIVEKIT_API_SECRET) { $env:LIVEKIT_API_SECRET = [guid]::NewGuid().ToString('N') }
    if (!$env:ROOM_ANALYSIS_SECRET) { $env:ROOM_ANALYSIS_SECRET = [guid]::NewGuid().ToString('N') }
    $env:SOBAEK_INTERNAL_TOKEN = [guid]::NewGuid().ToString('N') + [guid]::NewGuid().ToString('N')
    $env:SOBAEK_WORKER_URL = 'http://127.0.0.1:8096'
    $env:SOBAEK_BIND_HOST = '127.0.0.1'
    $env:SOBAEK_PORT = '8096'

    # Keep the current STS database when present. Use the checked-in Compose DB on other PCs.
    $dedicatedDb = & $docker container ls -a --filter 'name=^/wuxiamate-mysql-sts-livekit$' --format '{{.Names}}'
    if ($LASTEXITCODE -ne 0) { throw 'Start Docker Desktop and retry.' }
    if ($dedicatedDb) {
        & $docker start $dedicatedDb | Out-Null
        if ($LASTEXITCODE -ne 0) { throw 'The existing STS MySQL container could not start.' }
        $dbPort = 13317
    } else {
        & $docker compose -f (Join-Path $repo 'docker-compose.yml') up -d --wait --wait-timeout 90
        if ($LASTEXITCODE -ne 0) { throw 'The project MySQL container could not start.' }
        $dbPort = if ($env:MYSQL_PORT) { [int]$env:MYSQL_PORT } else { 3306 }
        if (!$env:DB_PASSWORD -and !(Test-Path (Join-Path $backend 'src\main\resources\application-local.*') -Exclude '*.example.yml')) {
            $env:DB_PASSWORD = 'wuxiamate'
        }
    }
    $dbUrl = "jdbc:mysql://127.0.0.1:$dbPort/wuxiamate"
    Wait-LocalService 'MySQL' $null $dbPort 90

    if (!(Test-Path -LiteralPath (Join-Path $frontend 'node_modules\.bin\vite.cmd'))) {
        Push-Location -LiteralPath $frontend
        try {
            & $npm ci
            if ($LASTEXITCODE -ne 0) { throw 'npm ci failed.' }
        } finally { Pop-Location }
    }
    # Host, webhook and callback addresses must agree with the chosen local ports.
    $env:LIVEKIT_BIND_IP = $env:LIVEKIT_NODE_IP = '127.0.0.1'
    $env:LIVEKIT_WEBHOOK_URL = 'http://host.docker.internal:8090/livekit/webhook'
    $env:LIVEKIT_URL = $env:LIVEKIT_PUBLIC_URL = 'ws://127.0.0.1:7880'
    $env:LIVEKIT_API_URL = 'http://127.0.0.1:7880'
    $env:ROOM_RECORDING_DIR = '/recordings'
    $env:SPRING_URL = $env:LEARNINGMATE_BACKEND = 'http://127.0.0.1:18081'
    $env:ROOM_WORKER_HOST = '0.0.0.0'
    $env:PYTHONDONTWRITEBYTECODE = '1'
    if (!$env:MODEL_CACHE -and (Test-Path (Join-Path $creator 'learningmate-phone-ai-1214\models'))) {
        $env:MODEL_CACHE = Join-Path $creator 'learningmate-phone-ai-1214\models'
    }
    if (!$env:HF_HOME -and (Test-Path (Join-Path $creator 'sobaek-hf-test\model-cache'))) {
        $env:HF_HOME = Join-Path $creator 'sobaek-hf-test\model-cache'
    }
    & $docker compose -p learningmate-media -f (Join-Path $room 'compose.room.yml') up -d --wait --wait-timeout 90
    if ($LASTEXITCODE -ne 0) { throw 'LiveKit, Redis or Egress could not start.' }

    $roomProcess = Start-LocalProcess 'room-worker' $roomPython 'room_worker.py' $room
    $children += $roomProcess
    try {
        $env:GMS_API_KEY = $gmsKey
        $sobaekProcess = Start-LocalProcess 'sobaek-worker' $sobaekPython 'server.py' $sobaek
        $children += $sobaekProcess
    } finally { Remove-Item Env:GMS_API_KEY -ErrorAction SilentlyContinue }

    # Use the Maven wrapper and the existing local profile for DB and OAuth credentials.
    $springArgs = "spring-boot:run -Dspring-boot.run.arguments=`"--spring.datasource.url=$dbUrl --server.address=127.0.0.1 --server.port=18081`""
    $spring = Start-LocalProcess 'spring' (Join-Path $backend 'mvnw.cmd') $springArgs $backend
    $children += $spring
    $vite = Start-LocalProcess 'vite' $npm 'run dev -- --host 127.0.0.1 --strictPort' $frontend
    $children += $vite

    Wait-LocalService 'Spring' $spring 18081 300 'http://127.0.0.1:18081/api/terms'
    Wait-LocalService 'Vite proxy' $vite 5173 30 'http://127.0.0.1:5173/api/terms'
    Wait-LocalService 'Room worker' $roomProcess 8090 90
    Wait-LocalService 'Sobaek worker' $sobaekProcess 8096 300
    Wait-LocalService 'LiveKit' $null 7880 30
    Write-Host "`nReady: http://localhost:5173"
    Write-Host "Logs: $localDir"
    Read-Host 'Press Enter to stop the test apps. Docker services stay running' | Out-Null
} catch {
    Write-Host $_.Exception.Message -ForegroundColor Red
    $exitCode = 1
} finally {
    # Stop only the process trees launched in this session, including Maven and npm children.
    foreach ($child in $children) {
        if (!$child.HasExited) { & taskkill.exe /PID $child.Id /T /F 2>$null | Out-Null }
    }
    if ($priorGms) { $env:GMS_API_KEY = $priorGms }
}
exit $exitCode
