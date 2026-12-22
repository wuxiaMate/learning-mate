"""수련 카메라 화면을 받아 상체와 휴대폰 사용을 판정하는 WebSocket 서버.

브라우저가 JPEG 한 장을 보내면 {"presence": ..., "usingPhone": ...}로 답한다. 받은 화면은 저장하지 않는다.
"""

import asyncio
import logging
import os
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
from time import monotonic

import cv2
import numpy as np
from aiohttp import WSMsgType, web

from phone_use import FrameAnalyzer, MAX_SAMPLE_GAP_SECONDS


LOG = logging.getLogger(__name__)
CACHE = Path(os.environ.get('MODEL_CACHE', Path.home() / '.cache' / 'learning-mate' / 'phone-use'))
MAX_FRAME_BYTES = 1024 * 1024
MAX_CONNECTIONS = 4
IDLE_SECONDS = 30
CONNECTIONS = web.AppKey('connections', set)


class PresenceFilter:
    """같은 판정이 3번 이어질 때만 상태를 바꿔 결과가 깜빡이지 않게 한다."""

    def __init__(self):
        self.state = 'UNKNOWN'
        self.candidate = None
        self.samples = 0
        self.last_sample = None

    def update(self, visible, now):
        if self.last_sample is not None and now - self.last_sample > MAX_SAMPLE_GAP_SECONDS:
            # 프레임 간격이 벌어지면 확정된 상태를 유지하고 연속 판정 횟수만 초기화한다.
            self.candidate = None
            self.samples = 0
        self.last_sample = now
        candidate = 'PRESENT' if visible else 'NOT_VISIBLE'
        if candidate != self.candidate:
            self.candidate = candidate
            self.samples = 0
        self.samples += 1
        if self.samples >= 3:
            self.state = candidate
        return self.state


def judge(analyzer, presence, data):
    """JPEG 한 장을 판정한다. 읽을 수 없는 이미지는 판정 불가로 답한다."""
    encoded = np.frombuffer(data, dtype=np.uint8)
    frame = cv2.imdecode(encoded, cv2.IMREAD_COLOR) if encoded.size else None
    if frame is None:
        return {'presence': 'UNKNOWN', 'usingPhone': False}
    now = monotonic()
    visible, using_phone, _, _ = analyzer.analyze(frame, now)
    return {'presence': presence.update(visible, now), 'usingPhone': using_phone}


async def camera(request):
    connections = request.app[CONNECTIONS]
    if len(connections) >= MAX_CONNECTIONS:
        raise web.HTTPServiceUnavailable()
    socket = web.WebSocketResponse(max_msg_size=MAX_FRAME_BYTES, heartbeat=IDLE_SECONDS)
    connections.add(socket)
    # MediaPipe 영상 모드는 앞 프레임을 기억하므로 연결마다 분석기와 스레드를 따로 쓴다.
    executor = ThreadPoolExecutor(max_workers=1)
    loop = asyncio.get_running_loop()
    analyzer = None
    try:
        await socket.prepare(request)
        analyzer = await loop.run_in_executor(executor, FrameAnalyzer, CACHE)
        presence = PresenceFilter()
        async for message in socket:
            if message.type is not WSMsgType.BINARY:
                await socket.close(code=1003, message=b'JPEG only')
                break
            await socket.send_json(await loop.run_in_executor(executor, judge, analyzer, presence, message.data))
    except ConnectionError:
        pass  # 판정하는 사이 브라우저가 연결을 닫았다.
    finally:
        connections.discard(socket)
        if analyzer:
            executor.submit(analyzer.close)
        executor.shutdown(wait=False)
    return socket


async def close_connections(app):
    for socket in list(app[CONNECTIONS]):
        await socket.close(code=1001, message=b'server shutdown')


def warm_models():
    """첫 수련이 기다리지 않도록 모델을 내려받고 시험 판정까지 마친다."""
    analyzer = FrameAnalyzer(CACHE)
    try:
        analyzer.analyze(np.zeros((360, 640, 3), dtype=np.uint8), monotonic())
    finally:
        analyzer.close()


if __name__ == '__main__':
    logging.basicConfig(level=logging.INFO)
    # 모델이 준비된 뒤에 포트를 연다. Docker는 포트가 열리면 준비된 것으로 본다.
    warm_models()
    LOG.info('수련 카메라 판정 서버 준비 완료')
    app = web.Application()
    app[CONNECTIONS] = set()
    app.on_shutdown.append(close_connections)
    app.router.add_get('/camera-ai', camera)
    web.run_app(app, host=os.environ.get('CAMERA_AI_HOST', '127.0.0.1'), port=8090)
