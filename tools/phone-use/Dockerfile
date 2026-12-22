# 수련 카메라 AI 판정 서버 (MediaPipe + YOLO). 저장소 루트의 docker-compose.yml에서 빌드한다.
FROM python:3.12-slim

# OpenCV와 MediaPipe가 불러오는 그래픽 라이브러리
RUN apt-get update \
    && apt-get install -y --no-install-recommends libgl1 libglib2.0-0 libegl1 libgles2 \
    && rm -rf /var/lib/apt/lists/*

WORKDIR /app
COPY requirements.txt .
# GPU 없이도 돌도록 CPU용 PyTorch를 먼저 설치한다 (기본 배포본은 CUDA까지 받아 이미지가 수 GB 커진다).
RUN --mount=type=cache,target=/root/.cache/pip \
    pip install --index-url https://download.pytorch.org/whl/cpu torch torchvision \
    && pip install -r requirements.txt

# 모델은 이미지에 넣지 않고 /models 볼륨에 보관한다.
RUN useradd --create-home camera && install -d -o camera /models
ENV MODEL_CACHE=/models \
    CAMERA_AI_HOST=0.0.0.0 \
    YOLO_CONFIG_DIR=/tmp \
    YOLO_AUTOINSTALL=false \
    YOLO_OFFLINE=true \
    MPLCONFIGDIR=/tmp \
    PYTHONUNBUFFERED=1 \
    PYTHONDONTWRITEBYTECODE=1

COPY phone_use.py session_worker.py ./
USER camera
EXPOSE 8090
CMD ["python", "session_worker.py"]
