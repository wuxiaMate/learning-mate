# 개발 서버용 학습 에이전트. compose.yml에서 빌드한다.
FROM python:3.12-slim

# PDF 인쇄용 브라우저와 한글 글꼴
RUN apt-get update \
    && apt-get install -y --no-install-recommends chromium fonts-noto-cjk \
    && rm -rf /var/lib/apt/lists/*
# 컨테이너에서는 브라우저 자체 샌드박스와 /dev/shm을 쓸 수 없어 옵션을 붙여 실행한다.
RUN printf '#!/bin/sh\nexec /usr/bin/chromium --no-sandbox --disable-dev-shm-usage "$@"\n' > /usr/local/bin/google-chrome \
    && chmod +x /usr/local/bin/google-chrome

WORKDIR /app
COPY requirements.txt .
RUN --mount=type=cache,target=/root/.cache/pip pip install -r requirements.txt
COPY . .
RUN useradd --create-home agent && install -d -o agent /data
ENV STUDY_AGENT_BIND_HOST=0.0.0.0 \
    STUDY_AGENT_DATA_DIR=/data \
    PYTHONUNBUFFERED=1 \
    PYTHONDONTWRITEBYTECODE=1
USER agent
EXPOSE 8097
CMD ["python", "server.py"]
