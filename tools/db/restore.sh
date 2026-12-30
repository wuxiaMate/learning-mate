#!/usr/bin/env bash
# DB 하나를 백업 파일의 상태로 되돌린다. 지금 있는 DB를 지우고 다시 넣는다.
# - 사용: restore.sh <DB 이름> <백업 파일>   (db-backup 컨테이너 안에서 실행)
# - 이 DB를 쓰는 백엔드를 먼저 꺼야 한다.
# - 끝까지 저장된 백업인지 확인하고, 지금 DB를 before-restore.sql.gz로 남긴 뒤에만 지운다.
set -euo pipefail

database=${1:?DB 이름이 필요합니다.}
file=${2:?백업 파일이 필요합니다.}
root=${BACKUP_ROOT:-/backups}/$database
export MYSQL_PWD=${MYSQL_ROOT_PASSWORD:?MYSQL_ROOT_PASSWORD가 필요합니다.}
connect=(--host="${MYSQL_HOST:-mysql}" --user=root)

gzip -dc "$file" | tail -n 1 | grep -q '^-- Dump completed'

trap 'rm -f -- "$root/before-restore.sql.gz.part"' EXIT
mysqldump "${connect[@]}" --single-transaction --no-tablespaces --set-gtid-purged=OFF --hex-blob \
    --routines --triggers --default-character-set=utf8mb4 "$database" | gzip > "$root/before-restore.sql.gz.part"
mv -- "$root/before-restore.sql.gz.part" "$root/before-restore.sql.gz"

mysql "${connect[@]}" -e "DROP DATABASE \`$database\`; CREATE DATABASE \`$database\` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin"
gzip -dc "$file" | mysql "${connect[@]}" "$database"
echo "[$database] 복원 완료: $(basename "$file")"
