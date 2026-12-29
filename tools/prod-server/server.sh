#!/usr/bin/env bash
# 실서비스 서버 관리. 서버에서 실행한다. (안내: README.md)
# - init: 설정 파일(wuxiamate/.env)을 만든다. 비밀번호와 토큰은 무작위로 채운다. 이미 있으면 멈춘다.
# - up: DB를 백업하고 새 버전을 빌드해 바꾼다. 빌드에 실패하면 켜져 있던 버전을 그대로 쓴다.
# - rollback: 직전 버전의 프로그램으로 되돌린다. DB는 되돌리지 않는다.
# - status: 실행 상태와 자원 사용량을 보여 준다.
# - logs <이름>: 최근 기록을 보여 준다.
# - backup: 지금 바로 DB를 백업한다.
set -euo pipefail

here=$(cd "$(dirname "$0")" && pwd)
home=$(cd "$here/../../.." && pwd)
env_file=$home/.env
built=(backend web camera-ai sobaek study-agent)
# 빌드 시각 같은 부가 정보를 빼서, 바뀌지 않은 서버가 다시 켜지지 않게 한다.
export BUILDX_NO_DEFAULT_ATTESTATIONS=1

# 팀 비밀번호가 있으면 사이트 전체를 막고 테스트 계정을 켠다. 비어 있으면 공개하고 테스트 계정을 끈다.
# 둘을 따로 켤 수 없게 해서, 비밀번호 없는 테스트 계정이 공개 주소에 열리지 않게 한다.
load_team_mode() {
    local password
    password=$(sed -n 's/^TEAM_PASSWORD=//p' "$env_file" 2>/dev/null | tail -n 1 | tr -d '\r' || true)
    if [ -n "$password" ]; then
        TEAM_KEY=$(team_key "$password")
        export TEAM_MODE=on TEAM_KEY TEST_LOGIN=true BACKEND_PROFILES=prod,test-login
    else
        export TEAM_MODE=off TEAM_KEY= TEST_LOGIN=false BACKEND_PROFILES=prod
    fi
}

# 비밀번호를 그대로 넘기지 않으려고 바꾼 값. team.html과 같은 방식이어야 한다.
team_key() {
    printf 'wuxiamate-team:%s' "$1" | sha256sum | cut -d ' ' -f 1
}

compose() {
    docker compose --env-file "$env_file" --file "$here/compose.yml" "$@"
}

# 꼭 필요한 값이 비어 있으면 이름을 알려 주고 멈춘다. 값은 출력하지 않는다.
check_env() {
    local name missing=()
    [ -f "$env_file" ] || { echo "설정 파일이 없습니다. 먼저 실행: bash server.sh init" >&2; exit 1; }
    for name in DOMAIN DB_PASSWORD MYSQL_ROOT_PASSWORD SOBAEK_INTERNAL_TOKEN STUDY_AGENT_INTERNAL_TOKEN OPENAI_API_KEY; do
        grep -Eq "^$name=.+" "$env_file" || missing+=("$name")
    done
    if [ ${#missing[@]} -gt 0 ]; then
        echo "$env_file 에서 채워야 할 값: ${missing[*]}" >&2
        exit 1
    fi
    if ! grep -Eq '^DOMAIN=[A-Za-z0-9.-]+$' "$env_file"; then
        echo "DOMAIN에는 https://와 / 없이 주소만 적습니다. 예: example.com" >&2
        exit 1
    fi
    if ! grep -q '^TEAM_PASSWORD=' "$env_file"; then
        echo "$env_file 에 TEAM_PASSWORD= 줄을 추가합니다. 값을 적으면 팀 전용, 비워 두면 누구나 가입할 수 있는 공개 상태입니다." >&2
        exit 1
    fi
    if [ "$TEAM_MODE" = off ]; then
        echo "주의: TEAM_PASSWORD가 비어 있어 누구나 가입할 수 있습니다." >&2
    elif ! grep -Eq '^TEAM_PASSWORD=[A-Za-z0-9._-]{10,}$' "$env_file"; then
        echo "TEAM_PASSWORD는 영문, 숫자, . _ - 만 써서 10자 이상으로 적습니다." >&2
        exit 1
    fi
    if ! grep -Eq '^(GOOGLE|KAKAO|NAVER)_CLIENT_ID=.+' "$env_file"; then
        echo "주의: 소셜 로그인 키가 하나도 없어 아무도 로그인할 수 없습니다." >&2
    fi
}

# 이미지 이름표를 복사한다. 아직 만든 적 없는 이미지는 건너뛴다.
# 빌드하면 직전 이미지가 지워지므로 빌드 전에 running으로 잡아 두고, 빌드에 성공한 뒤에만 previous를 바꾼다.
copy_tag() {
    local name
    for name in "${built[@]}"; do
        if docker image inspect "wuxiamate-prod-$name:$1" >/dev/null 2>&1; then
            docker tag "wuxiamate-prod-$name:$1" "wuxiamate-prod-$name:$2"
        fi
    done
}

# 새로 빌드한 이미지 가운데 켜져 있던 것과 다른 것이 있는지 확인한다.
# 설정만 바꿔 다시 실행했을 때 직전 버전이 지금 버전으로 덮이지 않게 한다.
changed() {
    local name
    for name in "${built[@]}"; do
        [ "$(image_id "$name:latest")" = "$(image_id "$name:running")" ] || return 0
    done
    return 1
}

image_id() {
    docker image inspect --format '{{.Id}}' "wuxiamate-prod-$1" 2>/dev/null || true
}

show() {
    compose ps --all --format 'table {{.Service}}\t{{.Status}}'
}

backup() {
    compose run --rm --no-deps -T --entrypoint bash db-backup /scripts/backup.sh wuxiamate
}

load_team_mode
case ${1:-} in
init)
    [ ! -e "$env_file" ] || { echo "이미 있습니다: $env_file" >&2; exit 1; }
    mkdir -p "$home/backups"
    vapid=$(docker run --rm node:24-slim node -e "const e=require('crypto').createECDH('prime256v1');e.generateKeys();console.log('VAPID_PUBLIC_KEY='+e.getPublicKey('base64url')+'\nVAPID_PRIVATE_KEY='+e.getPrivateKey('base64url'))")
    (
        umask 077
        cat > "$env_file" <<ENV
# 실서비스 설정. 다른 사람에게 보내거나 Git에 올리지 않는다.

# ===== 직접 채울 값 =====
# 서비스 주소. https://와 / 없이 적는다.
DOMAIN=
# 팀 비밀번호. 적으면 팀원만 들어오고 테스트 계정이 켜진다. 비우면 누구나 가입할 수 있다.
# 영문, 숫자, . _ - 만 써서 10자 이상
TEAM_PASSWORD=
OPENAI_API_KEY=
GOOGLE_CLIENT_ID=
GOOGLE_CLIENT_SECRET=
KAKAO_CLIENT_ID=
KAKAO_CLIENT_SECRET=
NAVER_CLIENT_ID=
NAVER_CLIENT_SECRET=
# 비워 두면 그 기능만 꺼진다.
YOUTUBE_API_KEY=
SERPAPI_API_KEY=
DATA_GO_KR_SERVICE_KEY=

# ===== 자동으로 만든 값 (바꾸지 않는다) =====
DB_PASSWORD=$(openssl rand -hex 24)
MYSQL_ROOT_PASSWORD=$(openssl rand -hex 24)
SOBAEK_INTERNAL_TOKEN=$(openssl rand -hex 32)
STUDY_AGENT_INTERNAL_TOKEN=$(openssl rand -hex 32)
$vapid
ENV
    )
    echo "만들었습니다: $env_file"
    ;;
up)
    check_env
    mkdir -p "$home/backups"
    if [ -n "$(compose ps --quiet --status running mysql)" ]; then
        backup
    fi
    copy_tag latest running
    compose build
    if changed; then
        copy_tag running previous
    fi
    compose up --detach --no-build --wait --wait-timeout 900
    # 빌드 저장본은 10GB까지만 남긴다.
    docker image prune --force >/dev/null
    docker buildx prune --force --max-used-space 10gb >/dev/null
    show
    ;;
rollback)
    check_env
    for name in "${built[@]}"; do
        docker image inspect "wuxiamate-prod-$name:previous" >/dev/null 2>&1 ||
            { echo "되돌릴 직전 버전이 없습니다." >&2; exit 1; }
    done
    copy_tag previous latest
    compose up --detach --no-build --wait --wait-timeout 900
    show
    ;;
status)
    show
    docker stats --no-stream --format 'table {{.Name}}\t{{.CPUPerc}}\t{{.MemUsage}}'
    ;;
logs)
    compose logs --tail 100 "${2:?서버 이름이 필요합니다. 예: backend}"
    ;;
backup)
    backup
    ;;
*)
    echo "사용: bash server.sh init|up|rollback|status|logs <이름>|backup" >&2
    exit 1
    ;;
esac
