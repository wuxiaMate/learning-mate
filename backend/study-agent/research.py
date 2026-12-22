"""공부법 조사. 구글 1페이지에서 글을 고르고 본문을 md로 저장한다. 판단 프롬프트를 부르기 전까지 AI는 쓰지 않는다."""

from datetime import date, timedelta
import http.client
from http.client import HTTPException
from importlib.util import find_spec
import ipaddress
import json
import os
from pathlib import Path
import re
import shutil
import socket
import ssl
import time
from urllib.error import HTTPError, URLError
from urllib.parse import parse_qsl, urlencode, urljoin, urlsplit, urlunsplit
from urllib.request import Request, urlopen
from urllib.robotparser import RobotFileParser

from prompts import judge

SEARCH_URL = 'https://serpapi.com/search.json'
SEARCH_TIMEOUT = 40
# 검색어 뒤에 붙이는 말과 md 파일 이름
TEMPLATES = (('준비', 'prepare'), ('공부법', 'study'), ('계획', 'plan'))
PER_QUERY = 3
ARTICLES_MIN = 3
AGENT = 'LearningMateBot'
USER_AGENT = f'Mozilla/5.0 (compatible; {AGENT}/1.0)'
FETCH_TIMEOUT = 8
PAGE_MAX = 2 * 1024 * 1024
REDIRECTS_MAX = 5
BODY_MIN = 300
KEEP_DAYS = 30
VIDEO_HOSTS = ('youtube.com', 'youtu.be', 'tv.naver.com', 'vimeo.com')
TRACKING = re.compile(r'(?i)^(utm_.*|srsltid|fbclid|gclid)$')
SLUG = re.compile(r'[a-z0-9-]{1,60}$')


# ------------------------------------------------------------
# 1. 구글 검색과 글 순서
# ------------------------------------------------------------

def queries(exam, stage, mode):
    """1. "시험명 종류 공부방법" 뒤에 준비·공부법·계획을 붙인 검색어 3개"""
    return [(f'{exam} {stage} {mode} {word}', tag) for word, tag in TEMPLATES]


def search(key, query):
    """1. SerpApi로 최근 1년 구글 1페이지 조회
    2. 일반 검색 결과만 최신순으로 정렬해 반환 (구글의 날짜순 옵션은 지켜지지 않아 작성일로 직접 정렬)
    """
    params = urlencode({'engine': 'google', 'q': query, 'gl': 'kr', 'hl': 'ko', 'tbs': 'qdr:y,sbd:1', 'api_key': key})
    try:
        with urlopen(Request(SEARCH_URL + '?' + params), timeout=SEARCH_TIMEOUT) as response:
            data = json.load(response)
    except HTTPError as error:
        raise RuntimeError(f'구글 검색 실패 (HTTP {error.code})') from None
    except (URLError, OSError, ValueError):
        raise RuntimeError('구글 검색에 연결하지 못했습니다') from None
    return newest_first(data.get('organic_results') or [], date.today())


def newest_first(results, today):
    """1. 링크와 제목이 있고 영상 사이트가 아닌 결과만 남김
    2. 작성일이 늦은 순, 작성일을 모르면 뒤로 (같으면 구글 순위 순)
    """
    found = []
    for result in results:
        link, title = result.get('link') or '', result.get('title') or ''
        host = urlsplit(link).hostname or ''
        if not link.startswith(('https://', 'http://')) or not title or is_host(host, VIDEO_HOSTS):
            continue
        found.append({'title': title, 'url': link, 'published': published(result.get('date'), today)})
    return sorted(found, key=lambda item: item['published'] or date.min, reverse=True)


def is_host(host, names):
    """1. 호스트가 목록의 도메인이거나 그 하위 도메인인지"""
    return any(host == name or host.endswith('.' + name) for name in names)


def published(text, today):
    """1. "2026. 6. 21."과 "3일 전", "2개월 전" 같은 작성일을 날짜로 변환, 모르는 형식은 None"""
    text = (text or '').strip()
    found = re.match(r'(\d{4})\.\s*(\d{1,2})\.\s*(\d{1,2})', text)
    if found:
        try:
            return date(*map(int, found.groups()))
        except ValueError:
            return None
    found = re.match(r'(\d+)\s*(분|시간|일|주|개월|달)\s*전', text)
    if not found:
        return None
    days = {'분': 0, '시간': 0, '일': 1, '주': 7, '개월': 30, '달': 30}[found.group(2)]
    return today - timedelta(days=int(found.group(1)) * days)


def canonical(url):
    """1. 같은 글인지 비교할 주소: 추적용 매개변수와 조각을 지우고 모바일 표시를 없앰"""
    parts = urlsplit(url)
    query = urlencode([(k, v) for k, v in parse_qsl(parts.query) if not TRACKING.match(k)])
    host = re.sub(r'^(www|m)\.', '', (parts.hostname or '').lower())
    return urlunsplit(('https', host, parts.path.rstrip('/'), query, ''))


# ------------------------------------------------------------
# 2. 본문 수집
# ------------------------------------------------------------

def public_address(host, port):
    """1. 이름을 IP로 바꾸고 모두 공개 주소일 때만 첫 주소 반환 (내부망 접속 차단)"""
    addresses = [info[4][0] for info in socket.getaddrinfo(host, port, type=socket.SOCK_STREAM)]
    if not addresses or not all(ipaddress.ip_address(address).is_global for address in addresses):
        raise RuntimeError('공개 주소가 아님')
    return addresses[0]


def request_once(url, deadline):
    """1. 확인한 IP로 직접 연결해 GET 한 번 (이름을 다시 찾다가 내부망으로 바뀌는 것 방지)
    2. 최대 2MB까지 읽어 상태·헤더·본문 반환
    """
    parts = urlsplit(url)
    if parts.scheme not in ('http', 'https') or not parts.hostname or parts.port not in (None, 80, 443):
        raise RuntimeError('허용하지 않는 주소')
    port = parts.port or (443 if parts.scheme == 'https' else 80)
    remaining = deadline - time.monotonic()
    if remaining <= 0:
        raise RuntimeError('시간 초과')
    sock = socket.create_connection((public_address(parts.hostname, port), port), timeout=remaining)
    connection = http.client.HTTPConnection(parts.hostname, port, timeout=remaining)
    try:
        if parts.scheme == 'https':
            sock = ssl.create_default_context().wrap_socket(sock, server_hostname=parts.hostname)
        connection.sock = sock
        connection.request('GET', urlunsplit(('', '', parts.path or '/', parts.query, '')), headers={
            'User-Agent': USER_AGENT, 'Accept': 'text/html,text/plain', 'Accept-Language': 'ko', 'Accept-Encoding': 'identity'})
        response = connection.getresponse()
        body = bytearray()
        while chunk := response.read(65536):
            body += chunk
            if len(body) > PAGE_MAX:
                raise RuntimeError('2MB 초과')
            if time.monotonic() > deadline:
                raise RuntimeError('시간 초과')
        return response.status, response.headers, bytes(body)
    finally:
        connection.close()
        sock.close()


def get(url, allowed=None):
    """1. 리디렉션을 최대 5번 따라가며 옮겨 간 주소도 매번 검사
    2. allowed가 있으면 주소마다 수집 허용 여부 확인
    """
    deadline = time.monotonic() + FETCH_TIMEOUT
    for _ in range(REDIRECTS_MAX + 1):
        if allowed and not allowed(url):
            raise RuntimeError('수집을 막은 사이트')
        try:
            status, headers, body = request_once(url, deadline)
        except (OSError, HTTPException, ValueError) as error:
            raise RuntimeError(f'연결 실패 ({type(error).__name__})') from None
        if status in (301, 302, 303, 307, 308) and headers.get('Location'):
            url = urljoin(url, headers['Location'])
            continue
        return status, headers, body
    raise RuntimeError('리디렉션이 너무 많음')


class Robots:
    """사이트별 robots.txt를 한 번만 읽어 수집 허용 여부를 판단한다."""

    def __init__(self):
        self.sites = {}

    def allowed(self, url):
        """1. robots.txt가 없으면(4xx) 허용, 읽지 못하면(5xx·연결 실패) 수집하지 않음"""
        parts = urlsplit(url)
        site = f'{parts.scheme}://{parts.netloc}'
        if site not in self.sites:
            parser = RobotFileParser()
            try:
                status, _, body = get(site + '/robots.txt')
                if status == 200:
                    parser.parse(body.decode('utf-8', 'replace').splitlines())
                elif 400 <= status < 500:
                    parser.parse([])
                else:
                    parser = None
            except RuntimeError:
                parser = None
            self.sites[site] = parser
        parser = self.sites[site]
        return parser is not None and parser.can_fetch(AGENT, url)


def readable_url(url):
    """1. 네이버 블로그는 본문이 별도 프레임에 있어 본문이 바로 담긴 모바일 주소로 바꿈"""
    parts = urlsplit(url)
    if parts.hostname == 'blog.naver.com':
        found = re.fullmatch(r'/([^/]+)/(\d+)', parts.path)
        query = dict(parse_qsl(parts.query))
        if found:
            return f'https://m.blog.naver.com/{found[1]}/{found[2]}'
        if query.get('blogId') and query.get('logNo'):
            return f'https://m.blog.naver.com/{query["blogId"]}/{query["logNo"]}'
    return url


def article(url, robots):
    """1. HTML만 받아 메뉴·광고를 뺀 본문을 md로 추출 (AI 사용 안 함)
    2. 본문이 300자보다 짧으면 실패로 처리해 다음 순위 글을 쓰게 함
    """
    import trafilatura  # 조사할 때만 필요해 서버 시작에는 요구하지 않는다.

    status, headers, body = get(readable_url(url), robots.allowed)
    if status != 200:
        raise RuntimeError(f'HTTP {status}')
    if 'html' not in (headers.get('Content-Type') or '').lower():
        raise RuntimeError('HTML이 아님')
    text = trafilatura.extract(body, url=url, output_format='markdown', include_comments=False,
                               include_tables=True, include_links=False, include_images=False, favor_recall=True)
    text = (text or '').strip()
    if len(text) < BODY_MIN:
        raise RuntimeError('본문이 짧음')
    return text


# ------------------------------------------------------------
# 3. md 저장
# ------------------------------------------------------------

def markdown(item):
    """1. 제목·주소·작성일·수집일·검색어·순위를 머리말로 붙이고 본문은 원문 그대로 둠"""
    head = {
        'title': item['title'], 'url': item['url'],
        'published': item['published'].isoformat() if item['published'] else '',
        'collected': item['collected'].isoformat(), 'query': item['query'], 'rank': item['rank'],
    }
    lines = [f'{key}: {json.dumps(value, ensure_ascii=False)}' for key, value in head.items()]
    return '---\n' + '\n'.join(lines) + '\n---\n' + item['body'] + '\n'


def save(folder, items):
    """1. 임시 폴더에 모두 쓴 뒤 이전 결과와 바꿈 (중간에 실패해도 이전 결과 유지)"""
    fresh = folder.with_name(folder.name + '.new')
    shutil.rmtree(fresh, ignore_errors=True)
    fresh.mkdir(parents=True)
    for item in items:
        (fresh / f'{item["tag"]}-{item["rank"]}.md').write_text(markdown(item), encoding='utf-8')
    shutil.rmtree(folder, ignore_errors=True)
    fresh.rename(folder)


def clean(root):
    """1. 수집한 지 30일이 지난 md 삭제"""
    limit = time.time() - KEEP_DAYS * 86400
    for path in Path(root).glob('*/*.md'):
        if path.stat().st_mtime < limit:
            path.unlink(missing_ok=True)


# ------------------------------------------------------------
# 4. 조사와 판단
# ------------------------------------------------------------

class ResearchService:
    """검색 → 9개 선택 → md 저장 → 판단 프롬프트를 한 번에 실행한다."""

    def __init__(self, key, client, root, log):
        self.key = key
        self.client = client
        self.root = Path(root)
        self.log = log

    def collect(self, exam, stage, mode):
        """1. 검색어마다 최신순으로 3개씩, 이미 고른 글이나 가져올 수 없는 글은 다음 순위로 채움"""
        robots, seen, items = Robots(), set(), []
        for query, tag in queries(exam, stage, mode):
            rank = 0
            for result in search(self.key, query):
                address = canonical(result['url'])
                if rank == PER_QUERY or address in seen:
                    continue
                try:
                    body = article(result['url'], robots)
                except RuntimeError as error:
                    self.log('글 건너뜀', site=urlsplit(result['url']).hostname, reason=error)
                    continue
                seen.add(address)
                rank += 1
                items.append({**result, 'body': body, 'query': query, 'tag': tag, 'rank': rank,
                              'collected': date.today()})
            self.log('글 수집', query=tag, articles=rank)
        return items

    def run(self, request):
        """1. 요청 형식 확인 (ValueError → 400)
        2. 글을 모아 md로 저장, 3개 미만이면 판단하지 않고 실패 (이전 공부법 유지)
        3. 판단 프롬프트로 공부법을 뽑고 검증
        """
        judge.check(request)
        if not SLUG.match(request.get('folder') or ''):
            raise ValueError('저장 폴더')
        clean(self.root)
        started = time.monotonic()
        items = self.collect(request['exam'], request['stage'], request['mode'])
        if len(items) < ARTICLES_MIN:
            raise RuntimeError(f'글이 부족함 ({len(items)}개)')
        save(self.root / request['folder'], items)
        output, usage = self.client.structured(judge.SYSTEM, judge.user_content(request, items), 'study_method',
                                               judge.schema(request), judge.MAX_OUTPUT_TOKENS)
        method = judge.validate(request, len(items), output)
        self.log('공부법 조사 완료', articles=len(items), rules=len(method['methods']) + len(method['review']),
                 seconds=round(time.monotonic() - started, 1), **usage)
        return {
            'method': method,
            'sources': [{'title': item['title'], 'url': item['url'],
                         'published': item['published'].isoformat() if item['published'] else None} for item in items],
            'model': self.client.model, 'promptVersion': judge.VERSION, 'usage': usage,
        }


def from_env(client, log):
    """1. SERPAPI_API_KEY와 trafilatura가 있을 때만 조사 사용 (없으면 None)
    2. 오래된 md는 시작할 때도 정리
    """
    key = os.environ.get('SERPAPI_API_KEY', '').strip()
    if not key:
        return None
    if find_spec('trafilatura') is None:
        log('공부법 조사 꺼짐: pip install -r requirements.txt를 먼저 실행하세요')
        return None
    data = os.environ.get('STUDY_AGENT_DATA_DIR', '').strip() or Path(__file__).with_name('data')
    root = Path(data) / 'research'
    clean(root)
    return ResearchService(key, client, root, log)
