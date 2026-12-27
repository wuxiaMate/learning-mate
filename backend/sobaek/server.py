"""Spring에서만 호출하는 소백 검색 및 답변 서비스."""

from dataclasses import asdict
from hmac import compare_digest
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import json
import os
from threading import BoundedSemaphore

import policy

# 질문 하나에 4~6번 호출하므로 Spring 읽기 제한 28초 안에 끝나게 한다.
CHAT_TIMEOUT = 8


class GuideService:
    """검증한 작업과 목적지를 고정한 다음에만 Luna로 문장을 생성한다."""

    def __init__(self, search, chat):
        self.search = search
        self.chat = chat

    def ask(self, question, state, previous_question=None):
        """기존 검색·구조화·권한 검사·선택 순서를 실제 입력 한 턴에 적용한다."""
        conversation = question
        if previous_question:
            conversation = [previous_question, policy.REPLIES['clarify'], question]

        top, _ = self.search(question)
        top, _ = policy.rewrite_search(
            conversation, {'top': top, 'state': state}, 'guide',
            self.rewrite, self.search, use_glossary=True,
        )
        contextual_query = policy.search_query(question, state)
        if contextual_query != question:
            top, _ = self.search(contextual_query)

        structure = policy.structure_result(self.chat(
            policy.request_body(conversation, state, [], policy.STRUCTURE),
        ))
        intent = self.chat(policy.request_body(
            conversation, state, list(top), policy.PERMISSION, structure=structure,
        ))
        decision = policy.permission_decision(intent)
        allowed, denial = policy.permission_gate(decision, state, list(top), conversation)
        if denial:
            return {'type': 'unknown', 'text': policy.DENIALS[denial], 'destination': None}
        if not decision:
            return {'type': 'unknown', 'text': policy.REPLIES['unknown'], 'destination': None}
        if decision['type'] != 'guide':
            return {'type': decision['type'], 'text': policy.REPLIES[decision['type']], 'destination': None}

        selection = self.chat(policy.request_body(conversation, state, allowed, policy.SELECT))
        response_type, guide_id, destination, text = policy.decode(selection, allowed, state)
        if response_type == 'guide':
            guide = policy.G[policy.IDS[guide_id]]
            text = self.render(conversation, question, state, guide, destination) or text
        return {'type': response_type, 'text': text, 'destination': destination}

    def rewrite(self, question, state, ids, _tag, prompt):
        """기존 재검색 함수에 실험 원장 없이 모델 응답을 전달한다."""
        return {'raw': self.chat(policy.request_body(question, state, ids, prompt))}

    def render(self, conversation, question, state, guide, destination):
        """Luna에는 승인된 가이드 한 건만 주고, 실패 시 기존 안내를 사용한다."""
        payload = {
            'conversation': conversation,
            'screen_and_state': state,
            'validated_guide': asdict(guide),
            'validated_next_panel': destination,
        }
        request = {
            'model': policy.CHAT_MODEL, 'reasoning_effort': 'none', 'max_completion_tokens': 380,
            'response_format': {'type': 'json_object'},
            'messages': [
                {'role': 'system', 'content': policy.REPLY},
                {'role': 'user', 'content': json.dumps(payload, ensure_ascii=False)},
            ],
        }
        try:
            raw = self.chat(request)
        except RuntimeError:
            return None
        return policy.answer_text({'raw': raw}, '\n'.join((question, guide.instructions, guide.condition)))


def openai_chat(key, request):
    """키는 OpenAI 요청에만 보내고 공급자 응답 본문을 공개 오류로 넘기지 않는다."""
    response = policy.post_json(policy.OPENAI_URL, request, service='OpenAI', key=key, timeout=CHAT_TIMEOUT)
    try:
        message = response['choices'][0]['message']
        if isinstance(message, dict):
            return message
    except (KeyError, IndexError, TypeError):
        pass
    raise RuntimeError('OpenAI 응답 형식을 읽을 수 없습니다.')


class GuideHandler(BaseHTTPRequestHandler):
    """내부 인증과 크기·동시 실행 제한을 검색 및 OpenAI 호출 전에 적용한다."""

    def setup(self):
        """요청을 보내지 않는 연결에 무한정 스레드를 점유당하지 않게 한다."""
        self.request.settimeout(5)
        super().setup()

    def do_POST(self):
        """Spring이 확인한 화면과 상태로 안내 한 건을 처리한다."""
        if self.path != '/guide':
            return self.send_error(404)
        header = self.headers.get('Authorization', '').encode()
        if not compare_digest(header, self.server.authorization):
            return self.send_error(401)
        try:
            size = int(self.headers.get('Content-Length', 0))
            if not 0 < size <= 8192:
                return self.send_error(400)
            incoming = json.loads(self.rfile.read(size))
            question = incoming['question']
            state = incoming['state']
            previous = incoming.get('previousQuestion')
            if (not isinstance(question, str) or not 1 <= len(question.strip()) <= 500
                    or not isinstance(state, dict)
                    or (previous is not None and (not isinstance(previous, str) or len(previous) > 500))):
                return self.send_error(400)
        except (KeyError, ValueError, TypeError, OSError):
            return self.send_error(400)

        if not self.server.slots.acquire(blocking=False):
            return self.send_error(503)
        try:
            answer = self.server.guide.ask(question.strip(), state, previous)
        except RuntimeError:
            return self.send_error(503)
        finally:
            self.server.slots.release()

        data = json.dumps(answer, ensure_ascii=False).encode()
        self.send_response(200)
        self.send_header('Content-Type', 'application/json; charset=utf-8')
        self.send_header('Cache-Control', 'no-store')
        self.send_header('Content-Length', str(len(data)))
        self.end_headers()
        self.wfile.write(data)


def main():
    """한 프로세스에 Qwen 인덱스 하나를 적재하고 기본값으로 루프백에만 연다."""
    token = os.environ.get('SOBAEK_INTERNAL_TOKEN', '').strip()
    key = os.environ.get('OPENAI_API_KEY', '').strip()
    if len(token) < 32 or not key:
        raise SystemExit('SOBAEK_INTERNAL_TOKEN(32자 이상)과 OPENAI_API_KEY가 필요합니다.')
    guide = GuideService(policy.make_expanded_search(), lambda request: openai_chat(key, request))
    address = (os.environ.get('SOBAEK_BIND_HOST', '127.0.0.1'), int(os.environ.get('SOBAEK_PORT', '8096')))
    with ThreadingHTTPServer(address, GuideHandler) as server:
        server.authorization = ('Bearer ' + token).encode()
        server.guide = guide
        server.slots = BoundedSemaphore(4)
        print(f'소백 검색 서비스 준비 완료 ({address[0]}:{address[1]})', flush=True)
        server.serve_forever()


if __name__ == '__main__':
    main()
