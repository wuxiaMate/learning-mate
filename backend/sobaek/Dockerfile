# 소백(백여우 길잡이) 내부 안내 서비스. 저장소 루트의 docker-compose.yml에서 빌드한다.
FROM python:3.12-slim

WORKDIR /app
COPY requirements.txt .
# GPU 없이도 돌도록 CPU용 PyTorch를 먼저 설치한다 (기본 배포본은 CUDA까지 받아 이미지가 수 GB 커진다).
RUN --mount=type=cache,target=/root/.cache/pip \
    pip install --index-url https://download.pytorch.org/whl/cpu "$(grep '^torch==' requirements.txt | tr -d '\r')" \
    && pip install -r requirements.txt

# 모델은 이미지에 넣지 않고 /models 볼륨에 보관한다.
RUN useradd --create-home sobaek && install -d -o sobaek /models
ENV HF_HOME=/models \
    PYTHONUNBUFFERED=1 \
    PYTHONDONTWRITEBYTECODE=1 \
    SOBAEK_BIND_HOST=0.0.0.0 \
    SOBAEK_PORT=8096

COPY catalog.json policy.py server.py ./
USER sobaek
EXPOSE 8096
CMD ["python", "server.py"]
