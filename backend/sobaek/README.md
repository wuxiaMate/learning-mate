# 소백 내부 안내 서비스

Spring의 `POST /api/sobaek/guide`는 로그인 사용자의 방 권한을 확인하고 이 프로세스에 질문을 보낸다. Qwen3 Embedding으로 검색하고 GPT-4o mini로 질의 보정, 구조화, 의도 판단과 `navigate` 선택을 수행한다. Luna는 확인된 가이드의 문장만 만든다. 가이드 데이터는 `catalog.json`에 있고 앱을 실행할 때 평가 데이터나 실험 원장은 필요 없다.

## 실행

Python 3.12 환경에서 `pip install -r backend/sobaek/requirements.txt`를 실행한다. GPU 호스트는 설치된 NVIDIA 드라이버와 맞는 PyTorch CUDA 빌드를 사용한다. 모델 기본값은 Hugging Face의 `Qwen/Qwen3-Embedding-0.6B`다. 모델이 준비된 환경은 `SOBAEK_HF_MODEL_PATH`에 로컬 폴더를 지정할 수 있다.

| 환경 변수 | 설정 위치 | 값 |
|---|---|---|
| `GMS_API_KEY` | Python | GMS 인증 키 |
| `SOBAEK_INTERNAL_TOKEN` | Spring, Python | 두 프로세스에 같은 내부 인증 문자열을 제공한다. 32자 이상을 사용한다. |
| `SOBAEK_WORKER_URL` | Spring | 기본 `http://127.0.0.1:8096` |
| `SOBAEK_BIND_HOST`, `SOBAEK_PORT` | Python | 기본 `127.0.0.1`, `8096`. 다른 호스트와 연결하는 경우 내부망이나 사설 TLS 프록시로 접근을 제한한다. |

```powershell
python backend/sobaek/server.py
```

`소백 검색 서비스 준비 완료` 메시지가 표시되면 Spring과 프론트를 기존 방식대로 실행한다. 내부 서비스 미설정, 연결 실패 또는 과부하는 Spring에서 503을 반환한다. GMS 또는 Luna의 응답을 재시도하지 않는다. Luna 단계만 실패하면 기존 검증 가이드 문구가 표시된다.

## 검증

```powershell
python -m unittest discover -s backend/sobaek -v
```
