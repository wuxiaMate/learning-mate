# 운영 DB 백업과 스테이징 분리

`docker-compose.yml`의 `db-backup` 서비스가 매일 백업하고 매달 복원을 확인합니다. 명령은 저장소 루트에서 실행합니다.

## 백업 켜기

```powershell
docker compose --profile backup up -d db-backup
```

- 매일 한국 시간 03:30에 `BACKUP_DATABASES`의 DB를 하나씩 `mysqldump`로 저장합니다. 켰을 때 오늘 백업이 없으면 바로 한 번 백업합니다.
- 운영과 스테이징은 `backups/<DB 이름>/` 아래에 따로 저장합니다. 없는 DB는 건너뜁니다.
- 일간 7개, 주간 4개, 월간 3개를 보관합니다. 새 백업이 끝까지 저장된 것을 확인한 뒤에만 오래된 백업을 지웁니다.
- 매달 첫 백업 뒤에 빈 DB(`<DB 이름>_restore_check`)에 복원해 테이블 수, 스키마 이력, 내공 잔액과 원장 합계를 확인하고 지웁니다. 결과는 `backups/<DB 이름>/restore-check.log`에 남습니다.

`backups/`는 회원 데이터가 들어 있어 Git에 올리지 않습니다. 같은 디스크에만 있으면 디스크 고장에 대비할 수 없으므로 운영 서버에서는 이 폴더를 암호화해 다른 저장소로 옮겨야 합니다.

## 직접 실행

```powershell
docker compose exec db-backup bash /scripts/backup.sh wuxiamate
```

```powershell
docker compose exec db-backup bash /scripts/restore-check.sh wuxiamate
```

```powershell
docker compose logs db-backup
```

백업 파일의 상태로 되돌립니다. 이 DB를 쓰는 백엔드를 먼저 끕니다. 되돌리기 전의 DB는 `backups/<DB 이름>/before-restore.sql.gz`에 남습니다.

```powershell
docker compose exec db-backup bash /scripts/restore.sh wuxiamate /backups/wuxiamate/daily/<백업 파일>
```

## 스테이징 DB와 계정

`.env`의 `STAGING_DB_PASSWORD`에 운영과 다른 12자 이상의 비밀번호를 넣고 실행합니다.

```powershell
docker compose --profile backup run --rm --entrypoint bash db-backup /scripts/create-staging.sh
```

`wuxiamate_staging` DB와 같은 이름의 계정을 만들고, 이 계정으로 운영 DB에 접근할 수 없는지까지 확인합니다. 스테이징 백엔드는 아래 값으로 실행합니다. 첫 실행 때 Flyway가 스키마를 만듭니다.

| 환경 변수 | 값 |
| --- | --- |
| `SPRING_PROFILES_ACTIVE` | `staging` (`local`이 아니어야 개발용 로그인이 꺼짐) |
| `DB_URL` | `jdbc:mysql://<호스트>:3306/wuxiamate_staging` |
| `DB_USERNAME` | `wuxiamate_staging` |
| `DB_PASSWORD` | `STAGING_DB_PASSWORD`와 같은 값 |

## 점검 SQL

- [정합성 점검](../../docs/SQL/integrity_checks.sql): 잔액과 원장, 수련 순공, 방 정원 등. 모두 0건이어야 정상입니다.
- [부정 의심 수련 확인](../../docs/SQL/suspicious_sessions.sql): 확인할 후보를 찾습니다. 결과만으로 부정이라고 판단하지 않습니다.
