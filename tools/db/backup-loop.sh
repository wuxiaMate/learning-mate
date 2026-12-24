#!/usr/bin/env bash
# 매일 정해진 시각에 모든 대상 DB를 백업하고, 매달 한 번 복원을 확인한다.
# - docker compose의 db-backup 서비스가 실행한다.
# - 켰을 때 오늘 백업이 없으면 바로 한 번 백업한다.
# - 한 DB가 실패해도 다른 DB는 계속하고, 실패한 백업은 1시간 뒤 다시 시도한다.
# - 복원 확인이 실패하면 기록을 남기고 다음 날 백업 뒤에 다시 확인한다.
set -uo pipefail

scripts=$(dirname "$0")
backup_root=${BACKUP_ROOT:-/backups}
read -ra databases <<< "${BACKUP_DATABASES:?백업할 DB 이름이 필요합니다.}"
time=${BACKUP_TIME:-03:30}
trap 'exit 0' TERM INT

run_all() {
    local failed=0 month database
    month=$(date +%Y-%m)
    for database in "${databases[@]}"; do
        if ! bash "$scripts/backup.sh" "$database"; then
            echo "[$database] 백업 실패" >&2
            failed=1
            continue
        fi
        # 이번 달에 성공한 복원 확인이 없을 때만 실행한다.
        if [ -d "$backup_root/$database" ] &&
            ! grep -qs "^$month.* 성공 " "$backup_root/$database/restore-check.log"; then
            bash "$scripts/restore-check.sh" "$database" || echo "[$database] 복원 확인 실패" >&2
        fi
    done
    return $failed
}

pending() {
    local database
    for database in "${databases[@]}"; do
        [ -e "$backup_root/$database/daily/$database-$(date +%F).sql.gz" ] || return 0
    done
    return 1
}

wait_seconds() {
    sleep "$1" &
    wait $!
}

echo "백업 대상: ${databases[*]}, 매일 $time"
if pending; then
    until run_all; do wait_seconds 3600; done
fi
while true; do
    next=$(date -d "today $time" +%s)
    now=$(date +%s)
    [ "$next" -gt "$now" ] || next=$(date -d "tomorrow $time" +%s)
    wait_seconds $((next - now))
    until run_all; do wait_seconds 3600; done
done
