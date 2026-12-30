# 이 PC의 코드를 실서비스 서버로 보낸다. 서버 실행은 하지 않는다. (안내: README.md)
# - 사용: .\tools\prod-server\send.ps1 deploy@서버IP
# - 대상: backend, frontend, tools. 커밋하지 않은 변경도 지금 폴더에 있는 그대로 보낸다.
# - Git이 제외하는 파일(.env, application-local.yml, 테스트 코드)은 보내지 않는다.
# - 임시 목록으로 묶으므로 커밋, 브랜치, 스테이징 상태는 바뀌지 않는다.
# - 자동 반영이 켜져 있으면 멈춘다. 서버에서 server.sh auto on을 실행하면 develop으로 돌아간다.
# - 서버에서는 wuxiamate/app만 바꾼다. 설정(.env)과 백업은 그 밖에 있어 그대로 남는다.
param([Parameter(Mandatory)][string]$Server)

$ErrorActionPreference = 'Stop'
$repo = Split-Path (Split-Path $PSScriptRoot)
$archive = Join-Path $env:TEMP 'wuxiamate-app.tgz'
$index = Join-Path $env:TEMP 'wuxiamate-app.index'

function Assert-Success([string]$Step) {
    if ($LASTEXITCODE -ne 0) { throw "$Step 실패" }
}

Push-Location $repo
try {
    Remove-Item $archive, $index -ErrorAction SilentlyContinue
    $env:GIT_INDEX_FILE = $index
    & git.exe -c core.safecrlf=false add --all -- backend frontend tools
    Assert-Success '파일 모으기'
    $secret = @(& git.exe ls-files | Where-Object { $_ -match '(^|/)\.env($|\.(?!example$))|application-(local|secret)\.(yml|properties)$|\.(pem|key)$' })
    if ($secret) { throw "비밀 파일이 섞여 있어 멈춥니다: $($secret -join ', ')" }
    $tree = & git.exe write-tree
    Assert-Success '파일 묶기'
    & git.exe -c core.autocrlf=false archive --format=tgz --output=$archive $tree
    Assert-Success '압축'
    Write-Host "보낼 크기: $([math]::Round((Get-Item $archive).Length / 1MB))MB"

    & scp.exe $archive "${Server}:wuxiamate-app.tgz"
    Assert-Success '전송'
    & ssh.exe $Server 'set -e; mkdir -p wuxiamate; cd wuxiamate; exec 9>deploy.lock; flock 9; rm -rf app.new; mkdir app.new; tar -xzf ../wuxiamate-app.tgz -C app.new; rm -rf app.old; if [ -d app ]; then mv app app.old; fi; mv app.new app; rm ../wuxiamate-app.tgz'
    Assert-Success '서버에서 풀기'
    Write-Host '보냈습니다. 다음은 서버에서 실행: bash ~/wuxiamate/app/tools/prod-server/server.sh up'
    Write-Host '자동 반영을 쓰고 있었다면 멈춘 상태입니다. develop으로 돌아가기: bash ~/wuxiamate/app/tools/prod-server/server.sh auto on'
}
finally {
    Remove-Item Env:GIT_INDEX_FILE -ErrorAction SilentlyContinue
    Remove-Item $archive, $index -ErrorAction SilentlyContinue
    Pop-Location
}
