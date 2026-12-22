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
HAND_POINTS = {'left': (15, 19, 21), 'right': (16, 20, 22)}  # wrist, index, thumb
# 눈꼬리, 위 눈꺼풀 두 점, 눈머리, 아래 눈꺼풀 두 점
EYE_POINTS = ((33, 160, 158, 133, 153, 144), (362, 385, 387, 263, 373, 380))
HOLD_SECONDS = 0.8
NEAR_WINDOW_SECONDS = 1.0
NEAR_RATIO = 0.6
MISSING_GRACE_SECONDS = 1.0
TRACK_HANDOFF_SECONDS = 1.5
MAX_SAMPLE_GAP_SECONDS = 0.75
PERSON_CONFIDENCE = 0.35
PERSON_MIN_AREA = 0.05
DARK_BRIGHTNESS = 30
EYES_CLOSED_OPENNESS = 0.1
BOWED_EYES_CLOSED_OPENNESS = 0.06
BOWED_FACE_RATIO = 0.45
HEAD_DOWN_RATIO = 0.05
HIDDEN_HEAD_DOWN_RATIO = 0.12
UNFOCUSED_SECONDS = 3
REFOCUS_SECONDS = 1
UNFOCUSED_RATIO = 0.8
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


class PhoneUseDetector:
    """Decide phone use from hand positions and tracked phone boxes."""

    def __init__(self):
        self.reset()

    def reset(self):
        self.rests = {}  # 추적 번호별로 손이 닿기 전 휴대폰이 놓여 있던 상자
        self.anchors = {}  # 추적 번호별로 손이 가까워진 순간의 손과 휴대폰
        self.seen = {}
        self.samples = deque()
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
        for track, box in phones.items():
            pair = self.nearest_hand(hands, box)
            if track not in self.rests:
                self.rests[track] = self.take_lost_rest(phones) if pair else None
            if pair is None or self.rests[track] is None:
                self.rests[track] = box
            self.seen[track] = now
            if pair is None:
                self.anchors.pop(track, None)
                continue
            near = True
            anchor = self.anchors.get(track)
            if anchor is None or anchor.side != pair.side:
                anchor = self.anchors[track] = pair
            held |= self.left_rest(track, pair) or moved_together(anchor, pair)

        self.samples.append((now, near))
        while now - self.samples[0][0] > NEAR_WINDOW_SECONDS:
            self.samples.popleft()
        if near:
            self.last_near = now
        if self.active:
            # 검출이 잠깐 끊겨도 마지막으로 손 근처에서 본 뒤 1초까지 사용 상태를 유지한다.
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
        for values in (self.rests, self.anchors, self.seen):
            values.pop(track, None)

    def take_lost_rest(self, phones) -> Box | None:
        # 빠르게 집어 들어 추적 번호가 바뀌면 방금 사라진 휴대폰의 원래 자리를 이어받는다.
        lost = [track for track in self.seen if track not in phones]
        if not lost:
            return None
        track = max(lost, key=self.seen.get)
        rest = self.rests[track]
        self.forget(track)
        return rest

    def left_rest(self, track, pair) -> bool:
        rest = HandPhonePair(pair.side, pair.hand, self.rests[track])
        return dist(rest.center, pair.center) > rest.size * 0.4

    @staticmethod
    def nearest_hand(hands, box) -> HandPhonePair | None:
        pairs = [HandPhonePair(side, hand, box) for side, hand in hands.items()]
        pair = min(pairs, key=lambda item: distance_to_box(item.hand, box), default=None)
        if pair and pair.size > 0 and distance_to_box(pair.hand, box) <= max(8, pair.size * 0.25):
            return pair
        return None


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


def person_in_seat(people, landmarks, width, height) -> bool:
    """Accept a YOLO person or a pose that is large enough to be the seated user."""
    if any(
        confidence >= PERSON_CONFIDENCE
        and (right - left) * (bottom - top) >= PERSON_MIN_AREA * width * height
        for confidence, (left, top, right, bottom) in people
    ):
        return True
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
    """Return the lid distance relative to eye width for the wider eye."""
    if not face:
        return None

    def ratio(points):
        outer, top1, top2, inner, bottom2, bottom1 = (
            (face[index].x * width, face[index].y * height) for index in points
        )
        return (dist(top1, bottom1) + dist(top2, bottom2)) / (2 * max(dist(outer, inner), 1))

    return max(ratio(points) for points in EYE_POINTS)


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


def frame_attention(head, openness, bowed=False) -> str | None:
    """Classify one frame. Leaning or resting the chin stays FOCUSED while the eyes are open."""
    # 얼굴이 가려졌으면 손이나 팔에 묻은 자세까지 엎드림으로 본다.
    if head is not None and head <= (HIDDEN_HEAD_DOWN_RATIO if openness is None else HEAD_DOWN_RATIO):
        return 'HEAD_DOWN'
    if openness is not None:
        # 고개를 숙여 필기하면 뜬 눈도 가늘게 보이므로 더 엄격한 기준을 쓴다.
        closed = BOWED_EYES_CLOSED_OPENNESS if bowed else EYES_CLOSED_OPENNESS
        return 'EYES_CLOSED' if openness < closed else 'FOCUSED'
    return None if head is None else 'FOCUSED'


class AttentionDetector:
    """Report head-down or closed eyes only after they last for a few seconds."""

    def __init__(self):
        self.reset()

    def reset(self):
        self.state = 'UNKNOWN'
        self.samples = deque()
        self.last_update = None

    def update(self, observed: str | None, now: float) -> str:
        if self.last_update is not None and now - self.last_update > UNFOCUSED_SECONDS:
            self.reset()
        self.last_update = now
        if observed is None:
            return self.state  # 얼굴과 자세를 모두 놓친 프레임은 직전 판정을 유지한다.
        self.samples.append((now, observed))
        while len(self.samples) > 1 and now - self.samples[1][0] >= UNFOCUSED_SECONDS - 1e-6:
            self.samples.popleft()

        unfocused = [state for _, state in self.samples if state != 'FOCUSED']
        recent = [state for time, state in self.samples if now - time <= REFOCUS_SECONDS + 1e-6]
        if (
            now - self.samples[0][0] >= UNFOCUSED_SECONDS - 1e-6
            and len(unfocused) >= UNFOCUSED_RATIO * len(self.samples)
        ):
            self.state = max(('HEAD_DOWN', 'EYES_CLOSED'), key=unfocused.count)
        elif recent.count('FOCUSED') >= UNFOCUSED_RATIO * len(recent):
            # 눈을 깜빡이거나 잠깐 고개를 든 것과 구분하려고 1초 동안의 비율로 되돌린다.
            if self.state == 'UNKNOWN' or now - self.samples[0][0] >= REFOCUS_SECONDS:
                self.state = 'FOCUSED'
        return self.state


class FrameAnalysis(NamedTuple):
    visible: bool | None  # None이면 어두워서 확인할 수 없다.
    using_phone: bool
    attention: str
    hands: dict[str, Point]
    phones: dict[int, Box]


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
        self.phone_classes = [idx for idx, name in self.model.names.items() if name == 'cell phone']
        if not self.phone_classes:
            raise RuntimeError('The selected YOLO weights have no cell phone class.')
        self.person_class = next(
            (idx for idx, name in self.model.names.items() if name == 'person'), None,
        )
        if self.person_class is None:
            raise RuntimeError('The selected YOLO weights have no person class.')
        # 사람 상자와 섞이지 않도록 휴대폰 검출만 ByteTrack에 넘긴다.
        self.phone_tracks = BYTETracker(
            IterableSimpleNamespace(**YAML.load(check_yaml('bytetrack.yaml'))),
        )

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
                num_faces=1,
            ),
        )
        self.tracker = PhoneUseDetector()
        self.attention = AttentionDetector()
        self.last_timestamp = -1

    def analyze(self, frame, now) -> FrameAnalysis:
        # MediaPipe VIDEO 모드에는 프레임마다 증가하는 밀리초 타임스탬프를 넘긴다.
        timestamp = max(self.last_timestamp + 1, int(now * 1000))
        self.last_timestamp = timestamp
        rgb = self.cv2.cvtColor(frame, self.cv2.COLOR_BGR2RGB)
        image = self.mp.Image(image_format=self.mp.ImageFormat.SRGB, data=rgb)
        result = self.pose.detect_for_video(image, timestamp)
        landmarks = result.pose_landmarks[0] if result.pose_landmarks else []
        faces = self.face.detect_for_video(image, timestamp).face_landmarks
        height, width = frame.shape[:2]
        # 손 좌표를 픽셀 단위로 바꿔 YOLO가 찾은 휴대폰 상자와 비교한다.
        hands = hand_centers(landmarks, width, height) if landmarks else {}
        # ByteTrack은 새 휴대폰을 0.25부터 추적하고, 0.1까지 낮아진 검출은 기존 추적을 잇는 데만 쓴다.
        detected = self.model.predict(
            frame, classes=[self.person_class, *self.phone_classes], conf=0.1, imgsz=640,
            save=False, verbose=False,
        )[0].boxes.cpu().numpy()
        is_person = detected.cls == self.person_class
        people = list(zip(detected.conf[is_person].tolist(), detected.xyxy[is_person].tolist()))
        phones = {
            int(track[4]): tuple(float(value) for value in track[:4])
            for track in self.phone_tracks.update(detected[~is_person], frame)
        }
        visible = person_in_seat(people, landmarks, width, height)
        if not visible and frame.mean() < DARK_BRIGHTNESS:
            visible = None  # 어두운 화면에서는 자리 비움인지 구분할 수 없다.
        observed = None
        if visible:
            face = faces[0] if faces else None
            observed = frame_attention(
                head_height(landmarks, people, height),
                eye_openness(face, width, height),
                face_is_bowed(face),
            )
        return FrameAnalysis(
            visible, self.tracker.update(hands, phones, now), self.attention.update(observed, now),
            hands, phones,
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
