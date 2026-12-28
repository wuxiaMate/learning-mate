#!/usr/bin/env bash
# DB 변경 파일(Flyway) 검사. 사용: check-migrations.sh <병합 대상>
# 1. 파일 이름 형식과 번호 중복 확인
# 2. 이미 병합된 파일의 수정·삭제·이름 변경 확인
# 3. 새 파일의 번호가 병합 대상의 마지막 번호보다 큰지 확인
set -euo pipefail

base=${1:?병합 대상이 필요합니다. 예: origin/develop}
folder=backend/src/main/resources/db/migration
failed=0

fail() {
    echo "::error::$1"
    failed=1
}

version() {
    local name=${1##*/}
    name=${name#V}
    echo "${name%%__*}"
}

for file in "$folder"/*; do
    [[ ${file##*/} =~ ^V[0-9]+__[a-z0-9_]+\.sql$ ]] || fail "파일 이름은 V번호__영문_설명.sql 형식이어야 합니다: ${file##*/}"
done

for number in $(for file in "$folder"/V*.sql; do version "$file"; done | sort -n | uniq -d); do
    fail "V$number 번호가 겹칩니다: $(cd "$folder" && ls V"$number"__*.sql | tr '\n' ' ')"
done

last=$(git ls-tree --name-only "$base" "$folder/" | while read -r file; do version "$file"; done | sort -n | tail -n 1)

while IFS=$'\t' read -r status file _; do
    [ -n "$status" ] || continue
    if [ "$status" != A ]; then
        fail "이미 병합된 파일은 고칠 수 없습니다. 새 번호로 추가해 주세요: ${file##*/}"
    elif [ "$(version "$file")" -le "${last:-0}" ]; then
        fail "${file##*/}의 번호는 V$last보다 커야 합니다."
    fi
done < <(git diff --no-renames --name-status "$base...HEAD" -- "$folder")

[ "$failed" = 0 ] && echo "DB 변경 파일 정상 (병합 대상의 마지막 번호: V${last:-없음})"
exit "$failed"
