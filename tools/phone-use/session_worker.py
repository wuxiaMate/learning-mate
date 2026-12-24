"""수련 카메라 화면을 받아 재실, 휴대폰 사용, 집중 상태를 판정하는 WebSocket 서버.

브라우저가 JPEG 한 장을 보내면 {"presence": ..., "reason": ..., "usingPhone": ..., "attention": ..., "notice": ..., "awaySeconds": ...}으로 답한다.
notice는 곧 멈출 상태를 인지했을 때의 이유, 기준 시간, 남은 시간이고, awaySeconds는 자리를 비운 시간이다. 받은 화면은 저장하지 않는다.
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
MAX_CONNECTIONS = 8  # 5명이 함께 쓰고, 끊긴 연결이 정리되기 전에 다시 연결해도 남는 수
IDLE_SECONDS = 30
FRAME_TIMEOUT = 3
AWAY_SECONDS = 30
RETURN_SECONDS = 2
FIRST_CHECK_SECONDS = 0.4
DARK_SECONDS = 2
SEEN_RATIO = 0.7
NOTICE_SECONDS = 1
# 인지한 상태가 이만큼 이어지면 정지로 확정한다. 엎드림은 인지하는 즉시 멈춘다.
HOLD_SECONDS = {'HEAD_DOWN': 0, 'PHONE_USE': 3, 'EYES_CLOSED': 10, 'FACE_HIDDEN': 10}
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


class HoldTimer:
    """인지한 상태를 바로 알리고, 정해진 시간 이어지면 정지로 확정한다."""

    def __init__(self):
        self.clear()

    def clear(self):
        self.held = None  # 정지로 확정한 이유
        self.since = None  # 집중하지 않는 상태가 시작된 시각. 이유가 바뀌어도 이어서 센다.
        self.last_update = None

    def update(self, cause, attention, now):
        """확정한 이유와, 아직 확정 전이면 정지까지 남은 초를 돌려준다."""
        if self.last_update is not None and now - self.last_update > FRAME_TIMEOUT:
            self.clear()
        self.last_update = now
        if cause is None:
            self.since = None
            if attention == 'FOCUSED':  # 보이지 않는 동안에는 확정한 이유를 유지한다.
                self.held = None
            return self.held, None
        self.since = now if self.since is None else self.since
        remaining = HOLD_SECONDS[cause] - (now - self.since)
        if self.held or remaining <= 1e-6:
            self.held = cause
            return cause, None
        return None, remaining


def judge(analyzer, presence, timer, data):
    """JPEG 한 장을 판정한다. 읽을 수 없는 이미지는 판정 불가로 답한다."""
    encoded = np.frombuffer(data, dtype=np.uint8)
    frame = cv2.imdecode(encoded, cv2.IMREAD_COLOR) if encoded.size else None
    if frame is None:
        return {
            'presence': 'UNKNOWN', 'reason': 'OTHER', 'usingPhone': False, 'attention': 'UNKNOWN',
            'notice': None, 'awaySeconds': None,
        }
    return decide(analyzer, presence, timer, frame, monotonic())


def decide(analyzer, presence, timer, frame, now):
    """화면 한 장의 판정에 지속 시간을 적용해 브라우저에 보낼 답을 만든다."""
    result = analyzer.analyze(frame, now)
    seat = presence.update(result.visible, now, result.blocked)
    reason = presence.reason if seat == 'UNKNOWN' else None
    cause = 'PHONE_USE' if result.using_phone else result.attention if result.attention in HOLD_SECONDS else None
    held, remaining = timer.update(cause if seat == 'PRESENT' else None, result.attention, now)
    notice = None if remaining is None else {
        'reason': cause, 'seconds': HOLD_SECONDS[cause], 'remaining': round(remaining, 1),
    }
    missing = 0 if presence.missing_since is None else now - presence.missing_since
    if seat == 'PRESENT' and missing >= NOTICE_SECONDS:
        if held:
            # 이미 멈춘 뒤 자리를 떴으면 30초를 기다리지 않고 멈춘 이유를 자리 이탈로 바꾼다.
            seat = presence.state = 'NOT_VISIBLE'
        else:
            notice = {'reason': 'AWAY', 'seconds': AWAY_SECONDS, 'remaining': round(AWAY_SECONDS - missing, 1)}
    # 자리에 있는 것이 확인되지 않으면 집중 상태도 판정하지 않는다.
    if seat != 'PRESENT' or result.attention == 'UNKNOWN' and held is None:
        attention = 'UNKNOWN'
    else:
        attention = held if held and held != 'PHONE_USE' else 'FOCUSED'
    return {
        'presence': seat, 'reason': reason, 'usingPhone': held == 'PHONE_USE', 'attention': attention,
        'notice': notice, 'awaySeconds': round(missing, 1) if seat == 'NOT_VISIBLE' else None,
    }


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
        presence, timer = PresenceFilter(), HoldTimer()
        async for message in socket:
            if message.type is not WSMsgType.BINARY:
                await socket.close(code=1003, message=b'JPEG only')
                break
            answer = await loop.run_in_executor(executor, judge, analyzer, presence, timer, message.data)
            await socket.send_json(answer)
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
