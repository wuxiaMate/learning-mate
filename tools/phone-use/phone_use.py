"""Judge seat presence and attention with MediaPipe Pose and Face landmarks."""

import argparse
from collections import deque
from math import dist, isfinite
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
PERSON_URL = (
    'https://storage.googleapis.com/mediapipe-models/image_segmenter/'
    'selfie_segmenter/float16/1/selfie_segmenter.tflite'
)
# 눈꼬리, 위 눈꺼풀 두 점, 눈머리, 아래 눈꺼풀 두 점
EYE_POINTS = ((33, 160, 158, 133, 153, 144), (362, 385, 387, 263, 373, 380))
PERSON_CONFIDENCE = 0.3
PERSON_FACE_AREAS = 4  # 사람 영역이 평소 얼굴 너비를 한 변으로 한 정사각형의 이 배수 이상이면 자리에 있다고 본다.
OWNER_MIN_SCALE = 0.4  # 얼굴이 평소 너비의 이 비율보다 작으면 뒤쪽에 있는 다른 사람으로 본다.
DARK_BRIGHTNESS = 30
COVERED_DETAIL = 0.04
EYES_CLOSED_OPENNESS = 0.1
BOWED_EYES_CLOSED_OPENNESS = 0.06
EYES_REOPENED_SCALE = 1.5
SIDE_EYE_WIDTH = 0.6
BOWED_FACE_RATIO = 0.45
# 코와 어깨의 높이 차이를 평소 얼굴 너비로 나눈 값
HEAD_DOWN_RATIO = 0.18
HIDDEN_HEAD_DOWN_RATIO = 0.43
ATTENTION_SECONDS = 1
ATTENTION_RATIO = 0.8
ATTENTION_SAMPLES = 2
WIDE_GAP_SECONDS = 1.5  # 붐벼서 사진 간격이 이보다 벌어지면 멈출 상태는 아래 장수만큼 보고 판단
WIDE_GAP_SAMPLES = 3  # 두 장이면 우연히 찍힌 깜빡임을 눈 감음으로 잘못 본다.
ATTENTION_GAP_SECONDS = 3
WINDOW_TITLE = 'LearningMate camera preview'

Box = tuple[float, float, float, float]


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


def landmark_box(landmarks, width, height) -> Box:
    xs = [min(max(point.x, 0), 1) * width for point in landmarks]
    ys = [min(max(point.y, 0), 1) * height for point in landmarks]
    return min(xs), min(ys), max(xs), max(ys)


class SeatOwner:
    """Remember the usual face size of the person at the desk to tell them from people in the background."""

    def __init__(self):
        self.width = None  # 평소 얼굴 너비
        self.last_seen = None

    def accepts(self, face_width) -> bool:
        return self.width is None or face_width >= OWNER_MIN_SCALE * self.width

    def follow(self, face_width, now):
        if self.width is None:
            self.width = face_width
        else:
            # 카메라에 잠깐 다가간 크기가 기준이 되지 않도록 천천히 따라간다.
            self.width += (face_width - self.width) * min(1, (now - self.last_seen) / 10)
        self.last_seen = now

    def fills(self, person_area) -> bool:
        return self.width is not None and person_area >= PERSON_FACE_AREAS * self.width ** 2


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


def head_height(landmarks, face_width, height) -> float | None:
    """Return how far the nose is above the shoulders relative to the usual face width."""
    if not landmarks or not face_width:
        return None
    shoulders = (landmarks[11].y + landmarks[12].y) / 2
    return (shoulders - landmarks[0].y) * height / max(face_width, 1)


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
        """사진 한 장의 상태를 더해 지금 상태를 정한다.

        1. 3초 넘게 끊겼으면 처음부터 다시 확인
        2. 사람이 1초 넘게 보이지 않으면 직전 상태를 이어 가지 않음
        3. 엎드린 채 얼굴을 묻으면 고개를 들 때까지 엎드림으로 봄
        4. 1초 동안의 사진 가운데 80% 이상이 집중이면 집중, 집중이 아니면 가장 많은 상태로 변경
        5. 사진 간격이 1.5초를 넘으면 멈출 상태는 3장, 집중으로 돌아올 때는 2장으로 판단
        """
        gap = 0 if self.last_update is None else now - self.last_update
        if gap > ATTENTION_GAP_SECONDS:
            self.reset()
        self.last_update = now
        if observed is None:
            if self.samples and now - self.samples[-1][0] > ATTENTION_SECONDS:
                self.state = 'UNKNOWN'
                self.samples.clear()
            return self.state
        if observed == 'FACE_HIDDEN' and self.state == 'HEAD_DOWN':
            observed = 'HEAD_DOWN'
        self.samples.append((now, observed))
        while len(self.samples) > WIDE_GAP_SAMPLES and now - self.samples[1][0] >= ATTENTION_SECONDS - 1e-6:
            self.samples.popleft()

        focus_states = self.recent(ATTENTION_SAMPLES, now)
        pause_states = self.recent(WIDE_GAP_SAMPLES, now) if gap > WIDE_GAP_SECONDS else focus_states
        if self.state == 'UNKNOWN' and observed == 'FOCUSED':
            self.state = 'FOCUSED'
        elif focus_states and focus_states.count('FOCUSED') >= ATTENTION_RATIO * len(focus_states):
            self.state = 'FOCUSED'
        elif pause_states and len(pause_states) - pause_states.count('FOCUSED') >= ATTENTION_RATIO * len(pause_states):
            self.state = max(('HEAD_DOWN', 'EYES_CLOSED', 'FACE_HIDDEN'), key=pause_states.count)
        return self.state

    def recent(self, minimum: int, now: float) -> list[str]:
        """1초를 채우는 가장 최근 사진들의 상태. 사진이 minimum장보다 적거나 1초를 채우지 못하면 빈 목록"""
        samples = list(self.samples)
        while len(samples) > minimum and now - samples[1][0] >= ATTENTION_SECONDS - 1e-6:
            samples.pop(0)
        if len(samples) < minimum or now - samples[0][0] < ATTENTION_SECONDS - 1e-6:
            return []
        return [state for _, state in samples]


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
    attention: str
    face: Box | None = None  # 판정에 쓴 얼굴
    blocked: str | None = None  # visible이 None인 이유 (LOW_LIGHT, OCCLUDED)


class FrameAnalyzer:
    """MediaPipe inference for one sequential video stream."""

    def __init__(self, cache, pose_model=None):
        import cv2
        import mediapipe as mp
        import numpy as np

        self.cv2 = cv2
        self.blank = np.zeros((640, 480, 3), dtype=np.uint8)
        self.mp = mp
        pose_path = pose_model or load_asset(cache, POSE_URL)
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
        self.person = mp.tasks.vision.ImageSegmenter.create_from_options(
            mp.tasks.vision.ImageSegmenterOptions(
                base_options=mp.tasks.BaseOptions(model_asset_path=str(load_asset(cache, PERSON_URL))),
                running_mode=mp.tasks.vision.RunningMode.IMAGE,
            ),
        )
        self.owner = SeatOwner()
        self.attention = AttentionDetector()
        self.last_timestamp = -1

    def forget(self):
        """다른 사람이 이어서 쓸 수 있게 앞사람의 흔적 삭제.

        1. 기억한 얼굴 크기 삭제
        2. 빈 화면을 두 번 넣어 MediaPipe가 앞사람의 위치를 따라가지 않게 함
        3. 집중 상태를 처음으로 되돌림
        """
        self.owner = SeatOwner()
        for _ in range(2):
            self.analyze(self.blank, 0)
        self.attention.reset()

    def analyze(self, frame, now) -> FrameAnalysis:
        """화면 한 장에서 재실과 집중 상태를 판정한다.

        1. 얼굴과 자세의 좌표를 찾고, 평소보다 훨씬 작은 얼굴은 뒤쪽 사람으로 보고 제외
        2. 얼굴이 보이면 재실
        3. 얼굴이 안 보이면 화면에서 사람이 차지하는 넓이로 재실 확인
           (엎드리면 얼굴과 자세를 놓치고, 의자에 걸린 옷에서도 관절이 잡혀 자세만으로는 구분 불가)
        4. 아무도 없으면 어둡거나 가려진 화면인지 확인
        """
        # MediaPipe VIDEO 모드에는 프레임마다 증가하는 밀리초 타임스탬프를 넘긴다.
        timestamp = max(self.last_timestamp + 1, int(now * 1000))
        self.last_timestamp = timestamp
        height, width = frame.shape[:2]
        image = self.mp.Image(
            image_format=self.mp.ImageFormat.SRGB, data=self.cv2.cvtColor(frame, self.cv2.COLOR_BGR2RGB),
        )
        poses = self.pose.detect_for_video(image, timestamp).pose_landmarks
        faces = self.face.detect_for_video(image, timestamp).face_landmarks
        landmarks = poses[0] if poses else []
        face = faces[0] if faces else None
        box = landmark_box(face, width, height) if face else None
        if box and self.owner.accepts(box[2] - box[0]):
            self.owner.follow(box[2] - box[0], now)
        elif box:
            face, box = None, None

        visible = face is not None or self.owner.fills(self.person_area(image))
        blocked = None if visible else blocked_reason(self.cv2, frame)
        if blocked:
            visible = None  # 어둡거나 가려진 화면에서는 자리 비움인지 구분할 수 없다.
        observed = None
        if visible:
            observed = frame_attention(
                head_height(landmarks, self.owner.width, height),
                eye_openness(face, width, height),
                face_is_bowed(face),
                self.attention.state == 'EYES_CLOSED',
            )
        return FrameAnalysis(visible, self.attention.update(observed, now), box, blocked)

    def person_area(self, image) -> int:
        """Return the number of pixels that belong to a person."""
        return int((self.person.segment(image).confidence_masks[0].numpy_view() > PERSON_CONFIDENCE).sum())

    def close(self):
        self.person.close()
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
        analyzer = FrameAnalyzer(args.cache, args.pose_model)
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
            status = result.blocked or (result.attention if result.visible else 'AWAY')

            if status != previous_status:
                print(f'{now:.2f}s {status}', flush=True)
                previous_status = status
            if args.headless:
                continue

            if result.face:
                left, top, right, bottom = (int(value) for value in result.face)
                cv2.rectangle(frame, (left, top), (right, bottom), (230, 160, 80), 1)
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
