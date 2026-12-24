#!/usr/bin/env bash
# DB 하나를 백업하고 오래된 백업을 정리한다.
# - 사용: backup.sh <DB 이름>   (db-backup 컨테이너 안에서 실행)
# - 저장: /backups/<DB>/daily · weekly · monthly
# - 보관: 일간 7개, 주간 4개, 월간 3개. 새 백업을 확인한 뒤에만 정리한다.
set -euo pipefail

database=${1:?DB 이름이 필요합니다.}
root=${BACKUP_ROOT:-/backups}/$database
export MYSQL_PWD=${MYSQL_ROOT_PASSWORD:?MYSQL_ROOT_PASSWORD가 필요합니다.}
connect=(--host="${MYSQL_HOST:-mysql}" --user=root)

today=$(date +%F)
week=$(date +%G-W%V)
month=$(date +%Y-%m)

# 가장 최근 것부터 지정한 개수만 남긴다.
keep_latest() {
    find "$1" -maxdepth 1 -name '*.sql.gz' -printf '%f\n' | sort -r | tail -n +"$(($2 + 1))" |
        while read -r old; do rm -- "$1/$old"; echo "  정리: $old"; done
}

# 접속에 실패하면 'DB 없음'으로 넘기지 않고 여기서 오류로 끝난다.
databases=$(mysql "${connect[@]}" --batch --skip-column-names -e 'SHOW DATABASES')
if ! grep -Fxq "$database" <<< "$databases"; then
    echo "[$database] DB가 없어 건너뜁니다."
    exit 0
fi

mkdir -p "$root/daily" "$root/weekly" "$root/monthly"
file=$root/daily/$database-$today.sql.gz
trap 'rm -f -- "$file.part"' EXIT

mysqldump "${connect[@]}" --single-transaction --no-tablespaces --set-gtid-purged=OFF --hex-blob \
    --routines --triggers --default-character-set=utf8mb4 "$database" | gzip > "$file.part"

# 끝까지 받은 덤프인지 확인한 뒤 정식 이름으로 바꾼다.
gzip -t "$file.part"
gzip -dc "$file.part" | tail -n 1 | grep -q '^-- Dump completed'
mv -- "$file.part" "$file"

# 그 주와 그 달의 첫 백업을 주간·월간으로 남긴다.
[ -e "$root/weekly/$database-$week.sql.gz" ] || cp -- "$file" "$root/weekly/$database-$week.sql.gz"
[ -e "$root/monthly/$database-$month.sql.gz" ] || cp -- "$file" "$root/monthly/$database-$month.sql.gz"

keep_latest "$root/daily" 7
keep_latest "$root/weekly" 4
keep_latest "$root/monthly" 3
echo "[$database] 백업 완료: $(basename "$file") ($(du -h "$file" | cut -f1))"
