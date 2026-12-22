# 새 Windows PC에서 통합 테스트 실행하기

[start-all.cmd](../start-all.cmd)는 MySQL, 소백, 카메라 AI, Spring, Vue를 한 PC에서 시작합니다. MySQL, 소백, 카메라 AI는 Docker로 실행하므로 Python 가상환경은 필요하지 않습니다.

## 첫 실행 준비

1. Docker Desktop, JDK 21 이상, Node.js 22.18 이상인 22.x 또는 24.12 이상을 준비하고 Docker Desktop을 시작합니다.
2. [프로젝트 빠른 시작](../README.md#저장소-구성과-빠른-시작)을 참고해 루트 `.env`와 백엔드 `application-local.yml`을 구성합니다. 기존 설정 파일이 있으면 기존 값을 유지합니다. 이 배치는 소백도 시작하므로 `.env`에 `GMS_API_KEY`와 `SOBAEK_INTERNAL_TOKEN`이 필요합니다.

## 실행

저장소 루트에서 실행하거나 파일을 더블클릭합니다.

```powershell
.\start-all.cmd
```

처음에는 Docker 이미지와 모델을 내려받으므로 시간이 걸립니다. `모두 준비됐습니다`가 뜨면 열린 브라우저에서 테스트 계정 A로 입장합니다. 카메라 기능의 현재 상태는 [수련 카메라 기능과 검증 범위](../tools/phone-use/README.md)를 참고합니다.

끝낼 때는 백엔드와 프론트 창을 닫고 Docker 서비스를 중지합니다.

```powershell
docker compose stop mysql sobaek camera-ai
```

## 알려진 실행 문제

| 증상 | 원인과 확인 방법 |
| --- | --- |
| `Docker Desktop이 꺼져 있습니다`로 종료 | Docker Desktop을 시작합니다. 켜져 있는데도 엔진이 시작되지 않으면 작업 관리자의 **성능 → CPU**에서 가상화가 `사용`인지 확인합니다. `사용 안 함`이면 BIOS에서 가상화를 켜야 합니다. |
| MySQL을 시작하지 못함 | 다른 프로그램이 같은 포트를 쓰는지 확인하고 `.env`의 `MYSQL_PORT`를 바꿉니다. Docker와 Spring이 같은 값을 읽습니다. |
| 소백 챗봇이나 카메라 AI가 준비되지 않음 | `docker compose logs sobaek camera-ai`로 확인합니다. 소백은 키나 토큰이 비어 있으면 시작되지 않습니다. |
| 백엔드나 프론트 응답이 없음 | 새로 열린 LearningMate Backend 또는 Frontend 창의 오류를 확인합니다. |
