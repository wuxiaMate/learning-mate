"""Preview phone use locally using MediaPipe Pose and a YOLO phone detector."""

import argparse
from dataclasses import dataclass
from math import dist, hypot, isfinite
from pathlib import Path
from tempfile import NamedTemporaryFile
from time import monotonic
from urllib.request import urlopen


POSE_URL = (
    'https://storage.googleapis.com/mediapipe-models/pose_landmarker/'
    'pose_landmarker_lite/float16/1/pose_landmarker_lite.task'
)
YOLO_URL = 'https://github.com/ultralytics/assets/releases/download/v0.0.0/yolov8n.pt'
HAND_POINTS = {'left': (15, 19, 21), 'right': (16, 20, 22)}  # wrist, index, thumb
HOLD_SECONDS = 0.8
MISSING_GRACE_SECONDS = 0.45
MAX_SAMPLE_GAP_SECONDS = 0.75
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


def same_pair(previous: HandPhonePair, current: HandPhonePair) -> bool:
    if previous.side != current.side:
        return False
    if not 0.5 <= current.size / previous.size <= 2:
        return False
    return dist(previous.center, current.center) <= max(20, previous.size * 0.65)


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
    def __init__(self):
        self.reset()

    def reset(self):
        self.previous = None
        self.anchor = None
        self.near_since = None
        self.last_seen = None
        self.missing_since = None
        self.motion_confirmed = False
        self.active = False

    def update(self, hands: dict[str, Point], boxes: list[Box], now: float) -> bool:
        candidates = []
        for side, hand in hands.items():
            for box in boxes:
                pair = HandPhonePair(side, hand, box)
                gap = distance_to_box(hand, box)
                if pair.size > 0 and gap <= max(8, pair.size * 0.22):
                    candidates.append((gap / pair.size, pair))

        stale_pair = self.last_seen is not None and now - self.last_seen > MAX_SAMPLE_GAP_SECONDS
        missing_too_long = (
            self.missing_since is not None and now - self.missing_since >= MISSING_GRACE_SECONDS
        )
        if stale_pair or missing_too_long:
            self.reset()

        if not candidates:
            if not self.active:
                self.reset()
            elif self.missing_since is None:
                self.missing_since = now
            return self.active

        matching = [
            item for item in candidates if self.previous and same_pair(self.previous, item[1])
        ]
        _, current = min(matching or candidates, key=lambda item: item[0])
        if not matching:
            self.anchor = current
            self.near_since = now
            self.motion_confirmed = False
            self.active = False

        self.motion_confirmed |= moved_together(self.anchor, current)
        self.previous = current
        self.last_seen = now
        self.missing_since = None
        if self.motion_confirmed and now - self.near_since >= HOLD_SECONDS:
            self.active = True
        return self.active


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


def has_visible_upper_body(landmarks):
    if not landmarks:
        return False

    def visible(index):
        point = landmarks[index]
        return (point.visibility or 0) >= 0.5 and 0 <= point.x <= 1 and 0 <= point.y <= 1

    return any(
        visible(shoulder) and (visible(0) or visible(ear) or visible(elbow))
        for ear, shoulder, elbow in ((7, 11, 13), (8, 12, 14))
    )


class FrameAnalyzer:
    """MediaPipe and YOLO inference for one sequential video stream."""

    def __init__(self, cache, pose_model=None, weights=None):
        import cv2
        import mediapipe as mp
        from ultralytics import YOLO

        self.cv2 = cv2
        self.mp = mp
        pose_path = pose_model or load_asset(cache, POSE_URL)
        weights_path = weights or load_asset(cache, YOLO_URL)
        self.model = YOLO(str(weights_path))
        self.phone_classes = [idx for idx, name in self.model.names.items() if name == 'cell phone']
        if not self.phone_classes:
            raise RuntimeError('The selected YOLO weights have no cell phone class.')

        options = mp.tasks.vision.PoseLandmarkerOptions(
            base_options=mp.tasks.BaseOptions(model_asset_path=str(pose_path)),
            running_mode=mp.tasks.vision.RunningMode.VIDEO,
            num_poses=1,
        )
        self.pose = mp.tasks.vision.PoseLandmarker.create_from_options(options)
        self.tracker = PhoneUseDetector()
        self.last_timestamp = -1

    def analyze(self, frame, now):
        # MediaPipe VIDEO 모드에는 프레임마다 증가하는 밀리초 타임스탬프를 넘긴다.
        timestamp = max(self.last_timestamp + 1, int(now * 1000))
        self.last_timestamp = timestamp
        rgb = self.cv2.cvtColor(frame, self.cv2.COLOR_BGR2RGB)
        image = self.mp.Image(image_format=self.mp.ImageFormat.SRGB, data=rgb)
        result = self.pose.detect_for_video(image, timestamp)
        landmarks = result.pose_landmarks[0] if result.pose_landmarks else []
        height, width = frame.shape[:2]
        # 손 좌표를 픽셀 단위로 바꿔 YOLO가 찾은 휴대폰 상자와 비교한다.
        hands = hand_centers(landmarks, width, height) if landmarks else {}
        prediction = self.model.predict(
            frame, classes=self.phone_classes, conf=0.35, imgsz=640, save=False, verbose=False,
        )[0]
        boxes = [tuple(box) for box in prediction.boxes.xyxy.cpu().tolist()]
        return has_visible_upper_body(landmarks), self.tracker.update(hands, boxes, now), hands, boxes

    def close(self):
        self.pose.close()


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
            _, using_phone, hands, boxes = analyzer.analyze(frame, now)
            status = 'Phone use detected' if using_phone else 'No phone use detected'

            if using_phone != previous_status:
                print(f'{now:.2f}s {status}', flush=True)
                previous_status = using_phone
            if args.headless:
                continue

            for left, top, right, bottom in boxes:
                cv2.rectangle(
                    frame, (int(left), int(top)), (int(right), int(bottom)), (60, 210, 250), 2,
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
