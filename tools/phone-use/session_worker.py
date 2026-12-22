"""수련 카메라 화면을 받아 재실, 휴대폰 사용, 집중 상태를 판정하는 WebSocket 서버.

브라우저가 JPEG 한 장을 보내면 {"presence": ..., "reason": ..., "usingPhone": ..., "attention": ...}으로 답한다. 받은 화면은 저장하지 않는다.
"""

import asyncio
import logging
import os
from collections import deque
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
from time import monotonic

import cv2
import numpy as np
from aiohttp import WSMsgType, web

from phone_use import FrameAnalyzer


LOG = logging.getLogger(__name__)
CACHE = Path(os.environ.get('MODEL_CACHE', Path.home() / '.cache' / 'learning-mate' / 'phone-use'))
MAX_FRAME_BYTES = 1024 * 1024
MAX_CONNECTIONS = 4
IDLE_SECONDS = 30
FRAME_TIMEOUT = 3
AWAY_SECONDS = 30
RETURN_SECONDS = 2
FIRST_CHECK_SECONDS = 0.4
DARK_SECONDS = 2
SEEN_RATIO = 0.7
CONNECTIONS = web.AppKey('connections', set)


class PresenceFilter:
    """프레임마다 흔들리는 검출을 재실 또는 자리 비움으로 안정시킨다."""

    def __init__(self):
        self.state = 'UNKNOWN'
        self.reason = None
        self.clear()

    def clear(self):
        self.samples = deque()
        self.missing_since = None
        self.dark_since = None
        self.last_sample = None

    def update(self, visible, now, blocked=None):
        """visible은 사람이 보이면 True, 없으면 False, 어둡거나 가려져 알 수 없으면 None이고 blocked가 그 이유다. 가려짐이 풀리면 이유도 바로 지운다."""
        if self.last_sample is not None and now - self.last_sample > FRAME_TIMEOUT:
            self.clear()  # 영상이 끊긴 시간은 자리 비움 시간으로 세지 않는다.
        self.last_sample = now
        self.reason = blocked
        self.samples.append((now, visible is True))
        while len(self.samples) > 1 and now - self.samples[1][0] >= RETURN_SECONDS - 1e-6:
            self.samples.popleft()

        if visible:
            self.missing_since = self.dark_since = None
            if self.state != 'PRESENT' and self.seen_steadily(now):
                self.state = 'PRESENT'
        elif visible is None:
            self.missing_since = None
            self.dark_since = now if self.dark_since is None else self.dark_since
            if now - self.dark_since >= DARK_SECONDS:
                self.state = 'UNKNOWN'
        else:
            self.dark_since = None
            self.missing_since = now if self.missing_since is None else self.missing_since
            if now - self.missing_since >= AWAY_SECONDS:
                self.state = 'NOT_VISIBLE'
        return self.state

    def seen_steadily(self, now):
        # 자리 비움에서 돌아올 때는 2초를 확인하고, 처음 연결했을 때는 바로 확인한다.
        needed = RETURN_SECONDS if self.state == 'NOT_VISIBLE' else FIRST_CHECK_SECONDS
        recent = []
        for time, seen in reversed(self.samples):
            recent.append(seen)
            if now - time >= needed - 1e-6:
                return sum(recent) >= SEEN_RATIO * len(recent)
        return False  # 확인할 시간만큼 프레임이 아직 쌓이지 않았다.


def judge(analyzer, presence, data):
    """JPEG 한 장을 판정한다. 읽을 수 없는 이미지는 판정 불가로 답한다."""
    encoded = np.frombuffer(data, dtype=np.uint8)
    frame = cv2.imdecode(encoded, cv2.IMREAD_COLOR) if encoded.size else None
    if frame is None:
        return {'presence': 'UNKNOWN', 'reason': 'OTHER', 'usingPhone': False, 'attention': 'UNKNOWN'}
    now = monotonic()
    result = analyzer.analyze(frame, now)
    seat = presence.update(result.visible, now, result.blocked)
    # 자리에 있는 것이 확인되지 않으면 집중 상태도 판정하지 않는다.
    attention = result.attention if seat == 'PRESENT' else 'UNKNOWN'
    reason = presence.reason if seat == 'UNKNOWN' else None
    return {'presence': seat, 'reason': reason, 'usingPhone': result.using_phone, 'attention': attention}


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
