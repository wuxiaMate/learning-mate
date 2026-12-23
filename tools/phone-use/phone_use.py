"""Preview phone use locally using MediaPipe Pose and a YOLO phone detector."""

import argparse
from collections import deque
from dataclasses import dataclass
from math import dist, hypot, isfinite
from pathlib import Path
from tempfile import NamedTemporaryFile
from time import monotonic
from typing import NamedTuple
from urllib.request import urlopen


POSE_URL = (
    'https://storage.googleapis.com/mediapipe-models/pose_landmarker/'
    'pose_landmarker_lite/float16/1/pose_landmarker_lite.task'
)
FACE_URL = (
    'https://storage.googleapis.com/mediapipe-models/face_landmarker/'
    'face_landmarker/float16/1/face_landmarker.task'
)
YOLO_URL = 'https://github.com/ultralytics/assets/releases/download/v0.0.0/yolov8n.pt'
PHONE_NAMES = ('cell phone', 'remote')  # YOLO가 손에 든 휴대폰 뒷면을 리모컨으로 보기도 한다.
PHONE_TRACK_CONFIDENCE = 0.15
FAR_PHONE_CONFIDENCE = 0.35
PHONE_HAND_REACH = 0.6
PHONE_KEEP_REACH = 0.8
PHONE_MIN_SIZE = 0.12
HAND_POINTS = {'left': (15, 19, 21), 'right': (16, 20, 22)}  # wrist, index, thumb
# 눈꼬리, 위 눈꺼풀 두 점, 눈머리, 아래 눈꺼풀 두 점
EYE_POINTS = ((33, 160, 158, 133, 153, 144), (362, 385, 387, 263, 373, 380))
HOLD_SECONDS = 0.8
NEAR_WINDOW_SECONDS = 1.0
NEAR_RATIO = 0.6
MISSING_GRACE_SECONDS = 3.0
TRACK_HANDOFF_SECONDS = 1.5
GRIP_SECONDS = 1.5
GRIP_RATIO = 0.8
REST_CONFIRM_SECONDS = 1.0
MAX_SAMPLE_GAP_SECONDS = 0.75
PERSON_CONFIDENCE = 0.35
PERSON_MIN_AREA = 0.05
OWNER_GAP_SECONDS = 2
OWNER_SWITCH_SECONDS = 2
DARK_BRIGHTNESS = 30
COVERED_DETAIL = 0.04
EYES_CLOSED_OPENNESS = 0.1
BOWED_EYES_CLOSED_OPENNESS = 0.06
EYES_REOPENED_SCALE = 1.5
SIDE_EYE_WIDTH = 0.6
BOWED_FACE_RATIO = 0.45
HEAD_DOWN_RATIO = 0.05
HIDDEN_HEAD_DOWN_RATIO = 0.12
ATTENTION_SECONDS = 1
ATTENTION_RATIO = 0.8
ATTENTION_GAP_SECONDS = 3
WINDOW_TITLE = 'LearningMate phone-use preview'

Point = tuple[float, float]
Box = tuple[float, float, float, float]


@dataclass(frozen=True)
class HandPhonePair:
    side: str
    hand: Point
    box: Box

    @property
    def center(self) -> Point:
        left, top, right, bottom = self.box
        return (left + right) / 2, (top + bottom) / 2

    @property
    def size(self) -> float:
        left, top, right, bottom = self.box
        return hypot(right - left, bottom - top)


def hand_centers(landmarks, width, height) -> dict[str, Point]:
    hands = {}
    for side, indices in HAND_POINTS.items():
        points = [
            point for index in indices
            if ((point := landmarks[index]).visibility or 0) >= 0.5
            and 0 <= point.x <= 1 and 0 <= point.y <= 1
        ]
        if points:
            hands[side] = (
                width * sum(point.x for point in points) / len(points),
                height * sum(point.y for point in points) / len(points),
            )
    return hands


def distance_to_box(point: Point, box: Box) -> float:
    x, y = point
    left, top, right, bottom = box
    return hypot(max(left - x, x - right, 0), max(top - y, y - bottom, 0))


def moved_together(start: HandPhonePair, current: HandPhonePair) -> bool:
    phone_dx = current.center[0] - start.center[0]
    phone_dy = current.center[1] - start.center[1]
    hand_dx = current.hand[0] - start.hand[0]
    hand_dy = current.hand[1] - start.hand[1]
    phone_motion = hypot(phone_dx, phone_dy)
    hand_motion = hypot(hand_dx, hand_dy)
    if phone_motion < max(6, start.size * 0.15) or hand_motion < 4:
        return False
    similarity = (phone_dx * hand_dx + phone_dy * hand_dy) / (phone_motion * hand_motion)
    return similarity >= 0.7 and 0.4 <= hand_motion / phone_motion <= 2.5


def holds_from_below(pair: HandPhonePair) -> bool:
    """Tell a raised phone, held by its lower part, from a phone lying in front of the hand."""
    left, top, right, bottom = pair.box
    return (
        pair.hand[1] - pair.center[1] >= 0.2 * (bottom - top)
        and abs(pair.hand[0] - pair.center[0]) <= 0.8 * (right - left)
    )


class PhoneUseDetector:
    """Decide phone use from hand positions and tracked phone boxes."""

    def __init__(self):
        self.reset()

    def reset(self):
        self.rests = {}  # 추적 번호별로 손이 닿기 전 휴대폰이 놓여 있던 상자
        self.anchors = {}  # 추적 번호별로 손이 가까워진 순간의 손과 휴대폰
        self.seen = {}
        self.free_since = {}  # 두 손이 모두 떨어져 있는 것을 확인하기 시작한 시각
        self.on_desk = set()  # 손 없이 놓여 있던 것이 확인된 추적 번호
        self.grasps = {}  # 사용 중인 휴대폰을 마지막으로 쥔 순간의 손과 휴대폰
        self.samples = deque()
        self.grips = deque()
        self.last_update = None
        self.last_near = None
        self.active = False

    def update(self, hands: dict[str, Point], phones: dict[int, Box], now: float) -> bool:
        if self.last_update is not None and now - self.last_update > MAX_SAMPLE_GAP_SECONDS:
            self.reset()
        self.last_update = now
        for track in [key for key, seen in self.seen.items() if now - seen > TRACK_HANDOFF_SECONDS]:
            self.forget(track)

        near = False
        held = False
        grip = False
        for track, box in phones.items():
            pair = self.nearest_hand(hands, box)
            if track not in self.rests:
                self.rests[track] = self.take_lost_rest(track, phones) if pair else None
            if pair is None or self.rests[track] is None:
                self.rests[track] = box
            self.seen[track] = now
            near |= self.still_grasped(track, pair, hands, box)
            if pair is None:
                self.anchors.pop(track, None)
                if len(hands) < len(HAND_POINTS):
                    self.free_since.pop(track, None)  # 안 보이는 손이 들고 있을 수 있다.
                elif now - self.free_since.setdefault(track, now) >= REST_CONFIRM_SECONDS:
                    self.on_desk.add(track)
                continue
            self.free_since.pop(track, None)
            anchor = self.anchors.get(track)
            if anchor is None or anchor.side != pair.side:
                anchor = self.anchors[track] = pair
            left_rest = self.left_rest(track, pair)
            held |= left_rest or moved_together(anchor, pair)
            grip |= holds_from_below(pair) and (left_rest or track not in self.on_desk)

        # 처음부터 들고 있어 움직임을 못 본 휴대폰은 받쳐 든 자세가 이어지는지로 확인한다.
        self.grips.append((now, grip))
        while len(self.grips) > 1 and now - self.grips[1][0] >= GRIP_SECONDS - 1e-6:
            self.grips.popleft()
        held |= (
            grip and now - self.grips[0][0] >= GRIP_SECONDS - 1e-6
            and sum(sample for _, sample in self.grips) >= GRIP_RATIO * len(self.grips)
        )

        self.samples.append((now, near))
        while now - self.samples[0][0] > NEAR_WINDOW_SECONDS:
            self.samples.popleft()
        if near:
            self.last_near = now
        if self.active:
            # 검출이 잠깐 끊겨도 마지막으로 손 근처에서 본 뒤 3초까지 사용 상태를 유지한다.
            self.active = now - self.last_near <= MISSING_GRACE_SECONDS
        elif held:
            # 옆으로 잠깐 치우는 동작을 거르도록 손이 가까워진 시점부터 시간을 잰다.
            near_times = [time for time, sample in self.samples if sample]
            self.active = (
                now - near_times[0] >= HOLD_SECONDS - 1e-6
                and len(near_times) >= NEAR_RATIO * len(self.samples)
            )
        return self.active

    def forget(self, track):
        for values in (self.rests, self.anchors, self.seen, self.free_since, self.grasps):
            values.pop(track, None)
        self.on_desk.discard(track)

    def take_lost_rest(self, new_track, phones) -> Box | None:
        # 빠르게 집어 들어 추적 번호가 바뀌면 방금 사라진 휴대폰의 원래 자리를 이어받는다.
        lost = [track for track in self.seen if track not in phones]
        if not lost:
            return None
        track = max(lost, key=self.seen.get)
        rest = self.rests[track]
        if track in self.on_desk:
            self.on_desk.add(new_track)
        self.forget(track)
        return rest

    def left_rest(self, track, pair) -> bool:
        rest = HandPhonePair(pair.side, pair.hand, self.rests[track])
        return dist(rest.center, pair.center) > rest.size * 0.4

    def still_grasped(self, track, pair, hands, box) -> bool:
        """Return whether the phone is at hand, allowing more distance while it is in use."""
        if not self.active:
            self.grasps.pop(track, None)
            return pair is not None
        # 쥔 손이 휴대폰을 가리면 상자가 윗부분만 잡혀 손과 떨어져 보인다.
        loose = pair or self.nearest_hand(hands, box, PHONE_KEEP_REACH)
        if loose is None:
            return False
        grasp = self.grasps.setdefault(track, loose)
        if dist(grasp.center, loose.center) > loose.size * 0.15:
            self.grasps[track] = loose  # 휴대폰이 움직였으면 아직 손에 있다.
            return True
        # 휴대폰은 그대로인데 손만 멀어졌으면 내려놓은 것이다.
        hand = hands.get(grasp.side)
        return hand is not None and dist(grasp.hand, hand) <= loose.size * 0.4

    @staticmethod
    def nearest_hand(hands, box, loose_reach=0) -> HandPhonePair | None:
        pairs = [HandPhonePair(side, hand, box) for side, hand in hands.items()]
        pair = min(pairs, key=lambda item: distance_to_box(item.hand, box), default=None)
        if pair is None or pair.size == 0:
            return None
        # 받쳐 든 손은 휴대폰 아래로 조금 떨어져 보이므로 거리를 더 허용한다.
        reach = max(loose_reach, 0.35 if holds_from_below(pair) else 0.25)
        return pair if distance_to_box(pair.hand, box) <= max(8, pair.size * reach) else None


def load_asset(cache: Path, url: str) -> Path:
    target = cache / url.rsplit('/', 1)[-1]
    if not target.is_file():
        cache.mkdir(parents=True, exist_ok=True)
        print(f'Downloading {target.name} ...', flush=True)
        with urlopen(url, timeout=30) as response:
            data = response.read()
        with NamedTemporaryFile(dir=cache, delete=False) as output:
            temporary = Path(output.name)
        try:
            temporary.write_bytes(data)
            temporary.replace(target)
        finally:
            temporary.unlink(missing_ok=True)
    return target


def is_phone_candidate(name, confidence, box, hands, people) -> bool:
    """Trust weak detections only next to a hand so background objects are not tracked."""
    left, top, right, bottom = box
    size = hypot(right - left, bottom - top)
    if people:
        _, (person_left, _, person_right, _) = max(people)
        if size < PHONE_MIN_SIZE * (person_right - person_left):
            return False  # 사람에 비해 너무 작으면 뒤쪽 배경에 있는 물체다.
    if any(distance_to_box(hand, box) <= PHONE_HAND_REACH * size for hand in hands.values()):
        return True
    return name == 'cell phone' and confidence >= FAR_PHONE_CONFIDENCE


def overlap(first: Box, second: Box) -> float:
    """Return the intersection over union of two boxes."""
    width = min(first[2], second[2]) - max(first[0], second[0])
    height = min(first[3], second[3]) - max(first[1], second[1])
    if width <= 0 or height <= 0:
        return 0
    areas = sum((box[2] - box[0]) * (box[3] - box[1]) for box in (first, second))
    return width * height / (areas - width * height)


def landmark_box(landmarks, width, height) -> Box:
    xs = [min(max(point.x, 0), 1) * width for point in landmarks]
    ys = [min(max(point.y, 0), 1) * height for point in landmarks]
    return min(xs), min(ys), max(xs), max(ys)


class SeatOwner:
    """Follow the person at the desk and ignore smaller people in the background."""

    def __init__(self):
        self.box = None
        self.width = None  # 자리 주인의 평소 상자 너비. 뒤쪽 사람과 구분하는 기준이다.
        self.last_seen = None
        self.last_confident = None  # 신뢰도가 충분한 사람 상자를 마지막으로 본 시각
        self.larger_since = None

    def select(self, people, frame_area, now):
        """Return the owner's (confidence, box), or None while the owner is away."""
        people = [
            person for person in people
            if (person[1][2] - person[1][0]) * (person[1][3] - person[1][1]) >= PERSON_MIN_AREA * frame_area
        ]
        confident = [person for person in people if person[0] >= PERSON_CONFIDENCE]
        largest = max(confident, key=lambda person: self.width_of(person[1]), default=None)
        owner = None
        if self.width is None:
            owner = largest
        else:
            if now - self.last_seen <= OWNER_GAP_SECONDS:
                owner = max(people, key=lambda person: overlap(person[1], self.box), default=None)
                if owner and not (
                    overlap(owner[1], self.box) >= 0.3
                    and self.width_of(owner[1]) >= 0.4 * self.width
                ):
                    owner = None
            if owner is None and largest and self.is_returning(largest[1]):
                owner = largest
        owner = self.switch_to_larger(owner, largest, now)
        if owner:
            self.follow(owner[1], now)
            if owner[0] >= PERSON_CONFIDENCE:
                self.last_confident = now
        return owner

    @staticmethod
    def width_of(box):
        return box[2] - box[0]

    def is_returning(self, box) -> bool:
        width = self.width_of(box)
        moved = abs(box[0] + box[2] - self.box[0] - self.box[2]) / 2
        # 자리를 옮겨 앉았으면 크기로만 확인한다.
        return width >= 0.8 * self.width or (width >= 0.5 * self.width and moved <= 0.5 * self.width)

    def switch_to_larger(self, owner, largest, now):
        # 뒷사람을 먼저 자리 주인으로 골랐어도 앞에 앉은 사람이 계속 보이면 바꾼다.
        if not owner or self.width_of(largest[1] if largest else owner[1]) < 1.3 * self.width_of(owner[1]):
            self.larger_since = None
            return owner
        if self.larger_since is None:
            self.larger_since = now
        if now - self.larger_since < OWNER_SWITCH_SECONDS:
            return owner
        self.larger_since = None
        self.width = None
        return largest

    def missed_box(self, poses, width, height):
        """Return where to look for the owner's pose when YOLO missed the person."""
        if self.width is None:
            boxes = [landmark_box(pose, width, height) for pose in poses]
            return max(boxes, key=self.width_of, default=None)
        for pose in poses:
            box = landmark_box(pose, width, height)
            if self.width_of(box) >= 0.4 * self.width and overlap(box, self.box) >= 0.3:
                return self.box
        return None

    def recently_seen(self, now) -> bool:
        return self.last_confident is not None and now - self.last_confident <= OWNER_GAP_SECONDS

    def follow(self, box, now):
        width = self.width_of(box)
        if self.width is None:
            self.width = width
        else:
            # 카메라에 잠깐 다가간 크기가 기준이 되지 않도록 천천히 따라간다.
            self.width += (width - self.width) * min(1, (now - self.last_seen) / 10)
        self.box = box
        self.last_seen = now


def hide_others(frame, people, owner, head):
    """Blank people behind the owner so pose and face tracking cannot jump to them."""
    others = [
        box for confidence, box in people
        if confidence >= 0.25 and box != owner and overlap(box, owner) < 0.5
        and box[2] - box[0] < owner[2] - owner[0]
    ]
    if not others:
        return frame
    hidden = frame.copy()
    for box in others:
        left, top, right, bottom = (max(0, int(value)) for value in box)
        hidden[top:bottom, left:right] = 127
    # 겹친 부분에서 자리 주인의 몸은 되살리고, 머리 옆으로 보이는 뒷사람만 가린다.
    left, top, right, bottom = (max(0, int(value)) for value in owner)
    if head is None:
        hidden[top:bottom, left:right] = frame[top:bottom, left:right]
        return hidden
    head_left, head_right, shoulder = (max(0, int(value)) for value in head)
    body = max(top, shoulder)
    hidden[body:bottom, left:right] = frame[body:bottom, left:right]
    hidden[top:body, head_left:head_right] = frame[top:body, head_left:head_right]
    return hidden


def head_area(landmarks, width, height):
    """Return the left, right and shoulder line around the owner's head."""
    if not landmarks:
        return None
    nose = landmarks[0].x * width
    reach = max(0.6 * abs(landmarks[11].x - landmarks[12].x), 0.1) * width
    return nose - reach, nose + reach, min(landmarks[11].y, landmarks[12].y) * height


def owner_pose(poses, owner, width, height):
    """Choose the pose that fills the owner's box instead of a small one behind it."""
    if owner is None:
        return []
    best = max(poses, key=lambda pose: overlap(landmark_box(pose, width, height), owner), default=None)
    return best if best and overlap(landmark_box(best, width, height), owner) >= 0.2 else []


def owner_face(faces, landmarks, owner, width, height):
    """Choose the owner's face; a face behind a lowered head must not be used instead."""
    if owner is None:
        return None
    best = None
    best_width = 0.12 * (owner[2] - owner[0])
    for face in faces:
        left, top, right, bottom = landmark_box(face, width, height)
        x, y = (left + right) / 2, (top + bottom) / 2
        if not (owner[0] <= x <= owner[2] and owner[1] <= y <= owner[3]) or right - left < best_width:
            continue
        if landmarks and dist((x, y), (landmarks[0].x * width, landmarks[0].y * height)) > right - left:
            continue
        best, best_width = face, right - left
    return best


def person_in_seat(people, landmarks, width, height, pose_trusted=True) -> bool:
    """Accept a YOLO person, or a large enough pose while it can be trusted.

    의자에 걸린 옷에서도 관절이 잡히므로, 자세만으로는 방금까지 사람이 보였을 때만 인정한다.
    """
    if any(
        confidence >= PERSON_CONFIDENCE
        and (right - left) * (bottom - top) >= PERSON_MIN_AREA * width * height
        for confidence, (left, top, right, bottom) in people
    ):
        return True
    if not pose_trusted:
        return False
    points = [
        point for point in landmarks
        if (point.visibility or 0) >= 0.5 and 0 <= point.x <= 1 and 0 <= point.y <= 1
    ]
    if not points:
        return False
    xs = [point.x for point in points]
    ys = [point.y for point in points]
    return (max(xs) - min(xs)) * (max(ys) - min(ys)) >= PERSON_MIN_AREA


def eye_openness(face, width, height) -> float | None:
    """Return the lid distance relative to eye width for the more open eye."""
    if not face:
        return None

    def measure(points):
        outer, top1, top2, inner, bottom2, bottom1 = (
            (face[index].x * width, face[index].y * height) for index in points
        )
        eye_width = max(dist(outer, inner), 1)
        return eye_width, (dist(top1, bottom1) + dist(top2, bottom2)) / (2 * eye_width)

    eyes = [measure(points) for points in EYE_POINTS]
    widest = max(eye_width for eye_width, _ in eyes)
    # 옆얼굴의 먼 쪽 눈은 좁게 찌그러져 감아도 뜬 것처럼 측정되므로 뺀다.
    return max(openness for eye_width, openness in eyes if eye_width >= SIDE_EYE_WIDTH * widest)


def face_is_bowed(face) -> bool:
    """Tell a face bent over a desk by how close the nose tip gets to the chin."""
    if not face:
        return False
    eyes = (face[33].y + face[263].y) / 2
    chin = face[152].y - eyes
    return chin > 0 and (face[1].y - eyes) / chin > BOWED_FACE_RATIO


def head_height(landmarks, people, height) -> float | None:
    """Return how far the nose is above the shoulders relative to the person's box width."""
    if not landmarks or not people:
        return None
    _, (left, _, right, _) = max(people)
    shoulders = (landmarks[11].y + landmarks[12].y) / 2
    return (shoulders - landmarks[0].y) * height / max(right - left, 1)


def frame_attention(head, openness, bowed=False, eyes_were_closed=False) -> str:
    """Classify one frame. Leaning or resting the chin stays FOCUSED while the eyes are open."""
    # 얼굴이 가려졌으면 손이나 팔에 묻은 자세까지 엎드림으로 본다.
    if head is not None and head <= (HIDDEN_HEAD_DOWN_RATIO if openness is None else HEAD_DOWN_RATIO):
        return 'HEAD_DOWN'
    if openness is None:
        return 'FACE_HIDDEN'  # 뒤돌거나 얼굴을 묻어 눈을 확인할 수 없다.
    # 고개를 숙여 필기하면 뜬 눈도 가늘게 보이므로 더 엄격한 기준을 쓴다.
    closed = BOWED_EYES_CLOSED_OPENNESS if bowed else EYES_CLOSED_OPENNESS
    if eyes_were_closed:
        closed *= EYES_REOPENED_SCALE  # 감은 눈의 값이 기준 근처에서 흔들려도 뜬 것으로 보지 않는다.
    return 'EYES_CLOSED' if openness < closed else 'FOCUSED'


class AttentionDetector:
    """Recognize head-down, closed eyes or a hidden face once it lasts about a second."""

    def __init__(self):
        self.reset()

    def reset(self):
        self.state = 'UNKNOWN'
        self.samples = deque()
        self.last_update = None

    def update(self, observed: str | None, now: float) -> str:
        if self.last_update is not None and now - self.last_update > ATTENTION_GAP_SECONDS:
            self.reset()
        self.last_update = now
        if observed is None:
            # 사람이 1초 넘게 보이지 않으면 직전 상태를 이어 가지 않는다.
            if self.samples and now - self.samples[-1][0] > ATTENTION_SECONDS:
                self.state = 'UNKNOWN'
                self.samples.clear()
            return self.state
        if observed == 'FACE_HIDDEN' and self.state == 'HEAD_DOWN':
            observed = 'HEAD_DOWN'  # 엎드린 채 얼굴을 묻으면 고개를 들 때까지 엎드림이다.
        self.samples.append((now, observed))
        while len(self.samples) > 1 and now - self.samples[1][0] >= ATTENTION_SECONDS - 1e-6:
            self.samples.popleft()

        states = [state for _, state in self.samples]
        focused = states.count('FOCUSED')
        if self.state == 'UNKNOWN' and observed == 'FOCUSED':
            self.state = 'FOCUSED'
        elif len(states) >= 2 and now - self.samples[0][0] >= ATTENTION_SECONDS - 1e-6:
            # 눈을 깜빡이거나 잠깐 고개를 든 것과 구분하려고 1초 동안의 비율로 바꾼다.
            if focused >= ATTENTION_RATIO * len(states):
                self.state = 'FOCUSED'
            elif len(states) - focused >= ATTENTION_RATIO * len(states):
                self.state = max(('HEAD_DOWN', 'EYES_CLOSED', 'FACE_HIDDEN'), key=states.count)
        return self.state


def blocked_reason(cv2, frame):
    """사람을 찾을 수 없는 화면이면 이유를, 아니면 None을 반환한다.

    1. 밝기가 낮으면 LOW_LIGHT
    2. 줄이고 흐려서 카메라 잡음을 없앤 뒤 윤곽의 양 측정 (벽에 옅은 선만 있어도 기준의 두 배 이상)
    3. 밝은데 윤곽이 거의 없으면 손이나 덮개로 가린 OCCLUDED
    """
    if frame.mean() < DARK_BRIGHTNESS:
        return 'LOW_LIGHT'
    small = cv2.resize(cv2.cvtColor(frame, cv2.COLOR_BGR2GRAY), (160, 90), interpolation=cv2.INTER_AREA)
    smooth = cv2.GaussianBlur(small.astype('float32'), (0, 0), 2)
    if cv2.Laplacian(smooth, cv2.CV_32F).var() < COVERED_DETAIL:
        return 'OCCLUDED'
    return None


class FrameAnalysis(NamedTuple):
    visible: bool | None  # None이면 어둡거나 가려져서 확인할 수 없다.
    using_phone: bool
    attention: str
    hands: dict[str, Point]
    phones: dict[int, Box]
    owner: Box | None = None  # 판정 대상으로 고른 사람
    blocked: str | None = None  # visible이 None인 이유 (LOW_LIGHT, OCCLUDED)


class FrameAnalyzer:
    """MediaPipe and YOLO inference for one sequential video stream."""

    def __init__(self, cache, pose_model=None, weights=None):
        import cv2
        import mediapipe as mp
        from ultralytics import YOLO
        from ultralytics.trackers.byte_tracker import BYTETracker
        from ultralytics.utils import YAML, IterableSimpleNamespace
        from ultralytics.utils.checks import check_yaml

        self.cv2 = cv2
        self.mp = mp
        pose_path = pose_model or load_asset(cache, POSE_URL)
        weights_path = weights or load_asset(cache, YOLO_URL)
        self.model = YOLO(str(weights_path))
        self.phone_classes = [idx for idx, name in self.model.names.items() if name in PHONE_NAMES]
        if 'cell phone' not in self.model.names.values():
            raise RuntimeError('The selected YOLO weights have no cell phone class.')
        self.person_class = next(
            (idx for idx, name in self.model.names.items() if name == 'person'), None,
        )
        if self.person_class is None:
            raise RuntimeError('The selected YOLO weights have no person class.')
        # 사람 상자와 섞이지 않도록 휴대폰 검출만 ByteTrack에 넘긴다.
        settings = YAML.load(check_yaml('bytetrack.yaml'))
        settings.update(
            track_high_thresh=PHONE_TRACK_CONFIDENCE, new_track_thresh=PHONE_TRACK_CONFIDENCE,
            match_thresh=0.9,
        )
        self.phone_tracks = BYTETracker(IterableSimpleNamespace(**settings))

        options = mp.tasks.vision.PoseLandmarkerOptions(
            base_options=mp.tasks.BaseOptions(model_asset_path=str(pose_path)),
            running_mode=mp.tasks.vision.RunningMode.VIDEO,
            num_poses=1,
        )
        self.pose = mp.tasks.vision.PoseLandmarker.create_from_options(options)
        self.face = mp.tasks.vision.FaceLandmarker.create_from_options(
            mp.tasks.vision.FaceLandmarkerOptions(
                base_options=mp.tasks.BaseOptions(model_asset_path=str(load_asset(cache, FACE_URL))),
                running_mode=mp.tasks.vision.RunningMode.VIDEO,
                num_faces=1,  # 둘 이상이면 눈 좌표 보정이 꺼져 눈 감음을 놓친다.
            ),
        )
        self.owner = SeatOwner()
        self.head = None
        self.tracker = PhoneUseDetector()
        self.attention = AttentionDetector()
        self.last_timestamp = -1

    def analyze(self, frame, now) -> FrameAnalysis:
        # MediaPipe VIDEO 모드에는 프레임마다 증가하는 밀리초 타임스탬프를 넘긴다.
        timestamp = max(self.last_timestamp + 1, int(now * 1000))
        self.last_timestamp = timestamp
        height, width = frame.shape[:2]
        # ByteTrack은 새 휴대폰을 0.15부터 추적하고, 0.1까지 낮아진 검출은 기존 추적을 잇는 데만 쓴다.
        detected = self.model.predict(
            frame, classes=[self.person_class, *self.phone_classes], conf=0.1, imgsz=640,
            save=False, verbose=False,
        )[0].boxes.cpu().numpy()
        is_person = detected.cls == self.person_class
        people = list(zip(detected.conf[is_person].tolist(), detected.xyxy[is_person].tolist()))
        # 뒤에 다른 사람이 보여도 자세, 얼굴, 손은 자리 주인의 것만 사용한다.
        owner = self.owner.select(people, width * height, now)
        view = hide_others(frame, people, owner[1], self.head) if owner else frame
        rgb = self.cv2.cvtColor(view, self.cv2.COLOR_BGR2RGB)
        image = self.mp.Image(image_format=self.mp.ImageFormat.SRGB, data=rgb)
        poses = self.pose.detect_for_video(image, timestamp).pose_landmarks
        faces = self.face.detect_for_video(image, timestamp).face_landmarks
        people = [owner] if owner else []
        owner_box = owner[1] if owner else self.owner.missed_box(poses, width, height)
        landmarks = owner_pose(poses, owner_box, width, height)
        self.head = head_area(landmarks, width, height)
        # 손 좌표를 픽셀 단위로 바꿔 YOLO가 찾은 휴대폰 상자와 비교한다.
        hands = hand_centers(landmarks, width, height) if landmarks else {}
        candidates = [
            not person and is_phone_candidate(
                self.model.names[int(kind)], confidence, box, hands, people,
            )
            for person, kind, confidence, box in zip(
                is_person, detected.cls, detected.conf.tolist(), detected.xyxy.tolist(),
            )
        ]
        phones = {
            int(track[4]): tuple(float(value) for value in track[:4])
            for track in self.phone_tracks.update(detected[candidates], frame)
        }
        face = owner_face(faces, landmarks, owner_box, width, height)
        visible = person_in_seat(
            people, landmarks, width, height, face is not None or self.owner.recently_seen(now),
        )
        blocked = None if visible else blocked_reason(self.cv2, frame)
        if blocked:
            visible = None  # 어둡거나 가려진 화면에서는 자리 비움인지 구분할 수 없다.
        observed = None
        if visible:
            observed = frame_attention(
                head_height(landmarks, people, height),
                eye_openness(face, width, height),
                face_is_bowed(face),
                self.attention.state == 'EYES_CLOSED',
            )
        return FrameAnalysis(
            visible, self.tracker.update(hands, phones, now), self.attention.update(observed, now),
            hands, phones, owner_box, blocked,
        )

    def close(self):
        self.pose.close()
        self.face.close()


def run(args):
    import cv2

    source = int(args.source) if args.source.isdecimal() else args.source
    capture = cv2.VideoCapture(source)
    if not capture.isOpened():
        capture.release()
        raise RuntimeError(f'Cannot open camera or video: {args.source}')

    frames = 0
    analyzer = None
    try:
        analyzer = FrameAnalyzer(args.cache, args.pose_model, args.weights)
        fps = capture.get(cv2.CAP_PROP_FPS)
        if not isfinite(fps) or fps <= 0:
            fps = 30
        previous_status = None
        camera_start = monotonic()

        while True:
            ok, frame = capture.read()
            if not ok:
                if isinstance(source, int) or frames == 0:
                    raise RuntimeError('Could not read a frame from the camera or video.')
                break
            now = monotonic() - camera_start if isinstance(source, int) else frames / fps
            frames += 1
            result = analyzer.analyze(frame, now)
            hands, phones = result.hands, result.phones
            status = 'Phone use detected' if result.using_phone else 'No phone use detected'
            status += f' | {result.attention}'

            if status != previous_status:
                print(f'{now:.2f}s {status}', flush=True)
                previous_status = status
            if args.headless:
                continue

            if result.owner:
                left, top, right, bottom = (int(value) for value in result.owner)
                cv2.rectangle(frame, (left, top), (right, bottom), (230, 160, 80), 1)
            for track, (left, top, right, bottom) in phones.items():
                cv2.rectangle(
                    frame, (int(left), int(top)), (int(right), int(bottom)), (60, 210, 250), 2,
                )
                cv2.putText(
                    frame, f'#{track}', (int(left), max(15, int(top) - 6)),
                    cv2.FONT_HERSHEY_SIMPLEX, 0.6, (60, 210, 250), 2,
                )
            for x, y in hands.values():
                cv2.circle(frame, (int(x), int(y)), 5, (80, 230, 90), -1)
            cv2.putText(frame, status, (12, 30), cv2.FONT_HERSHEY_SIMPLEX, 0.7, (60, 230, 90), 2)
            cv2.imshow(WINDOW_TITLE, frame)
            key = cv2.waitKey(1) & 0xFF
            if key in (27, ord('q')) or cv2.getWindowProperty(WINDOW_TITLE, cv2.WND_PROP_VISIBLE) < 1:
                break
    finally:
        capture.release()
        if analyzer:
            analyzer.close()
        if not args.headless:
            cv2.destroyAllWindows()

    print(f'Processed {frames} frames.')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--source', default='0', help='Camera index or local video path')
    parser.add_argument('--weights', type=Path, help='YOLO weights containing the cell phone class')
    parser.add_argument('--pose-model', type=Path, help='MediaPipe Pose Landmarker task file')
    parser.add_argument('--cache', type=Path, default=Path.home() / '.cache' / 'learning-mate' / 'phone-use')
    parser.add_argument('--headless', action='store_true', help='Print detection changes without a window')
    try:
        run(parser.parse_args())
    except (ImportError, OSError, RuntimeError) as error:
        parser.exit(1, f'{error}\n')
    except KeyboardInterrupt:
        parser.exit(130)


if __name__ == '__main__':
    main()
