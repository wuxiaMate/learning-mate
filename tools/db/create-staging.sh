#!/usr/bin/env bash
# 같은 MySQL 서버에 스테이징 DB와 전용 계정을 만든다. 여러 번 실행해도 된다.
# - 실행 (저장소 루트): docker compose --profile backup run --rm --entrypoint bash db-backup /scripts/create-staging.sh
# - 비밀번호: .env의 STAGING_DB_PASSWORD
# - 스테이징 계정에는 스테이징 DB 권한만 준다. 끝나면 운영 DB에 접근할 수 없는지 직접 접속해 확인한다.
set -euo pipefail

production=${PRODUCTION_DATABASE:-wuxiamate}
staging=${STAGING_DATABASE:-wuxiamate_staging}
account=${STAGING_DB_USERNAME:-wuxiamate_staging}
password=${STAGING_DB_PASSWORD:?STAGING_DB_PASSWORD가 필요합니다.}
host=${MYSQL_HOST:-mysql}

for name in "$production" "$staging" "$account"; do
    [[ $name =~ ^[A-Za-z0-9_]+$ ]] || { echo "이름에는 영문·숫자·밑줄만 쓸 수 있습니다: $name" >&2; exit 1; }
done
if [ "$production" = "$staging" ] || [ ${#password} -lt 12 ]; then
    echo "운영과 다른 DB 이름, 12자 이상의 비밀번호가 필요합니다." >&2
    exit 1
fi

admin() {
    MYSQL_PWD=${MYSQL_ROOT_PASSWORD:?MYSQL_ROOT_PASSWORD가 필요합니다.} mysql --host="$host" --user=root "$@"
}
quoted=${password//\\/\\\\}
quoted=${quoted//\'/\'\'}

# 권한을 모두 거둔 뒤 스테이징 DB만 다시 준다.
admin <<SQL
CREATE DATABASE IF NOT EXISTS \`$staging\` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin;
CREATE USER IF NOT EXISTS '$account'@'%' IDENTIFIED BY '$quoted';
ALTER USER '$account'@'%' IDENTIFIED BY '$quoted';
REVOKE ALL PRIVILEGES, GRANT OPTION FROM '$account'@'%';
GRANT ALL PRIVILEGES ON \`${staging//_/\\_}\`.* TO '$account'@'%';
SQL

as_staging() {
    MYSQL_PWD=$password mysql --host="$host" --user="$account" --batch --skip-column-names -e "$1"
}
as_staging "USE \`$staging\`" && echo "스테이징 DB 접속: 가능"
if as_staging "USE \`$production\`" 2>/dev/null; then
    echo "스테이징 계정이 운영 DB에 접근할 수 있습니다. 권한을 확인해 주세요." >&2
    exit 1
fi
echo "운영 DB 접근: 차단됨"
admin --batch --skip-column-names -e "SHOW GRANTS FOR '$account'@'%'"
