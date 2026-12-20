"""도구 없이 안내해야 하는 경우와 Luna의 변경 범위를 실제 서비스 계약으로 검증한다."""

import json
import unittest

import policy
from server import GuideService


def message(**fields):
    """GMS가 돌려주는 JSON 응답을 재현한다."""
    return {'content': json.dumps(fields)}


def navigate(guide_id):
    """네이티브 도구 선택을 재현한다."""
    return {'tool_calls': [{'type': 'function', 'function': {
        'name': 'navigate', 'arguments': json.dumps({'id': guide_id}),
    }}]}


class GuideServiceTest(unittest.TestCase):
    def service(self, ids, *responses):
        """검색 후보와 모델 응답을 고정하고 실제로 사용한 요청을 기록한다."""
        self.requests = []
        responses = iter(responses)

        def chat(request):
            self.requests.append(request)
            return next(responses)

        return GuideService(lambda _q: (dict(zip(ids, (0.9, 0.7, 0.5), strict=True)), 0), chat)

    def test_luna_cannot_replace_verified_destination(self):
        """Luna가 목적지를 보내도 GPT-4o mini가 검증한 버튼과 가이드를 사용한다."""
        service = self.service(
            ['VIEW_SCHEDULE', 'ADD_PLAN', 'EDIT_PLAN'],
            message(tasks=[], exclusions=[]),
            message(type='guide', operation='NONE', room_scope='context'),
            navigate('VIEW_SCHEDULE'),
            message(answer='다른 화면을 열어 주세요.', destination='settings'),
        )
        answer = service.ask('이번 주 시간표 어디서 봐?', {})
        self.assertEqual(answer['destination'], 'schedule')
        self.assertEqual(answer['text'], policy.G[policy.IDS['VIEW_SCHEDULE']].instructions)
        self.assertEqual([request['model'] for request in self.requests], ['gpt-4o-mini'] * 3 + ['gpt-6-luna'])
        self.assertNotIn('tools', self.requests[-1])

    def test_missing_exact_task_keeps_button_hidden(self):
        """미확인 의도는 유사한 검색 후보가 있어도 툴 선택을 열지 않는다."""
        service = self.service(
            ['VIEW_SCHEDULE', 'SAVE_TIMELAPSE_FILE', 'VIEW_FOCUS_STATS'],
            message(tasks=[{'target': '시간표', 'action': '엑셀 내보내기'}], exclusions=[]),
            message(type='unknown', operation='NONE', room_scope='context'),
        )
        answer = service.ask('시간표 엑셀 내보내기', {})
        self.assertEqual(answer['type'], 'unknown')
        self.assertIsNone(answer['destination'])
        self.assertEqual(len(self.requests), 2)

    def test_room_administration_requires_verified_host(self):
        """일반 멤버의 공지 관리 요청은 도구와 Luna에 도달하지 않는다."""
        service = self.service(
            ['MANAGE_ROOM_NOTICES', 'VIEW_ROOM_NOTICES', 'EDIT_ROOM_SETTINGS'],
            message(tasks=[], exclusions=[]),
            message(type='guide', operation='MANAGE_ROOM_NOTICES', room_scope='context'),
        )
        answer = service.ask('우리 방 공지 삭제하려면 어디로 가?', {'room': True, 'owner': False})
        self.assertEqual(answer['text'], policy.DENIALS['host'])
        self.assertIsNone(answer['destination'])
        self.assertEqual(len(self.requests), 2)

    def test_no_button_for_outside_candidate(self):
        """허용 목록 밖의 도구 호출은 거부한다."""
        service = self.service(
            ['VIEW_SCHEDULE', 'ADD_PLAN', 'EDIT_PLAN'],
            message(tasks=[], exclusions=[]),
            message(type='guide', operation='NONE', room_scope='context'),
            navigate('EDIT_ROOM_SETTINGS'),
        )
        answer = service.ask('시간표 열어 줘', {})
        self.assertEqual(answer['type'], 'blocked')
        self.assertIsNone(answer['destination'])
