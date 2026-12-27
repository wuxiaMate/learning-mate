# 소백 내부 안내 서비스

Spring의 `POST /api/sobaek/guide`는 로그인 사용자의 방 권한을 확인하고 이 프로세스에 질문을 보낸다. Qwen3 Embedding으로 검색하고 GPT-6 Luna로 질의 보정, 구조화, 의도 판단과 `navigate` 선택을 수행한다. 마지막 문장 생성에는 확인된 가이드만 넘긴다. 가이드 데이터는 `catalog.json`에 있고 앱을 실행할 때 평가 데이터나 실험 원장은 필요 없다.

## 실행

저장소 루트에서 Docker로 실행한다. 루트 `.env`에 `OPENAI_API_KEY`와 `SOBAEK_INTERNAL_TOKEN`이 있어야 한다.

```powershell
docker compose up -d --build --wait sobaek
```

이미지는 이 폴더의 `Dockerfile`로 만들고 CPU용 PyTorch를 쓴다. 모델 `Qwen/Qwen3-Embedding-0.6B`는 첫 실행 때 받아 `sobaek-models` 볼륨에 보관한다.

| 환경 변수 | 설정 위치 | 값 |
|---|---|---|
| `OPENAI_API_KEY` | 컨테이너 | OpenAI API 키 |
| `SOBAEK_INTERNAL_TOKEN` | Spring, 컨테이너 | 두 프로세스에 같은 내부 인증 문자열을 제공한다. 32자 이상을 사용한다. |
| `SOBAEK_WORKER_URL` | Spring | 기본 `http://127.0.0.1:8096` |

포트 8096은 이 PC(`127.0.0.1`)에만 연다. 다른 호스트와 연결하는 경우 내부망이나 사설 TLS 프록시로 접근을 제한한다.

컨테이너가 `healthy`가 되면 Spring과 프론트를 기존 방식대로 실행한다. 내부 서비스 미설정, 연결 실패 또는 과부하는 Spring에서 503을 반환한다. OpenAI 또는 Luna의 응답을 재시도하지 않는다. Luna 단계만 실패하면 기존 검증 가이드 문구가 표시된다.
