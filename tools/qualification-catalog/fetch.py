"""한국산업인력공단 공공데이터로 학습 에이전트 시험 검색용 종목 JSON을 만든다.

- 종목 목록: 국가자격 종목 목록 정보 (InquiryListNationalQualifcationSVC)
- 과목: 국가자격 시험교시 과목 정보 (InquiryExamKmInfo)
- 서비스 키는 환경 변수 DATA_GO_KR_SERVICE_KEY 또는 저장소 루트 .env에서만 읽고 출력하지 않는다.

실행: python -I tools/qualification-catalog/fetch.py
"""

from concurrent.futures import ThreadPoolExecutor
from datetime import date
import json
import os
from pathlib import Path
import re
import sys
import time
from urllib.error import HTTPError, URLError
from urllib.request import urlopen

ROOT = Path(__file__).resolve().parents[2]
OUTPUT = ROOT / 'backend/src/main/resources/studyagent/qualifications.json'
BASE = 'http://openapi.q-net.or.kr/api/service/rest'
LIST_URL = BASE + '/InquiryListNationalQualifcationSVC/getList'
SUBJECT_URL = BASE + '/InquiryExamKmInfo/getList'
ALIASES = {
    '정보처리기사': ['정처기'],
    '정보처리산업기사': ['정처산기'],
    '산업안전기사': ['산안기'],
    '건설안전기사': ['건안기'],
    '공인중개사': ['공중사'],
}
SKIP_SUBJECTS = {'대표과목'}


def service_key():
    """1. 환경 변수 우선, 없으면 루트 .env에서 키 한 줄을 읽음
    2. 없으면 실행 중단
    """
    key = os.environ.get('DATA_GO_KR_SERVICE_KEY', '').strip()
    env = ROOT / '.env'
    if not key and env.exists():
        for line in env.read_text(encoding='utf-8').splitlines():
            if line.startswith('DATA_GO_KR_SERVICE_KEY='):
                key = line.split('=', 1)[1].strip().strip('"')
    if not key:
        raise SystemExit('DATA_GO_KR_SERVICE_KEY가 필요합니다.')
    return key


def fetch_items(url, key, params=''):
    """1. 요청 주소는 출력하지 않고 한 번만 호출, 실패 시 2회까지 다시 시도
    2. 결과 코드가 00이 아니면 오류
    3. item 태그를 사전 목록으로 변환
    """
    for attempt in range(3):
        try:
            with urlopen(f'{url}?serviceKey={key}{params}', timeout=20) as response:
                body = response.read().decode('utf-8')
            break
        except (HTTPError, URLError, OSError) as error:
            if attempt == 2:
                raise RuntimeError(f'공공데이터 요청 실패 ({type(error).__name__}).') from None
            time.sleep(1 + attempt)
    code = re.search(r'<resultCode>(.*?)</resultCode>', body)
    if not code or code.group(1) != '00':
        raise RuntimeError('공공데이터 응답 오류.')
    return [dict(re.findall(r'<(\w+)>(.*?)</\1>', item)) for item in re.findall(r'<item>(.*?)</item>', body, re.S)]


def stages(kind_code, rows):
    """1. 시험 순서(seqNo)별로 형식과 과목을 모음 (대표과목 제외)
    2. 국가기술자격은 1=필기, 2=실기, 그 밖은 N차 시험으로 이름 붙임
    """
    grouped = {}
    for row in sorted(rows, key=lambda r: (int(r.get('seqNo', 0)), int(r.get('kmOrder', 0)))):
        seq = int(row.get('seqNo', 0))
        stage = grouped.setdefault(seq, {'seq': seq, 'formats': [], 'minutes': 0, 'subjects': []})
        stage['minutes'] += int(row.get('suhmTmMi') or 0)
        kind = row.get('dtlTypNm', '').strip()
        if kind and kind not in stage['formats']:
            stage['formats'].append(kind)
        name = row.get('kmNm', '').strip()
        if name and name not in SKIP_SUBJECTS and name not in stage['subjects']:
            stage['subjects'].append(name)
    labels = {1: '필기', 2: '실기'} if kind_code == 'T' else {}
    return [{'seq': seq, 'label': labels.get(seq, f'{seq}차 시험'), 'format': '·'.join(stage['formats']),
             'minutes': stage['minutes'], 'subjects': stage['subjects']} for seq, stage in sorted(grouped.items())]


def main():
    """1. 종목 목록 조회 후 이름순 정렬
    2. 종목별 과목을 4개씩 병렬 조회 (실패한 종목은 과목 없이 유지)
    3. 검색용 JSON 저장
    """
    key = service_key()
    rows = fetch_items(LIST_URL, key)
    rows = [row for row in rows if row.get('jmcd') and row.get('jmfldnm')]

    def subjects(row):
        try:
            return stages(row.get('qualgbcd'), fetch_items(SUBJECT_URL, key, f"&jmCd={row['jmcd']}&numOfRows=100"))
        except RuntimeError:
            return None

    with ThreadPoolExecutor(4) as pool:
        all_stages = list(pool.map(subjects, rows))

    items = []
    failed = 0
    for row, found in zip(rows, all_stages):
        failed += found is None
        name = row['jmfldnm'].strip()
        items.append({
            'code': row['jmcd'],
            'name': name,
            'aliases': ALIASES.get(name, []),
            'grade': row.get('seriesnm', '').strip(),
            'kind': row.get('qualgbnm', '').strip(),
            'field': row.get('obligfldnm', '').strip(),
            'subfield': row.get('mdobligfldnm', '').strip(),
            'stages': found or [],
        })
    items.sort(key=lambda item: item['name'])
    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    OUTPUT.write_text(json.dumps({
        'source': '한국산업인력공단 공공데이터 (국가자격 종목 목록 정보, 국가자격 시험교시 과목 정보)',
        'fetchedAt': date.today().isoformat(),
        'items': items,
    }, ensure_ascii=False, indent=1) + '\n', encoding='utf-8')
    sys.stdout.write(f'종목 {len(items)}개 저장, 과목 조회 실패 {failed}개\n')


if __name__ == '__main__':
    main()
