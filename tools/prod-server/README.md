# 실서비스 서버 (Contabo)

서버 한 대에서 화면, 백엔드, DB, 카메라 판정, 소백, 학습 에이전트를 모두 실행합니다. 서버 주문부터 처음 켤 때까지의 순서는 [Contabo 배포 가이드](../../docs/deploy/contabo-guide.html)에 있습니다.

## 서버의 폴더

| 위치 | 내용 |
| --- | --- |
| `~/wuxiamate/app` | 코드. 보낼 때마다 통째로 바뀌므로 서버에서 고치지 않음 |
| `~/wuxiamate/app.old` | 바로 전에 보낸 코드 |
| `~/wuxiamate/.env` | 실서비스 비밀번호와 키 |
| `~/wuxiamate/backups` | DB 백업. 매일 03:30, 보관 기준은 [tools/db](../db/README.md) |

## 명령

내 PC에서 코드를 보냅니다. 커밋하지 않은 변경도 지금 폴더에 있는 그대로 보냅니다.

```powershell
powershell -ExecutionPolicy Bypass -File .\tools\prod-server\send.ps1 deploy@서버IP
```

나머지는 서버에서 `bash ~/wuxiamate/app/tools/prod-server/server.sh <명령>`으로 실행합니다.

| 명령 | 하는 일 |
| --- | --- |
| `init` | `.env`를 만들고 DB 비밀번호, 내부 토큰, 알림 키를 무작위로 채움. 이미 있으면 멈춤 |
| `up` | DB 백업 → 빌드 → 바뀐 서버만 교체. 빌드에 실패하면 켜져 있던 버전 유지. `.env`를 바꾼 뒤에도 실행 |
| `rollback` | 직전 버전의 프로그램으로 되돌림. DB는 되돌리지 않음 |
| `status` | 실행 상태와 CPU, 메모리 |
| `logs <이름>` | 최근 기록 100줄 |
| `backup` | 지금 바로 DB 백업 |

## 개발 서버와 다른 점

| | 개발 서버 (`tools/dev-server`) | 실서비스 |
| --- | --- | --- |
| 접속 | Tailscale로 팀원만 | 공개 HTTPS 주소. 인증서는 Caddy가 자동 발급 |
| 로그인 | 비밀번호 없는 테스트 계정 | 소셜 로그인만 |
| 카메라 자리 | 6 | 40 |
| 반영 | `develop` 병합 시 자동 | 직접 실행 |

밖으로 열린 포트는 80과 443뿐입니다. Docker가 연 포트는 ufw로 막히지 않으므로 `compose.yml`에 `ports`를 추가할 때 주의합니다.
