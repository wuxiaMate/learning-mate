"""여러 사람이 판정 서버 한 대를 나눠 쓰는 규칙. CPU는 사진 간격으로, 메모리는 자리 수로 조절."""

import asyncio
import logging
from collections import deque
from concurrent.futures import ThreadPoolExecutor
from math import inf
from time import monotonic


LOG = logging.getLogger(__name__)
INTERVALS = (0.5, 1.0, 2.0)  # 사진 간격(초). 판정은 3초 넘게 끊기면 처음부터 다시 확인하므로 2초까지만 늘림
WINDOW_SECONDS = 3
SETTLE_SECONDS = 1  # 간격을 바꾼 뒤 밀려 있던 사진이 빠지는 시간
MIN_SAMPLES = 5
SLOW_SECONDS = 0.3
EASY_SECONDS = 0.12
CALM_SECONDS = 30
MAX_CALM_SECONDS = 480
BUILD_RETRY_SECONDS = 1
BUILD_REST_RATIO = 3  # 기다리는 사람이 없으면 자리 하나를 만든 시간의 이만큼 쉬고 다음 자리를 만듦


# ------------------------------------------------------------
# 1. 사진 간격 조절
# ------------------------------------------------------------

class Pace:
    """붐비는 정도에 따라 모든 사람의 사진 간격을 함께 조절.

    1. 최근 3초의 평균 판정 시간이 0.3초를 넘으면 간격을 한 단계 늘림
    2. 평균 0.12초 미만이 30초 이어지면 한 단계 줄임
    3. 줄인 뒤 30초 안에 다시 붐비면, 다음에는 기다리는 시간을 두 배로 늘려 간격이 오르내리는 것을 막음
    4. 30초 넘게 아무도 쓰지 않았으면 처음 간격으로 되돌림
    """

    def __init__(self):
        self.level = 0
        self.samples = deque()
        self.changed_at = -inf
        self.used_at = -inf
        self.eased = False
        self.calm_since = None
        self.calm_needed = CALM_SECONDS

    @property
    def interval(self):
        """지금 모두에게 적용할 사진 간격(초)."""
        return INTERVALS[self.level]

    def record(self, took, now):
        """판정 한 번에 걸린 시간을 반영하고, 간격이 바뀌었으면 True 반환.

        1. 30초 넘게 비어 있었으면 처음 간격부터 다시 시작
        2. 간격을 바꾼 뒤 1초 동안은 밀려 있던 사진이 섞이므로 기록하지 않음
        3. 3초보다 오래된 기록을 버리고 평균 계산
        4. 바뀐 간격으로 3초를 채우지 않았거나 기록이 5개보다 적으면 늘리지 않음
        5. 여유가 없는 순간이 한 번이라도 있으면 여유 시간을 처음부터 다시 셈
        """
        idle = now - self.used_at
        self.used_at = now
        if self.level and idle >= CALM_SECONDS:
            self._move(-self.level, now)
            return True
        since_change = now - self.changed_at
        if since_change < SETTLE_SECONDS:
            return False
        self.samples.append((now, took))
        while now - self.samples[0][0] > WINDOW_SECONDS:
            self.samples.popleft()
        average = sum(value for _, value in self.samples) / len(self.samples)
        if average >= EASY_SECONDS:
            self.calm_since = None
        elif self.calm_since is None:
            self.calm_since = now
        measured = since_change >= SETTLE_SECONDS + WINDOW_SECONDS and len(self.samples) >= MIN_SAMPLES
        if average > SLOW_SECONDS and measured:
            if self.level == len(INTERVALS) - 1:
                return False
            relapsed = self.eased and since_change < CALM_SECONDS
            self.calm_needed = min(self.calm_needed * 2, MAX_CALM_SECONDS) if relapsed else CALM_SECONDS
            self._move(1, now)
            return True
        if self.level and self.calm_since is not None and now - self.calm_since >= self.calm_needed:
            self._move(-1, now)
            return True
        return False

    def _move(self, step, now):
        """간격 단계를 바꾸고, 이전 간격에서 잰 기록 삭제."""
        self.level += step
        self.eased = step < 0
        self.changed_at = now
        self.calm_since = None
        self.samples.clear()


# ------------------------------------------------------------
# 2. 판정 자리 준비
# ------------------------------------------------------------

class Worker:
    """한 사람이 쓰는 분석기와 전용 스레드. MediaPipe 영상 모드는 앞 사진을 기억하므로 동시에 함께 쓰지 않음."""

    def __init__(self, build):
        self.executor = ThreadPoolExecutor(max_workers=1)
        self.build = build
        self.analyzer = None

    async def run(self, function, *args):
        """전용 스레드에서 실행하고 결과를 기다림."""
        return await asyncio.get_running_loop().run_in_executor(self.executor, function, *args)

    async def open(self):
        """분석기 준비. 실패하거나 도중에 취소되면 만들던 분석기까지 정리하고 예외 전달."""
        try:
            await self.run(self._build)
        except BaseException:
            self.discard()
            raise

    def _build(self):
        """전용 스레드에서 분석기 생성. 기다리던 쪽이 취소돼도 정리할 수 있게 결과를 직접 보관."""
        self.analyzer = self.build()

    def discard(self):
        """하던 일이 끝나는 대로 분석기를 닫고 스레드 종료. 끝나기를 기다리지 않음."""
        self.executor.submit(self._close)
        self.executor.shutdown(wait=False)

    def _close(self):
        """만들어진 분석기가 있으면 닫음."""
        if self.analyzer:
            self.analyzer.close()


class WorkerPool:
    """판정 자리를 서버가 켜질 때 모두 만들어 두고, 온 순서대로 나눠 주고, 돌려받아 다시 씀.

    1. 자리는 한 번에 하나씩 만들고 사이에 쉬어, 수련 중인 사람의 CPU를 몰아 쓰지 않음
    2. 돌려받은 자리는 앞사람의 상태를 지우고 다시 사용. 새로 만들고 닫기를 반복하면 메모리가 조금씩 새고 입장도 느림
    3. 만든 자리의 수는 limit을 넘지 않아 메모리 사용량이 처음부터 정해짐
    4. 자리가 모두 찼으면 누군가 나갈 때까지 온 순서대로 기다림
    """

    def __init__(self, build, limit):
        self.build = build
        self.limit = limit
        self.made = 0
        self.ready = deque()
        self.waiting = deque()
        self.lost = asyncio.Event()
        self.hurry = asyncio.Event()

    async def fill(self):
        """자리를 limit까지 채우고, 버린 자리가 생기면 다시 채움.

        1. 준비에 실패하면 1초 뒤 다시 시도
        2. 기다리는 사람이 없으면 만든 시간의 3배만큼 쉬고, 쉬는 중에 누가 기다리면 바로 다음 자리를 만듦
        """
        while True:
            if self.made >= self.limit:
                self.lost.clear()
                await self.lost.wait()
                continue
            worker = Worker(self.build)
            started = monotonic()
            try:
                await worker.open()
            except Exception:
                LOG.exception('판정 자리를 준비하지 못해 다시 시도')
                await asyncio.sleep(BUILD_RETRY_SECONDS)
                continue
            self.made += 1
            self._hand_over(worker)
            try:
                async with asyncio.timeout((monotonic() - started) * BUILD_REST_RATIO):
                    await self.hurry.wait()
            except TimeoutError:
                pass

    async def take(self):
        """준비된 자리 하나를 받음.

        1. 비어 있는 자리가 있으면 바로 반환
        2. 없으면 맨 뒤에 줄을 서고 새 자리를 서둘러 만들게 함
        3. 자리를 받는 순간 취소되면 그 자리를 다음 사람에게 넘김
        """
        if self.ready:
            return self.ready.popleft()
        turn = asyncio.get_running_loop().create_future()
        self.waiting.append(turn)
        self.hurry.set()
        try:
            return await turn
        except asyncio.CancelledError:
            if turn in self.waiting:
                self.waiting.remove(turn)
            elif not turn.cancelled():
                self._hand_over(turn.result())
            raise
        finally:
            if not self.waiting:
                self.hurry.clear()

    def _hand_over(self, worker):
        """가장 오래 기다린 사람에게 자리를 넘기고, 기다리는 사람이 없으면 비워 둠."""
        if self.waiting:
            self.waiting.popleft().set_result(worker)
        else:
            self.ready.append(worker)

    async def give_back(self, worker):
        """앞사람의 상태를 지운 뒤 다음 사람에게 넘김. 지우지 못하면 버리고 새로 만들게 함."""
        try:
            await worker.run(worker.analyzer.forget)
        except BaseException as error:
            self.made -= 1
            self.lost.set()
            worker.discard()
            if not isinstance(error, Exception):
                raise
            LOG.exception('판정 자리를 초기화하지 못해 새로 준비')
        else:
            self._hand_over(worker)

    def close(self):
        """서버를 끝낼 때 비어 있는 자리 정리."""
        while self.ready:
            self.ready.popleft().discard()
