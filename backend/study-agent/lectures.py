"""과목별 유튜브 강의 검색. "시험명 과목 강의영상"을 조회수순으로 찾아 제목이 맞는 영상을 고른다. AI는 쓰지 않는다."""

from concurrent.futures import ThreadPoolExecutor
import html
import json
import os
import re
from threading import Event, Lock
import time
from urllib.error import HTTPError, URLError
from urllib.parse import urlencode
from urllib.request import Request, urlopen

API_URL = 'https://www.googleapis.com/youtube/v3/'
QUERY_SUFFIX = '강의영상'
RESULTS = 50
TIMEOUT = 5
SUBJECTS_MAX = 10
VIDEO_IDS_MAX = 50
CANDIDATES = 10
MIN_SECONDS = 20 * 60  # 공부 칸은 1시간부터라 이보다 짧은 영상은 시간이 맞지 않는다.
IGNORED = re.compile(r'[\s·ㆍ・•/_-]+')
DURATION = re.compile(r'P(?:(\d+)D)?(?:T(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)S)?)?$')
VIDEO_ID = re.compile(r'[A-Za-z0-9_-]{6,20}$')


def normalize(text):
    """1. 제목 비교용 문자열: 공백·가운뎃점·빗금 등을 지우고 소문자로 바꿈"""
    return IGNORED.sub('', text or '').lower()


def matches(title, exam_names, subject):
    """1. 제목에 시험명(별칭 포함) 중 하나와 과목 이름이 모두 있는지"""
    value = normalize(title)
    return normalize(subject) in value and any(normalize(name) in value for name in exam_names)


def seconds(duration):
    """1. ISO 8601 길이(PT1H51M)를 초로 변환, 형식이 다르거나 생방송 대기(P0D)면 0"""
    found = DURATION.match(duration or '')
    if not found:
        return 0
    days, hours, minutes, secs = (int(value or 0) for value in found.groups())
    return days * 86400 + hours * 3600 + minutes * 60 + secs


class YouTube:
    """YouTube Data API v3 호출기. 키는 요청 헤더에만 쓰고 오류 문구에는 넣지 않는다."""

    def __init__(self, key):
        self.key = key
        self.running = {}
        self.lock = Lock()

    def _get(self, path, deadline, **params):
        """1. 남은 제한시간 안에서 GET 한 번, 실패하면 원인 종류만 담은 RuntimeError"""
        remaining = deadline - time.monotonic()
        if remaining <= 0.1:
            raise RuntimeError('유튜브 검색 시간 초과')
        request = Request(API_URL + path + '?' + urlencode(params), headers={'X-goog-api-key': self.key})
        try:
            with urlopen(request, timeout=remaining) as response:
                return json.load(response)
        except HTTPError as error:
            raise RuntimeError(f'유튜브 요청 실패 (HTTP {error.code})') from None
        except (URLError, OSError, ValueError):
            raise RuntimeError('유튜브에 연결하지 못했거나 응답 시간이 초과됐습니다') from None

    def details(self, video_ids, deadline):
        """1. 영상 ID로 제목·채널·길이·조회수 조회
        2. 삭제·비공개·길이 없는 영상은 결과에서 빠짐
        """
        if not video_ids:
            return {}
        found = {}
        data = self._get('videos', deadline, part='snippet,contentDetails,statistics,status', id=','.join(video_ids))
        for item in data.get('items') or []:
            length = seconds((item.get('contentDetails') or {}).get('duration'))
            if (item.get('status') or {}).get('privacyStatus') != 'public' or length <= 0:
                continue
            snippet = item.get('snippet') or {}
            found[item['id']] = {
                'videoId': item['id'],
                'title': html.unescape(snippet.get('title') or ''),
                'channelTitle': html.unescape(snippet.get('channelTitle') or ''),
                'durationSeconds': length,
                'viewCount': int((item.get('statistics') or {}).get('viewCount') or 0),
            }
        return found

    def search(self, query, exam_names, subject, deadline):
        """1. 조회수순으로 50개 검색
        2. 제목에 시험명과 과목 이름이 모두 있고, 재생할 수 있고, 20분 이상인 영상만 남김
        3. 조회수순으로 10개까지 반환. 계획 시간에 맞는 영상은 Spring이 고른다.
        """
        data = self._get('search', deadline, part='snippet', type='video', order='viewCount', maxResults=RESULTS,
                         regionCode='KR', relevanceLanguage='ko', q=query)
        ids = [item['id']['videoId'] for item in data.get('items') or []
               if matches(html.unescape(item['snippet']['title']), exam_names, subject)]
        found = self.details(ids, deadline)
        return [found[video_id] for video_id in ids
                if video_id in found and found[video_id]['durationSeconds'] >= MIN_SECONDS][:CANDIDATES]

    def shared(self, key, search):
        """1. 같은 검색이 진행 중이면 끝나기를 기다려 결과를 함께 씀 (하루 검색 횟수 절약)"""
        with self.lock:
            entry = self.running.get(key)
            owner = entry is None
            if owner:
                entry = self.running[key] = {'done': Event(), 'value': None, 'error': None}
        if not owner:
            entry['done'].wait(TIMEOUT + 1)
            if entry['error'] or not entry['done'].is_set():
                raise RuntimeError(entry['error'] or '유튜브 검색 시간 초과')
            return entry['value']
        try:
            entry['value'] = search()
            return entry['value']
        except Exception as error:
            entry['error'] = str(error) if isinstance(error, RuntimeError) else type(error).__name__
            raise
        finally:
            with self.lock:
                self.running.pop(key, None)
            entry['done'].set()


class LectureService:
    """과목 목록을 받아 동시에 검색하고 과목마다 강의 후보를 조회수순으로 돌려준다."""

    def __init__(self, youtube, log):
        self.youtube = youtube
        self.log = log

    def find(self, request):
        """1. 시험명·별칭·과목 형식 확인 (ValueError → 400)
        2. 과목마다 "시험명 과목 강의영상"을 동시에 검색
        3. 과목별 상태: FOUND(강의 있음), NONE(맞는 영상 없음), FAILED(검색 실패)
        """
        exam_names, subjects = check(request)
        deadline = time.monotonic() + TIMEOUT

        def one(subject):
            query = f'{exam_names[0]} {subject["name"]} {QUERY_SUFFIX}'
            result = {'subject': subject['code'], 'query': query, 'status': 'FAILED', 'videos': []}
            try:
                videos = self.youtube.shared(query, lambda: self.youtube.search(
                    query, exam_names, subject['name'], deadline))
                result.update(status='FOUND' if videos else 'NONE', videos=videos)
            except (RuntimeError, KeyError, TypeError) as error:
                self.log('강의 검색 실패', subject=subject['code'],
                         reason=error if isinstance(error, RuntimeError) else type(error).__name__)
            return result

        started = time.monotonic()
        with ThreadPoolExecutor(max_workers=SUBJECTS_MAX) as pool:
            results = list(pool.map(one, subjects))
        self.log('강의 검색 완료', subjects=len(results), found=sum(r['status'] == 'FOUND' for r in results),
                 seconds=round(time.monotonic() - started, 1))
        return {'lectures': results}

    def refresh(self, request):
        """1. 이미 저장한 영상의 최신 정보 조회. 결과에 없는 ID는 삭제·비공개된 영상"""
        ids = request.get('videoIds') if isinstance(request, dict) else None
        if (not isinstance(ids, list) or not 1 <= len(ids) <= VIDEO_IDS_MAX
                or not all(isinstance(value, str) and VIDEO_ID.match(value) for value in ids)):
            raise ValueError('영상 ID')
        found = self.youtube.details(ids, time.monotonic() + TIMEOUT)
        self.log('강의 정보 갱신', videos=len(ids), found=len(found))
        return {'videos': list(found.values())}


def check(request):
    """1. 시험명 목록(첫 번째가 검색어에 쓰는 이름)과 과목 code·이름 확인"""
    if not isinstance(request, dict):
        raise ValueError('요청 형식')
    names, subjects = request.get('examNames'), request.get('subjects')
    if not isinstance(names, list) or not names or not all(_text(name) for name in names):
        raise ValueError('시험명')
    if not isinstance(subjects, list) or not 1 <= len(subjects) <= SUBJECTS_MAX:
        raise ValueError('과목 수')
    if not all(isinstance(s, dict) and _text(s.get('code')) and _text(s.get('name')) for s in subjects):
        raise ValueError('과목')
    return names, subjects


def _text(value):
    """1. 60자 이하의 비어 있지 않은 문자열인지"""
    return isinstance(value, str) and 0 < len(value.strip()) <= 60


def from_env(log):
    """1. YOUTUBE_API_KEY가 있을 때만 강의 검색 사용 (없으면 None)"""
    key = os.environ.get('YOUTUBE_API_KEY', '').strip()
    return LectureService(YouTube(key), log) if key else None
