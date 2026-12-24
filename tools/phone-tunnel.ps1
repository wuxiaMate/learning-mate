# 폰 테스트용 주소 열기: 로컬에서 실행 중인 LearningMate를 Tailscale 비공개 주소(https)로 연결한다.
# - 같은 Tailscale 네트워크에 로그인한 기기만 열 수 있다. 개발용 계정 입장은 비밀번호가 없으므로 공개 주소(Funnel)로 바꾸지 않는다.
# - 폰에는 개발 서버 대신 묶은 빌드본을 보낸다. 한 화면의 요청이 250개에서 30개 정도로 줄어 모바일 회선에서도 빨리 열린다.
# - 한글이 깨지지 않도록 이 파일은 UTF-8 BOM으로 저장한다.
$repo = Split-Path -Parent $PSScriptRoot
$frontend = Join-Path $repo 'frontend'
$vite = Join-Path $frontend 'node_modules\vite\bin\vite.js'
$dist = 'node_modules/.phone-dist'
$phoneUrl = 'http://127.0.0.1:4173'

function Stop-Launch($Message) {
    Write-Host "`n$Message" -ForegroundColor Red
    exit 1
}

function Test-Url($Url) {
    & curl.exe -s -f -o NUL --max-time 5 $Url
    return $LASTEXITCODE -eq 0
}

$tailscale = (Get-Command tailscale.exe -ErrorAction SilentlyContinue).Source
if (!$tailscale) { $tailscale = Join-Path $env:ProgramFiles 'Tailscale\tailscale.exe' }
if (!(Test-Path -LiteralPath $tailscale)) { Stop-Launch 'Tailscale이 없습니다. 설치: winget install --id Tailscale.Tailscale --exact' }
$status = & $tailscale status --json | Out-String | ConvertFrom-Json
if ($status.BackendState -ne 'Running') { Stop-Launch 'Tailscale에 로그인하고 연결한 뒤 다시 실행해 주세요.' }
if (!$status.CertDomains) { Stop-Launch 'Tailscale 관리 화면의 DNS 메뉴에서 MagicDNS와 HTTPS Certificates를 켜 주세요: https://login.tailscale.com/admin/dns' }
$url = "https://$($status.Self.DNSName.TrimEnd('.'))"

if (!(Test-Path -LiteralPath $vite) -or !(Test-Url 'http://localhost:8080/api/terms')) {
    Stop-Launch 'LearningMate가 실행 중이 아닙니다. start-all.cmd를 먼저 실행해 주세요.'
}
if (Get-NetTCPConnection -LocalPort 4173 -State Listen -ErrorAction SilentlyContinue) {
    Stop-Launch '4173 포트를 이미 쓰고 있습니다. 먼저 켠 start-phone 창이 있으면 닫아 주세요.'
}

Write-Host "`n폰용 화면을 만드는 중입니다." -ForegroundColor Cyan
Set-Location -LiteralPath $frontend
# development로 빌드해야 테스트 계정 입장 버튼이 남는다. 작은 이미지는 코드에 넣어 요청 수를 줄인다.
$env:NODE_ENV = 'development'
& node.exe $vite build --mode development --outDir $dist --emptyOutDir --assetsInlineLimit 60000 --logLevel error
if ($LASTEXITCODE -ne 0) { Stop-Launch '폰용 화면을 만들지 못했습니다. 위 메시지를 확인해 주세요.' }

# 같은 창에서 실행해 창을 닫으면 함께 꺼지게 한다.
$preview = Start-Process node.exe -ArgumentList "`"$vite`" preview --outDir $dist --host 127.0.0.1 --port 4173 --strictPort --logLevel error" -WorkingDirectory $frontend -NoNewWindow -PassThru
try {
    $timer = [Diagnostics.Stopwatch]::StartNew()
    while (!(Test-Url "$phoneUrl/api/terms")) {
        if ($preview.HasExited -or $timer.Elapsed.TotalSeconds -gt 30) { Stop-Launch '폰용 화면 서버를 켜지 못했습니다. 위 메시지를 확인해 주세요.' }
        Start-Sleep -Milliseconds 500
    }

    Write-Host "`n폰에서 열 주소: $url" -ForegroundColor Green
    Write-Host '폰의 Tailscale을 켠 상태에서 여세요. 처음 열 때는 인증서를 만드느라 조금 걸릴 수 있습니다.'
    Write-Host '이 창을 닫거나 Ctrl+C를 누르면 접속이 끊깁니다. 실패한 요청은 아래에 표시됩니다.'
    # --bg 없이 실행해 이 창과 함께 끝나게 한다. 출력에 같은 주소가 다시 나오므로 숨기고 오류만 표시한다.
    & $tailscale serve --https=443 $phoneUrl | Out-Null
    if ($LASTEXITCODE -ne 0) { Stop-Launch 'Tailscale 주소를 열지 못했습니다. 위 메시지를 확인해 주세요.' }
} finally {
    if (!$preview.HasExited) { Stop-Process -Id $preview.Id -Force -ErrorAction SilentlyContinue }
}
