"""Spring 입력 검사와 GMS 출력 검증. 하나라도 어기면 ValueError로 실패를 돌려준다."""

import re

MAX_SLOTS = 168
TEXT_MAX = 300
GOAL_MAX = 100
NOTE_MAX = 60
KEYWORD_MAX = 40
KEYWORD_COUNT = 3
URL = re.compile(r'(?i)https?://\S+|www\.\S+')
MARKDOWN_LINK = re.compile(r'\[([^\]]*)\]\([^)]*\)')
CLOCK = re.compile(r'\d{1,2}\s*:\s*\d{2}')


def check_material(material):
    """1. 재료의 필수 구조(분야·시험·학습 방식·구간)와 개수 범위 확인
    2. 형식이 다르면 ValueError (서버는 400)
    """
    if not isinstance(material, dict):
        raise ValueError('재료 형식')
    target, profile, slots = material.get('target'), material.get('profile'), material.get('slots')
    if not isinstance(target, dict) or not isinstance(target.get('name'), str) or not target['name'].strip():
        raise ValueError('시험')
    if not isinstance(profile, dict) or not _strings(profile.get('tags')) or not profile['tags']:
        raise ValueError('학습 방식')
    if not _strings(profile.get('requiredTags')) or not set(profile['requiredTags']) <= set(profile['tags']):
        raise ValueError('필수 태그')
    if not isinstance(slots, list) or not 1 <= len(slots) <= MAX_SLOTS:
        raise ValueError('구간 수')
    ids = [slot.get('slotId') for slot in slots if isinstance(slot, dict)]
    if len(ids) != len(slots) or not _strings(ids) or len(set(ids)) != len(ids):
        raise ValueError('구간 ID')
    if target.get('grounded'):
        subjects = target.get('subjects')
        if not isinstance(subjects, list) or not subjects or not _strings([s.get('code') for s in subjects]):
            raise ValueError('과목')
    if not isinstance(material.get('titleMax'), int) or material['titleMax'] < 10:
        raise ValueError('제목 길이')


def _strings(values):
    """1. 문자열 목록인지"""
    return isinstance(values, list) and all(isinstance(value, str) for value in values)


def clean(text):
    """1. 마크다운 링크는 글자만 남기고 URL은 지운 뒤 공백 정리"""
    text = MARKDOWN_LINK.sub(r'\1', text or '')
    text = URL.sub('', text)
    return re.sub(r'\s+', ' ', text).strip()


def plan(material, codes, output):
    """GMS 계획 출력 검증과 정리
    1. 구간마다 항목 정확히 1개, 구간 ID 집합 일치, 태그는 학습 방식 태그 안
    2. 필수 태그는 구간 수가 허락하는 한 1번 이상
    3. 제목: URL·마크다운 링크·시각 금지, 1~titleMax자 / 설명·목표·메모는 링크 제거 후 길이 확인
    4. 근거 있는 시험의 약한 과목은 1번 이상 다룸
    5. 통과하면 slots 순서로 정렬한 결과 반환, 어기면 ValueError
    """
    slots = [slot['slotId'] for slot in material['slots']]
    tags = material['profile']['tags']
    coaching = material.get('coachingOnly')
    assignments = {a['slotId']: a for a in material.get('assignments', [])}
    if coaching and (set(assignments) != set(slots) or len(tags) != 1):
        raise ValueError('확정된 학습 범위 누락')
    items = output.get('items')
    if not isinstance(items, list) or len(items) != len(slots):
        raise ValueError(f'항목 수 {len(items) if isinstance(items, list) else "없음"} / 구간 {len(slots)}')
    by_id = {}
    for item in items:
        slot_id = item.get('slotId')
        if slot_id not in slots or slot_id in by_id:
            raise ValueError('구간 ID 중복 또는 불일치')
        if coaching:
            # 기존 Spring 초안 DTO로 전달할 때만 focus와 strategy를 제목·설명 칸에 담는다.
            focus, strategy = clean(item.get('focus')), clean(item.get('strategy'))
            if not focus or not strategy:
                raise ValueError('학습 내용 또는 전략 누락')
            item = {'tag': tags[0], 'subject': assignments[slot_id]['subject'],
                    'title': focus, 'detail': strategy}
        if item.get('tag') not in tags:
            raise ValueError('태그')
        subject = item.get('subject') or 'none'
        if subject != 'none' and subject not in codes:
            raise ValueError('과목 code')
        title = (item.get('title') or '').strip()
        if URL.search(title) or MARKDOWN_LINK.search(title) or CLOCK.search(title):
            raise ValueError('제목에 URL·시각')
        if not 1 <= len(title) <= material['titleMax']:
            raise ValueError('제목 길이')
        detail = clean(item.get('detail'))
        if len(detail) > TEXT_MAX:
            raise ValueError('설명 길이')
        by_id[slot_id] = {'slotId': slot_id, 'tag': item['tag'], 'subject': subject, 'title': title, 'detail': detail}

    used = {item['tag'] for item in by_id.values()}
    required = material['profile']['requiredTags']
    if len(slots) >= len(required) and not set(required) <= used:
        raise ValueError(f'필수 태그 누락 {sorted(set(required) - used)}')

    diagnosis = output.get('diagnosis') or {}
    attempts = diagnosis.get('attempts') if isinstance(diagnosis.get('attempts'), int) else 0
    weak = [code for code in diagnosis.get('weakSubjects') or [] if code in codes]
    if not coaching and weak and not any(item['subject'] in weak for item in by_id.values()):
        raise ValueError('약한 과목 미포함')
    note = clean(diagnosis.get('note'))[:NOTE_MAX]

    goal = clean(output.get('weekGoal'))
    if len(goal) > GOAL_MAX:
        raise ValueError('주간 목표 길이')
    keywords = []
    for keyword in output.get('searchKeywords') or []:
        keyword = clean(keyword)
        if 2 <= len(keyword) <= KEYWORD_MAX and keyword not in keywords:
            keywords.append(keyword)
    return {
        'weekGoal': goal,
        'diagnosis': {'attempts': max(0, min(attempts, 20)), 'weakSubjects': list(dict.fromkeys(weak)), 'note': note},
        'items': [by_id[slot_id] for slot_id in slots],
        'searchKeywords': keywords[:KEYWORD_COUNT],
    }
