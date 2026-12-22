"""Subscribe to LearningMate training cameras and return live analysis to Spring."""

import asyncio
import logging
import os
import re
from collections import deque
from concurrent.futures import ThreadPoolExecutor
from dataclasses import dataclass
from datetime import datetime, timezone
from pathlib import Path
from time import monotonic
from uuid import UUID, uuid4

import cv2
import numpy as np
from aiohttp import ClientSession, ClientTimeout, web
from livekit import api, rtc

from phone_use import FrameAnalyzer


LOG = logging.getLogger(__name__)
FRAME_TIMEOUT = 3
TRACK_START_TIMEOUT = 15
SAMPLE_INTERVAL = 0.2
AWAY_SECONDS = 30
RETURN_SECONDS = 2
FIRST_CHECK_SECONDS = 0.4
DARK_SECONDS = 2
SEEN_RATIO = 0.7
UNKNOWN_STATE = ('UNKNOWN', False, 'UNKNOWN')  # 재실, 휴대폰 사용, 집중


@dataclass(frozen=True)
class Camera:
    room: str
    participant: str
    sid: str

    @property
    def room_id(self):
        return self.room.removeprefix('training-')

    @property
    def member_id(self):
        return self.participant.split(':')[0]

    @classmethod
    def from_event(cls, event):
        if (not event.room.name.startswith('training-')
                or event.track.type != api.TrackType.VIDEO
                or event.track.source != api.TrackSource.CAMERA
                or not re.fullmatch(r'TR_[a-zA-Z0-9]{1,61}', event.track.sid)):
            return None
        camera = cls(event.room.name, event.participant.identity, event.track.sid)
        try:
            member, connection = camera.participant.split(':')
            UUID(camera.room_id), UUID(member), UUID(connection)
        except ValueError:
            return None
        return camera


class PresenceFilter:
    """Turn per-frame person sightings into a steady seat state."""

    def __init__(self):
        self.state = 'UNKNOWN'
        self.clear()

    def clear(self):
        self.samples = deque()
        self.missing_since = None
        self.dark_since = None
        self.last_sample = None

    def update(self, visible, now):
        """Take True for a person, False for an empty seat, None when it is too dark to tell."""
        if self.last_sample is not None and now - self.last_sample > FRAME_TIMEOUT:
            self.clear()  # 영상이 끊긴 시간은 자리 비움 시간으로 세지 않는다.
        self.last_sample = now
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


def bgr_frame(event):
    frame = event.frame
    rgb = np.frombuffer(frame.data, dtype=np.uint8).reshape((frame.height, frame.width, 3))
    bgr = cv2.cvtColor(rgb, cv2.COLOR_RGB2BGR)
    # LiveKit 프레임의 회전 정보를 적용해 휴대폰 방향에 맞춰 분석한다.
    rotations = {
        rtc.VideoRotation.VIDEO_ROTATION_90: cv2.ROTATE_90_CLOCKWISE,
        rtc.VideoRotation.VIDEO_ROTATION_180: cv2.ROTATE_180,
        rtc.VideoRotation.VIDEO_ROTATION_270: cv2.ROTATE_90_COUNTERCLOCKWISE,
    }
    rotation = rotations.get(event.rotation)
    return cv2.rotate(bgr, rotation) if rotation is not None else bgr


class RoomWorker:
    def __init__(self):
        self.url = os.environ['LIVEKIT_URL']
        self.key = os.environ['LIVEKIT_API_KEY']
        self.secret = os.environ['LIVEKIT_API_SECRET']
        self.result_url = os.environ['SPRING_URL'].rstrip('/') + '/internal/room-analysis'
        result_secret = os.environ['ROOM_ANALYSIS_SECRET']
        if len(result_secret) < 32:
            raise ValueError('ROOM_ANALYSIS_SECRET must be at least 32 characters')
        self.authorization = {'Authorization': 'Bearer ' + result_secret}
        self.cache = Path(os.environ.get('MODEL_CACHE', Path.home() / '.cache' / 'learning-mate' / 'phone-use'))
        self.receiver = api.WebhookReceiver(api.TokenVerifier(self.key, self.secret))
        self.jobs = {}

    async def lifecycle(self, app):
        # 첫 카메라가 들어오기 전에 모델을 내려받고 시험 추론을 끝낸다.
        await asyncio.to_thread(self.warm_models)
        async with ClientSession(timeout=ClientTimeout(total=4)) as self.http:
            yield
            tasks = list(self.jobs.values())
            for task in tasks:
                task.cancel()
            await asyncio.gather(*tasks, return_exceptions=True)

    def warm_models(self):
        LOG.info('Preparing MediaPipe and YOLO for training room cameras')
        analyzer = FrameAnalyzer(self.cache)
        try:
            analyzer.analyze(np.zeros((360, 640, 3), dtype=np.uint8), monotonic())
        finally:
            analyzer.close()
        LOG.info('Training room models are ready')

    async def webhook(self, request):
        try:
            event = self.receiver.receive(await request.text(), request.headers.get('Authorization', ''))
        except Exception:
            raise web.HTTPUnauthorized() from None

        if event.event == 'track_published' and (camera := Camera.from_event(event)):
            if camera.sid not in self.jobs:
                self.jobs[camera.sid] = asyncio.create_task(self.analyze(camera))
        return web.Response(status=204)

    async def analyze(self, camera):
        room = rtc.Room()
        subscribed = asyncio.get_running_loop().create_future()
        ended = asyncio.Event()
        stream = None
        analyzer = None
        executor = ThreadPoolExecutor(max_workers=1)
        loop = asyncio.get_running_loop()

        @room.on('track_subscribed')
        def track_subscribed(track, publication, participant):
            if publication.sid == camera.sid and participant.identity == camera.participant and not subscribed.done():
                subscribed.set_result(track)

        @room.on('track_unsubscribed')
        def track_unsubscribed(track, publication, participant):
            if publication.sid == camera.sid:
                ended.set()

        @room.on('disconnected')
        def disconnected(reason):
            ended.set()

        token = (api.AccessToken(self.key, self.secret)
                 .with_identity(f'analysis-{uuid4()}')
                 .with_grants(api.VideoGrants(
                     room_join=True, room=camera.room, can_publish=False,
                     can_publish_data=False, can_subscribe=True, hidden=True,
                 )).to_jwt())
        try:
            await asyncio.wait_for(room.connect(self.url, token, rtc.RoomOptions(auto_subscribe=False)),
                                   TRACK_START_TIMEOUT)
            participant = room.remote_participants.get(camera.participant)
            publication = participant and participant.track_publications.get(camera.sid)
            if not publication:
                return  # 워커가 접속하는 사이 카메라가 꺼졌다.
            # 웹훅에 들어온 카메라 트랙 하나만 구독한다.
            publication.set_subscribed(True)
            track = await asyncio.wait_for(subscribed, TRACK_START_TIMEOUT)
            # 추론이 밀리면 오래된 대기 프레임을 버리고 최신 프레임을 받는다.
            stream = rtc.VideoStream(track, format=rtc.VideoBufferType.RGB24, capacity=1)
            analyzer = loop.run_in_executor(executor, FrameAnalyzer, self.cache)
            await asyncio.shield(analyzer)
            await self.process(camera, stream, analyzer.result(), executor, ended)
        except Exception:
            LOG.exception('Analysis failed for camera %s', camera.sid)
            await self.report(camera, UNKNOWN_STATE, datetime.now(timezone.utc))
        finally:
            try:
                if stream:
                    await stream.aclose()
                await room.disconnect()
                if analyzer:
                    model = (await asyncio.gather(analyzer, return_exceptions=True))[0]
                    if isinstance(model, FrameAnalyzer):
                        await loop.run_in_executor(executor, model.close)
            finally:
                executor.shutdown(wait=False)
                self.jobs.pop(camera.sid, None)

    async def process(self, camera, stream, analyzer, executor, ended):
        presence = PresenceFilter()
        delivered = None
        loop = asyncio.get_running_loop()
        while not ended.is_set():
            now = monotonic()
            try:
                event = await asyncio.wait_for(anext(stream), FRAME_TIMEOUT)
                now = monotonic()
                observed_at = datetime.now(timezone.utc)
                result = await loop.run_in_executor(
                    executor, lambda: analyzer.analyze(bgr_frame(event), now),
                )
                seat = presence.update(result.visible, now)
                attention = result.attention if seat == 'PRESENT' else 'UNKNOWN'
                state = (seat, result.using_phone, attention)
            except TimeoutError:
                presence = PresenceFilter()
                observed_at = datetime.now(timezone.utc)
                state = UNKNOWN_STATE
            except StopAsyncIteration:
                break

            # 마지막으로 Spring에 전달한 상태와 달라지면 판정만 보낸다.
            if state != delivered and await self.report(camera, state, observed_at):
                delivered = state
            await asyncio.sleep(max(0, SAMPLE_INTERVAL - (monotonic() - now)))
        if delivered != UNKNOWN_STATE:
            await self.report(camera, UNKNOWN_STATE, datetime.now(timezone.utc))

    async def report(self, camera, state, observed_at):
        try:
            async with self.http.post(self.result_url, headers=self.authorization, json={
                'roomId': camera.room_id,
                'memberId': camera.member_id,
                'mediaIdentity': camera.participant,
                'trackSid': camera.sid,
                'presence': state[0],
                'usingPhone': state[1],
                'attention': state[2],
                'observedAt': observed_at.isoformat(),
            }) as response:
                if response.status == 404:
                    return False  # Spring의 트랙 등록이 아직이라면 다음 프레임에서 다시 시도한다.
                response.raise_for_status()
                return True
        except TimeoutError:
            LOG.warning('Timed out sending analysis for camera %s', camera.sid)
        except Exception:
            LOG.exception('Could not send analysis for camera %s', camera.sid)
        return False


if __name__ == '__main__':
    logging.basicConfig(level=logging.INFO)
    worker = RoomWorker()
    app = web.Application(client_max_size=64 * 1024)
    app.cleanup_ctx.append(worker.lifecycle)
    app.router.add_post('/livekit/webhook', worker.webhook)
    web.run_app(app, host=os.environ.get('ROOM_WORKER_HOST', '127.0.0.1'), port=8090)
