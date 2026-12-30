#!/usr/bin/env bash
# 실서비스 서버 관리. 서버에서 실행한다. (안내: README.md)
# - init: 설정 파일(wuxiamate/.env)을 만든다. 비밀번호와 토큰은 무작위로 채운다. 이미 있으면 멈춘다.
# - up: 새 버전을 빌드하고 DB를 백업한 뒤 바꾼다. 빌드에 실패하면 켜져 있던 버전을 그대로 쓴다.
# - rollback: 직전 버전의 프로그램으로 되돌린다. DB는 되돌리지 않는다.
# - status: 실행 상태와 자원 사용량을 보여 준다.
# - logs <이름>: 최근 기록을 보여 준다.
# - backup: 지금 바로 DB를 백업한다.
# - auto on|off: develop 자동 반영을 켜고 끈다. on은 최신 develop을 바로 반영한다. 값이 없으면 상태를 보여 준다.
set -euo pipefail

here=$(cd "$(dirname "$0")" && pwd)
home=$(cd "$here/../../.." && pwd)
env_file=$home/.env
# 자동 반영이 올린 코드라는 표시. 커밋 번호를 적고, 반영하는 동안에는 pending을 적는다.
# send.ps1로 보낸 코드에는 없으므로, 직접 보낸 버전은 자동 반영이 덮어쓰지 않는다.
marker=$home/app/.auto-commit
auto=$home/auto
source_url=https://github.com/wuxiaMate/learning-mate.git
snapshot=$home/backups/wuxiamate/before-deploy.sql.gz
built=(backend web camera-ai sobaek study-agent)
# 빌드 시각 같은 부가 정보를 빼서, 바뀌지 않은 서버가 다시 켜지지 않게 한다.
export BUILDX_NO_DEFAULT_ATTESTATIONS=1
# 파일 권한도 이미지에 들어간다. 직접 실행할 때와 cron이 실행할 때 같게 해서 불필요한 재시작을 막는다.
umask 022
# 반영하면서 코드 폴더가 바뀌므로 그 밖에서 실행한다.
cd "$home"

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

# 바꾸기 직전 DB를 백업하고, 되돌릴 때 쓸 사본을 하나 남긴다.
backup_before_deploy() {
    compose run --rm --no-deps -T --entrypoint bash db-backup -c \
        'bash /scripts/backup.sh wuxiamate && cd /backups/wuxiamate && cp -- "$(ls daily/*.sql.gz | sort | tail -n 1)" before-deploy.sql.gz'
}

# 준비된 이미지로 켠다.
# 코드 폴더가 새 폴더로 바뀌면 켜져 있던 백업 서버는 지워진 폴더를 보게 되므로 항상 다시 만든다.
start() {
    compose up --detach --no-build --wait --wait-timeout 900 &&
        compose up --detach --no-build --no-deps --force-recreate db-backup
}

# 두 반영이 겹치지 않게 한다. skip이면 다른 반영이 진행 중일 때 기다리지 않고 끝낸다.
lock() {
    [ -z "${DEPLOY_LOCKED:-}" ] || return 0
    exec 9> "$home/deploy.lock"
    if ! flock --nonblock 9; then
        [ "${1:-}" != skip ] || exit 0
        echo "다른 반영이 진행 중입니다. 끝날 때까지 기다립니다." >&2
        flock 9
    fi
    export DEPLOY_LOCKED=1
}

# ------------------------------------------------------------
# develop 자동 반영
# ------------------------------------------------------------

# 자동 반영 기록. 직접 켤 때는 화면에도 보여 준다.
log() {
    echo "$(TZ=KST-9 date '+%m-%d %H:%M:%S') $*" >> "$auto/log"
    [ -z "${show_log:-}" ] || echo "$*"
}

# 1분마다 같은 내용이 쌓이지 않게, 마지막 기록과 다를 때만 남긴다.
log_once() {
    [ "$(tail -n 1 "$auto/log" 2>/dev/null | cut -c 16-)" = "$*" ] || log "$*"
}

latest_commit() {
    GIT_TERMINAL_PROMPT=0 timeout 60 git ls-remote --exit-code "$source_url" refs/heads/develop 2>/dev/null | cut -f 1
}

# 최신 develop만 받는다. 뒤에서 도는 정리 작업이 잠금을 붙잡지 않게 한다.
fetch_develop() {
    [ -d "$auto/source.git" ] || git init --quiet --bare "$auto/source.git"
    GIT_TERMINAL_PROMPT=0 timeout 1800 git --git-dir "$auto/source.git" -c gc.autoDetach=false -c maintenance.autoDetach=false \
        fetch --quiet --depth 1 --no-tags "$source_url" +refs/heads/develop:refs/heads/develop
}

# 적용된 DB 변경의 개수와 성공 여부. 반영 전후를 비교해 DB도 되돌려야 하는지 정한다. DB가 꺼져 있으면 빈 값
schema_state() {
    compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql --host=127.0.0.1 --user="$MYSQL_USER" "$MYSQL_DATABASE" -Nse "SELECT CONCAT_WS(\"/\", COUNT(*), SUM(success), MAX(installed_rank)) FROM flyway_schema_history"' 2>/dev/null || true
}

# 지금 켜져 있는 이미지에 stable 이름표를 붙인다. 새 버전이 실패하면 이 이미지로 돌아온다.
# 지난 반영이 도중에 끊겼으면(pending) 켜져 있는 것이 정상 버전이 아니므로 그 전에 붙인 이름표를 그대로 쓴다.
keep_stable() {
    local name container
    [ "$(cat "$marker" 2>/dev/null)" != pending ] || return 0
    for name in "${built[@]}"; do
        container=$(compose ps --all --quiet "$name")
        if [ -n "$container" ]; then
            docker tag "$(docker inspect --format '{{.Image}}' "$container")" "wuxiamate-prod-$name:stable"
        fi
    done
}

# app을 app.new로 바꾸고 쓰던 코드는 app.old에 남긴다. 도중에 끊긴 코드는 남기지 않는다.
swap_app() {
    if [ "$(cat "$marker" 2>/dev/null)" = pending ]; then
        rm -rf app
    else
        rm -rf app.old
        mv app app.old
    fi
    mv app.new app
}

# develop 버전 하나를 반영한다.
# 1. 코드를 풀고 폴더를 바꾼 뒤, 새 코드의 up으로 빌드하고 켠다.
# 2. 성공하면 커밋 번호를 적는다.
# 3. 실패하면 이전 버전으로 되돌리고, 같은 버전은 다시 시도하지 않는다.
deploy_develop() {
    local commit short before ok=1
    commit=$(git --git-dir "$auto/source.git" rev-parse refs/heads/develop)
    short=${commit:0:7}
    rm -rf app.new
    mkdir app.new
    git --git-dir "$auto/source.git" archive "$commit" backend frontend tools | tar -x -C app.new
    if ! grep -q '^auto)' app.new/tools/prod-server/server.sh; then
        rm -rf app.new
        echo "$commit" > "$auto/failed"
        log "$short 버전에는 자동 반영 기능이 없어 올리지 않습니다. 먼저 develop에 병합합니다."
        exit 1
    fi
    echo pending > app.new/.auto-commit

    log "$short 버전을 준비합니다."
    before=$(schema_state)
    keep_stable
    touch "$auto/started"
    swap_app
    if [ -n "${show_log:-}" ]; then
        bash "$here/server.sh" up 2>&1 | tee "$auto/build.log" || ok=0
    else
        bash "$here/server.sh" up > "$auto/build.log" 2>&1 || ok=0
    fi
    if [ "$ok" = 1 ]; then
        echo "$commit" > "$marker"
        rm -f "$auto/failed"
        log "$short 버전을 반영했습니다."
        return
    fi

    echo "$commit" > "$auto/failed"
    log "$short 버전을 반영하지 못했습니다. 자세한 기록: $auto/build.log"
    compose logs --tail 100 backend >> "$auto/build.log" 2>&1 || true
    recover "$before"
    exit 1
}

# 이전 버전으로 되돌린다.
# 1. 코드와 이미지를 되돌린다.
# 2. 새 버전이 DB 구조를 바꿨을 때만 DB도 바꾸기 직전 백업으로 되돌린다.
# 3. 이전 버전을 켠다. 이미 켜져 있던 서버는 건드리지 않는다.
recover() {
    local before=$1 after
    if [ ! -d app.old ]; then
        log "되돌릴 이전 버전이 없습니다."
        return
    fi
    rm -rf app
    mv app.old app
    copy_tag stable latest
    compose up --detach --no-build --wait mysql >> "$auto/build.log" 2>&1 || true
    after=$(schema_state)
    if [ -n "$before" ] && [ "$before" != "$after" ]; then
        if [ -n "$after" ] && [ "$snapshot" -nt "$auto/started" ] && restore_snapshot >> "$auto/build.log" 2>&1; then
            log "DB를 바꾸기 직전 상태로 되돌렸습니다."
        else
            log "DB를 되돌리지 못했습니다. 바꾸기 직전 백업: $snapshot"
        fi
    fi
    if start >> "$auto/build.log" 2>&1; then
        log "이전 버전으로 되돌렸습니다."
    else
        log "이전 버전도 켜지지 않았습니다. 확인: server.sh status, server.sh logs backend"
    fi
}

restore_snapshot() {
    compose stop backend &&
        compose run --rm --no-deps -T --entrypoint bash db-backup /scripts/restore.sh wuxiamate /backups/wuxiamate/before-deploy.sql.gz
}

# 1분마다 cron이 실행한다. 바뀐 것이 없으면 아무것도 하지 않는다.
# 직접 보낸 코드를 쓰는 동안에는 cron이 이 스크립트를 실행하지 않는다.
auto_check() {
    local latest current
    lock skip
    [ -e "$marker" ] || return 0
    if [ "$TEAM_MODE" = off ]; then
        log_once "공개 상태라 자동 반영을 멈췄습니다. TEAM_PASSWORD가 있을 때만 반영합니다."
        return
    fi
    if ! latest=$(latest_commit); then
        log_once "GitHub에 연결하지 못했습니다. 계속 다시 시도합니다."
        return
    fi
    current=$(cat "$marker")
    if [ "$latest" = "$current" ] ||
        { [ "$current" != pending ] && [ "$latest" = "$(cat "$auto/failed" 2>/dev/null)" ]; }; then
        return
    fi
    if ! fetch_develop; then
        log_once "최신 develop을 받지 못했습니다. 계속 다시 시도합니다."
        return
    fi
    deploy_develop
}

# 최신 develop을 바로 반영하고, 성공하면 1분마다 확인하도록 등록한다.
auto_on() {
    local name
    for name in git crontab flock; do
        command -v "$name" >/dev/null || { echo "$name 이 없습니다. 먼저 실행: sudo apt install -y git cron util-linux" >&2; exit 1; }
    done
    check_env
    if [ "$TEAM_MODE" = off ]; then
        echo "자동 반영은 팀 전용일 때만 켤 수 있습니다. TEAM_PASSWORD를 먼저 적습니다." >&2
        exit 1
    fi
    show_log=1
    lock
    echo "최신 develop을 받습니다."
    fetch_develop
    deploy_develop
    set_cron on
    echo "자동 반영을 켰습니다. 1분마다 develop을 확인합니다."
}

# 다른 예약 작업은 그대로 두고 자동 반영 줄만 넣거나 뺀다.
set_cron() {
    {
        crontab -l 2>/dev/null | grep -v '# wuxiamate-auto$' || true
        [ "$1" = off ] ||
            echo "* * * * * cd $home && [ -e app/.auto-commit ] && bash app/tools/prod-server/server.sh auto check >> auto/log 2>&1 # wuxiamate-auto"
    } | crontab -
}

auto_state() {
    if ! crontab -l 2>/dev/null | grep '# wuxiamate-auto$' >/dev/null; then
        echo "자동 반영: 꺼짐"
    elif [ ! -e "$marker" ]; then
        echo "자동 반영: 멈춤 (직접 보낸 코드 사용 중). 다시 시작: server.sh auto on"
    elif [ "$(cat "$marker")" = pending ]; then
        echo "자동 반영: 반영 중"
    else
        echo "자동 반영: 켜짐 (develop $(cut -c 1-7 "$marker"))"
    fi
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
    lock
    mkdir -p "$home/backups"
    copy_tag latest running
    compose build
    if changed; then
        copy_tag running previous
    fi
    if [ -n "$(compose ps --quiet --status running mysql)" ]; then
        backup_before_deploy
    fi
    start
    # 빌드 저장본은 10GB까지만 남긴다.
    docker image prune --force >/dev/null
    docker buildx prune --force --max-used-space 10gb >/dev/null
    show
    ;;
rollback)
    check_env
    lock
    for name in "${built[@]}"; do
        docker image inspect "wuxiamate-prod-$name:previous" >/dev/null 2>&1 ||
            { echo "되돌릴 직전 버전이 없습니다." >&2; exit 1; }
    done
    copy_tag previous latest
    start
    show
    ;;
status)
    auto_state
    show
    docker stats --no-stream --format 'table {{.Name}}\t{{.CPUPerc}}\t{{.MemUsage}}'
    ;;
logs)
    compose logs --tail 100 "${2:?서버 이름이 필요합니다. 예: backend}"
    ;;
backup)
    backup
    ;;
auto)
    mkdir -p "$auto"
    case ${2:-} in
    on) auto_on ;;
    off)
        set_cron off
        echo "자동 반영을 껐습니다. 켜져 있는 서비스는 그대로입니다."
        ;;
    check) auto_check ;;
    '')
        auto_state
        tail -n 10 "$auto/log" 2>/dev/null || true
        ;;
    *) echo "사용: bash server.sh auto [on|off]" >&2; exit 1 ;;
    esac
    ;;
*)
    echo "사용: bash server.sh init|up|rollback|status|logs <이름>|backup|auto [on|off]" >&2
    exit 1
    ;;
esac
