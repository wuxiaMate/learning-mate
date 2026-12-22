#!/usr/bin/env bash
# 가장 최근 백업을 빈 DB에 복원해 되살릴 수 있는지 확인한다.
# - 사용: restore-check.sh <DB 이름> [백업 파일]
# - 원본 DB는 읽기만 하고, 확인용 DB(<DB>_restore_check)는 끝나면 지운다.
# - 확인: 테이블 수, Flyway 이력 성공 여부, 내공 잔액과 원장 합계 일치
set -euo pipefail

database=${1:?DB 이름이 필요합니다.}
root=${BACKUP_ROOT:-/backups}/$database
export MYSQL_PWD=${MYSQL_ROOT_PASSWORD:?MYSQL_ROOT_PASSWORD가 필요합니다.}
connect=(--host="${MYSQL_HOST:-mysql}" --user=root --default-character-set=utf8mb4)
target=${database}_restore_check

query() {
    mysql "${connect[@]}" --batch --skip-column-names -e "$1"
}

file=${2:-$(find "$root/daily" -maxdepth 1 -name '*.sql.gz' 2>/dev/null | sort | tail -n 1)}
if [ -z "$file" ] || [ ! -e "$file" ]; then
    echo "[$database] 복원할 백업이 없습니다." >&2
    exit 1
fi

expected=$(gzip -dc "$file" | grep -c '^CREATE TABLE' || true)
if [ "$expected" -eq 0 ]; then
    echo "[$database] 아직 테이블이 없어 복원 확인을 건너뜁니다."
    exit 0
fi

trap 'query "DROP DATABASE IF EXISTS \`$target\`"' EXIT
query "DROP DATABASE IF EXISTS \`$target\`; CREATE DATABASE \`$target\` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin"
gzip -dc "$file" | mysql "${connect[@]}" "$target"

tables=$(query "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = '$target' AND table_type = 'BASE TABLE'")
failed=$(query "SELECT COUNT(*) FROM \`$target\`.flyway_schema_history WHERE success = 0")
version=$(query "SELECT version FROM \`$target\`.flyway_schema_history ORDER BY installed_rank DESC LIMIT 1")
users=$(query "SELECT COUNT(*) FROM \`$target\`.users")
mismatched=$(query "SELECT COUNT(*) FROM (SELECT g.user_id FROM \`$target\`.user_growth g
    LEFT JOIN \`$target\`.inner_power_ledger l ON l.user_id = g.user_id
    GROUP BY g.user_id, g.inner_power HAVING g.inner_power <> COALESCE(SUM(l.amount), 0)) x")

result=성공
if [ "$tables" -eq 0 ] || [ "$tables" -ne "$expected" ] || [ "$failed" -ne 0 ] || [ "$mismatched" -ne 0 ]; then
    result=실패
fi
line="$(date '+%F %T') $result $(basename "$file") 테이블 $tables/$expected, 스키마 V$version, 회원 $users, 내공 불일치 $mismatched"
echo "$line" >> "$root/restore-check.log"
echo "[$database] 복원 확인 $line"
[ "$result" = 성공 ]
