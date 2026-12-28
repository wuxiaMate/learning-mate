#!/usr/bin/env bash
# 개발 서버 DB를 반영 직전 상태로 저장하거나 되돌린다. mysql 컨테이너 안에서 dev-server.ps1이 실행한다.
# - save: 끝까지 저장된 것을 확인한 뒤에만 이전 저장본을 바꾼다.
# - restore: 저장본이 있을 때만 DB를 비우고 다시 넣는다.
set -euo pipefail

export MYSQL_PWD=$MYSQL_ROOT_PASSWORD
file=/backup/before-deploy.sql

case ${1:-} in
save)
    mysqldump --user=root --single-transaction --routines --triggers --no-tablespaces "$MYSQL_DATABASE" > "$file.tmp"
    tail -n 1 "$file.tmp" | grep -q '^-- Dump completed'
    mv "$file.tmp" "$file"
    ;;
restore)
    [ -s "$file" ]
    mysql --user=root -e "DROP DATABASE \`$MYSQL_DATABASE\`; CREATE DATABASE \`$MYSQL_DATABASE\` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin"
    mysql --user=root "$MYSQL_DATABASE" < "$file"
    ;;
*)
    echo "사용: db-snapshot.sh save|restore" >&2
    exit 1
    ;;
esac
