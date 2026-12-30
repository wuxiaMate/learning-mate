"""수련 카메라 화면을 받아 재실과 집중 상태를 판정하는 WebSocket 서버.

브라우저가 JPEG 한 장을 보내면 {"presence": ..., "reason": ..., "attention": ..., "notice": ..., "awaySeconds": ..., "nextSeconds": ...}으로 답한다.
notice는 곧 멈출 상태를 인지했을 때의 이유, 기준 시간, 남은 시간이고, awaySeconds는 자리를 비운 시간이다. 받은 화면은 저장하지 않는다.
nextSeconds는 다음 사진까지의 간격이다. 붐비면 모두에게 같은 간격으로 늘려 준다. 자리가 모두 찼으면 {"waiting": true}를 먼저 보내고, 자리가 나면 답한다.
"""

import asyncio
import logging
import os
from collections import deque
from pathlib import Path
from time import monotonic
from urllib.parse import urlsplit

# OpenCV를 불러오기 전에 정해야 적용된다. 용량은 작아도 펼치면 메모리를 수 GB 쓰는 사진을 막는다.
os.environ['OPENCV_IO_MAX_IMAGE_PIXELS'] = str(2_000_000)

import cv2
import numpy as np
from aiohttp import ClientError, ClientSession, ClientTimeout, WSMsgType, web

from capacity import Pace, WorkerPool
from phone_use import FrameAnalyzer


LOG = logging.getLogger(__name__)
CACHE = Path(os.environ.get('MODEL_CACHE', Path.home() / '.cache' / 'learning-mate' / 'phone-use'))
MAX_FRAME_BYTES = 1024 * 1024
MAX_SEATS = int(os.environ.get('CAMERA_AI_MAX_SEATS', 40))  # 서버가 켜질 때 모두 준비. 한 자리에 메모리 약 130MB
MAX_USER_CONNECTIONS = 2  # 준비 화면에서 수련으로 넘어가거나 끊긴 연결이 정리되기 전에 다시 연결할 때 겹치는 수
HEARTBEAT_SECONDS = 30
SILENT_SECONDS = 90
WAITING_NOTICE_SECONDS = 3
EARLY_RATIO = 0.8  # 간격보다 이만큼 일찍 온 사진까지는 바로 판정. 전송 시각이 조금 흔들려도 밀리지 않게 한다.
REPLACED_CODE = 4001
BACKEND_URL = os.environ.get('CAMERA_AI_BACKEND_URL', '').rstrip('/')
LOGIN_TIMEOUT = 5
SESSION_COOKIE = 'SESSION'
FRAME_TIMEOUT = 3
AWAY_SECONDS = 30
RETURN_SECONDS = 2
FIRST_CHECK_SECONDS = 0.4
DARK_SECONDS = 2
SEEN_RATIO = 0.7
NOTICE_SECONDS = 1
# 인지한 상태가 이만큼 이어지면 정지로 확정한다. 엎드림과 얼굴 안 보임은 인지하는 즉시 멈춘다.
HOLD_SECONDS = {'HEAD_DOWN': 0, 'EYES_CLOSED': 10, 'FACE_HIDDEN': 0}
CONNECTIONS = web.AppKey('connections', dict)
POOL = web.AppKey('pool', WorkerPool)
PACE = web.AppKey('pace', Pace)
BACKEND = web.AppKey('backend', ClientSession)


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
    try:
        frame = cv2.imdecode(encoded, cv2.IMREAD_COLOR) if encoded.size else None
    except cv2.error:
        frame = None
    if frame is None:
        return {
            'presence': 'UNKNOWN', 'reason': 'OTHER', 'attention': 'UNKNOWN',
            'notice': None, 'awaySeconds': None,
        }
    return decide(analyzer, presence, timer, frame, monotonic())


def decide(analyzer, presence, timer, frame, now):
    """화면 한 장의 판정에 지속 시간을 적용해 브라우저에 보낼 답을 만든다."""
    result = analyzer.analyze(frame, now)
    seat = presence.update(result.visible, now, result.blocked)
    reason = presence.reason if seat == 'UNKNOWN' else None
    cause = result.attention if result.attention in HOLD_SECONDS else None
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
        attention = held or 'FOCUSED'
    return {
        'presence': seat, 'reason': reason, 'attention': attention,
        'notice': notice, 'awaySeconds': round(missing, 1) if seat == 'NOT_VISIBLE' else None,
    }


# ------------------------------------------------------------
# 연결 확인
# ------------------------------------------------------------

async def signed_in_user(request):
    """로그인한 회원의 ID를 반환하고, 아니면 연결 거절.

    1. 다른 사이트에서 시작한 연결이면 403
    2. 로그인 쿠키가 없으면 401
    3. 백엔드의 로그인 확인 API에 로그인 쿠키만 전달. 응답이 없거나 서버 오류면 503
    4. 로그인이 끝났거나 약관 재동의가 필요하면 401
    """
    if urlsplit(request.headers.get('Origin', '')).netloc.lower() != request.host.lower():
        raise web.HTTPForbidden()
    cookie = request.cookies.get(SESSION_COOKIE)
    if not cookie:
        raise web.HTTPUnauthorized()
    try:
        async with request.app[BACKEND].get(
            f'{BACKEND_URL}/api/auth/me', headers={'Cookie': f'{SESSION_COOKIE}={cookie}'}, allow_redirects=False,
        ) as response:
            if response.status in (401, 403):
                raise web.HTTPUnauthorized()
            response.raise_for_status()
            return (await response.json())['data']['id']
    except (ClientError, TimeoutError, KeyError, TypeError, ValueError) as error:
        LOG.warning('로그인을 확인하지 못함: %s', type(error).__name__)
        raise web.HTTPServiceUnavailable() from error


def replace_oldest(sockets):
    """한 사람의 연결이 최대 수를 넘으면 가장 오래된 연결 종료. 끊긴 휴대폰 연결이 남아 있어도 새 연결은 바로 사용."""
    if len(sockets) > MAX_USER_CONNECTIONS:
        closing = asyncio.create_task(sockets.pop(0).close(code=REPLACED_CODE, message=b'replaced'))
        closing.add_done_callback(lambda task: task.cancelled() or task.exception())


# ------------------------------------------------------------
# 사진 판정
# ------------------------------------------------------------

async def wait_for_seat(pool, socket):
    """자리를 받을 때까지 기다리고 (자리, 그동안 온 메시지들) 반환. 기다리다 나가면 자리는 None.

    1. 3초 안에 자리를 받지 못하면 {"waiting": true}를 한 번 전송
    2. 기다리는 동안에도 수신을 계속해 나간 사람을 바로 알아챔. 사진은 마지막 한 장만 보관
    3. 나가는 순간 자리를 받았으면 그 자리를 돌려줌
    """
    seat = asyncio.create_task(pool.take())
    received = []
    noticed = False
    try:
        while not seat.done():
            if not received or received[-1].done():
                received.append(asyncio.create_task(socket.receive()))
            timeout = None if noticed else WAITING_NOTICE_SECONDS
            done, _ = await asyncio.wait({seat, received[-1]}, timeout=timeout, return_when=asyncio.FIRST_COMPLETED)
            if received[-1] in done:
                if received[-1].result().type is not WSMsgType.BINARY:
                    raise ConnectionResetError
                del received[:-1]
            if not done:
                noticed = True
                LOG.info('빈자리가 없어 기다리는 사람이 있음')
                await socket.send_json({'waiting': True})
        return seat.result(), received
    except BaseException as error:
        for task in (seat, *received):
            task.cancel()
        if seat.done() and not seat.cancelled() and seat.exception() is None:
            await pool.give_back(seat.result())
        if isinstance(error, ConnectionError):
            return None, []
        raise


async def answer_frames(socket, worker, received, pace):
    """사진을 한 장씩 판정해 답하고, 다음 사진까지의 간격을 함께 알림.

    1. 90초 동안 사진이 없으면 자리를 비우도록 연결 종료
    2. JPEG가 아닌 메시지를 받으면 1003으로 종료
    3. 정한 간격보다 너무 일찍 온 사진은 제때까지 기다렸다가 판정 (브라우저가 간격을 지키지 않아도 CPU 보호)
    4. 판정에 걸린 시간을 기록해 모두의 간격 조절
    """
    presence, timer = PresenceFilter(), HoldTimer()
    due = 0
    while True:
        try:
            async with asyncio.timeout(SILENT_SECONDS):
                message = await (received.pop(0) if received else socket.receive())
        except TimeoutError:
            await socket.close(message=b'idle')
            return
        if message.type in (WSMsgType.CLOSE, WSMsgType.CLOSING, WSMsgType.CLOSED, WSMsgType.ERROR):
            return
        if message.type is not WSMsgType.BINARY:
            await socket.close(code=1003, message=b'JPEG only')
            return
        await asyncio.sleep(max(0, due - monotonic()))
        started = monotonic()
        answer = await worker.run(judge, worker.analyzer, presence, timer, message.data)
        finished = monotonic()
        if pace.record(finished - started, finished):
            LOG.info('사진 간격을 %.1f초로 변경', pace.interval)
        due = started + pace.interval * EARLY_RATIO
        await socket.send_json({**answer, 'nextSeconds': pace.interval})


async def camera(request):
    """수련 카메라 연결 하나를 처음부터 끝까지 처리.

    1. 로그인 확인 후 연결. 한 사람의 연결이 2개를 넘으면 가장 오래된 연결 종료
    2. 자리를 받아 판정. 끝나면 자리를 돌려줘 다음 사람이 사용
    """
    app = request.app
    user = await signed_in_user(request)
    socket = web.WebSocketResponse(max_msg_size=MAX_FRAME_BYTES, heartbeat=HEARTBEAT_SECONDS)
    await socket.prepare(request)
    sockets = app[CONNECTIONS].setdefault(user, [])
    sockets.append(socket)
    replace_oldest(sockets)
    worker = None
    try:
        worker, received = await wait_for_seat(app[POOL], socket)
        if worker:
            await answer_frames(socket, worker, received, app[PACE])
    except ConnectionError:
        pass
    finally:
        if socket in sockets:
            sockets.remove(socket)
        if not sockets and app[CONNECTIONS].get(user) is sockets:
            del app[CONNECTIONS][user]
        if worker:
            await app[POOL].give_back(worker)
    return socket


# ------------------------------------------------------------
# 서버 실행
# ------------------------------------------------------------

def build_analyzer():
    """분석기를 만들고 빈 화면으로 실행해, 첫 사진부터 바로 판정할 수 있게 함."""
    analyzer = FrameAnalyzer(CACHE)
    analyzer.forget()
    return analyzer


async def resources(app):
    """서버가 도는 동안 쓰는 백엔드 연결과 판정 자리 준비, 끝나면 정리."""
    app[CONNECTIONS] = {}
    app[PACE] = Pace()
    app[POOL] = WorkerPool(build_analyzer, MAX_SEATS)
    async with ClientSession(timeout=ClientTimeout(total=LOGIN_TIMEOUT)) as backend:
        app[BACKEND] = backend
        filling = asyncio.create_task(app[POOL].fill())
        yield
        filling.cancel()
        await asyncio.gather(filling, return_exceptions=True)
        app[POOL].close()


async def close_connections(app):
    """서버를 끝낼 때 모든 연결 종료. 브라우저는 5초 뒤 다시 연결."""
    sockets = [socket for user in app[CONNECTIONS].values() for socket in user]
    await asyncio.gather(*(socket.close(code=1001, message=b'server shutdown') for socket in sockets))


def create_app():
    """주소와 자원을 등록한 서버 생성."""
    app = web.Application()
    app.cleanup_ctx.append(resources)
    app.on_shutdown.append(close_connections)
    app.router.add_get('/camera-ai', camera)
    return app


if __name__ == '__main__':
    logging.basicConfig(level=logging.INFO)
    if not BACKEND_URL:
        raise SystemExit('CAMERA_AI_BACKEND_URL에 로그인을 확인할 백엔드 주소를 넣어야 합니다.')
    # 모델이 준비된 뒤에 포트를 연다. Docker는 포트가 열리면 준비된 것으로 본다.
    build_analyzer().close()
    LOG.info('수련 카메라 판정 서버 준비 완료')
    web.run_app(create_app(), host=os.environ.get('CAMERA_AI_HOST', '127.0.0.1'), port=8090, access_log=None)
