"""Spring에서만 호출하는 학습 에이전트 서버.
- POST /lectures: 과목별 유튜브 강의 검색 (AI 사용 안 함)
- POST /orders: 학습자의 바람대로 단원 순서 정하기
- POST /guides: 확정된 계획의 안내 문구 작성 (출력 전용 프롬프트)
- POST /research: 공부법 조사와 판단 (주 1회 미리 실행)
- POST /curricula: 시험 지식이 없는 시험의 1주일 커리큘럼
- POST /extras: 모르는 개념의 추가 학습자료 작성
- POST /pdf: 추가 학습자료와 문제지 인쇄 (AI 사용 안 함)
"""

from hmac import compare_digest
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import json
import os
import sys
from threading import BoundedSemaphore
import time

import gms
import lectures
import paper
import prompt
from prompts import extra as extra_prompt
from prompts import order as order_prompt
from prompts import output as guide_prompt
import research
import validate

BODY_MAX = 256 * 1024
# 추가 학습자료는 글이 길어 따로 둔다. Spring 읽기 제한 100초보다 짧게 한다.
EXTRA_TIMEOUT = 90


class CurriculumService:
    """재료 → 프롬프트·스키마 → GMS 호출 → 출력 검증 순서를 한 요청에 적용한다."""

    def __init__(self, client):
        self.client = client

    def plan(self, material):
        """1. 재료 검사 (ValueError → 400)
        2. 요청마다 스키마를 만들어 GMS 한 번 호출 (RuntimeError → 502)
        3. 출력 검증·정리 (ValueError → 502), 결과에 모델·프롬프트 버전·토큰 사용량 추가
        """
        validate.check_material(material)
        started = time.monotonic()
        output, usage = self.client.structured(
            prompt.SYSTEM, prompt.user_content(material), 'weekly_curriculum',
            prompt.schema(material), prompt.max_output_tokens(material),
        )
        try:
            result = validate.plan(material, prompt.subject_codes(material), output)
        except ValueError as error:
            raise RuntimeError(f'출력 검증 실패: {error}') from None
        log('계획 완료', slots=len(material['slots']), seconds=round(time.monotonic() - started, 1), **usage)
        return {**result, 'model': self.client.model, 'promptVersion': prompt.PROMPT_VERSION, 'usage': usage}

    def guide(self, material):
        """1. 확정된 계획 형식 검사 (ValueError → 400)
        2. 출력 전용 프롬프트를 한 번 호출하고 항목 ID 확인 (실패 → 502)
        """
        guide_prompt.check(material)
        started = time.monotonic()
        output, usage = self.client.structured(
            guide_prompt.SYSTEM, guide_prompt.user_content(material), 'study_guide',
            guide_prompt.schema(material), guide_prompt.max_output_tokens(material),
        )
        try:
            result = guide_prompt.result(material, output)
        except ValueError as error:
            raise RuntimeError(f'출력 검증 실패: {error}') from None
        log('안내 문구 완료', items=len(material['items']), seconds=round(time.monotonic() - started, 1), **usage)
        return {**result, 'model': self.client.model, 'promptVersion': guide_prompt.VERSION, 'usage': usage}

    def order(self, material):
        """1. 요청과 단원 목록 검사 (ValueError → 400)
        2. 단원 순서 프롬프트를 한 번 호출하고 빠진 단원 보충 (실패 → 502)
        """
        order_prompt.check(material)
        started = time.monotonic()
        output, usage = self.client.structured(
            order_prompt.SYSTEM, order_prompt.user_content(material), 'study_order',
            order_prompt.schema(material), order_prompt.max_output_tokens(material),
        )
        try:
            result = order_prompt.result(material, output)
        except ValueError as error:
            raise RuntimeError(f'출력 검증 실패: {error}') from None
        log('단원 순서 완료', units=len(material['units']), seconds=round(time.monotonic() - started, 1), **usage)
        return {**result, 'model': self.client.model, 'promptVersion': order_prompt.VERSION, 'usage': usage}


class ExtraService:
    """오래 걸리는 추가 학습자료를 제한시간이 긴 호출기로 만든다."""

    def __init__(self, client):
        self.client = gms.Gms(client.key, client.model, client.reasoning, EXTRA_TIMEOUT)

    def write(self, material):
        """1. 질문과 참고 자료 검사 (ValueError → 400)
        2. GMS 한 번 호출하고 블록 검사 (실패 → 502)
        """
        extra_prompt.check(material)
        started = time.monotonic()
        output, usage = self.client.structured(
            extra_prompt.SYSTEM, extra_prompt.user_content(material), 'study_extra',
            extra_prompt.schema(), extra_prompt.MAX_OUTPUT_TOKENS,
        )
        try:
            result = extra_prompt.result(output)
        except ValueError as error:
            raise RuntimeError(f'출력 검증 실패: {error}') from None
        log('추가 자료 완료', steps=len(result['steps']), seconds=round(time.monotonic() - started, 1), **usage)
        return {**result, 'model': self.client.model, 'promptVersion': extra_prompt.VERSION, 'usage': usage}


def log(message, **fields):
    """1. 사용자 입력 없이 처리 결과와 수치만 표준 출력에 기록"""
    detail = ' '.join(f'{key}={value}' for key, value in fields.items())
    print(f'[학습 에이전트] {message} {detail}'.strip(), flush=True)


class AgentHandler(BaseHTTPRequestHandler):
    """내부 인증과 크기·동시 실행 제한을 GMS 호출 전에 적용한다."""

    def setup(self):
        """요청을 보내지 않는 연결이 스레드를 오래 점유하지 못하게 한다."""
        self.request.settimeout(5)
        super().setup()

    def log_message(self, format, *args):
        """기본 접근 로그는 남기지 않는다 (처리 결과는 log로 기록)."""

    def do_POST(self):
        """1. 등록한 경로만 허용 (그 외 404)
        2. 토큰 불일치 401, 본문 크기·JSON 오류 400, 키 없는 기능·동시 실행 초과 503
        3. 재료 오류 400, 외부 호출·검증 실패 502, 성공 200
        """
        if self.path not in self.server.routes:
            return self.send_error(404)
        header = self.headers.get('Authorization', '').encode()
        if not compare_digest(header, self.server.authorization):
            log('인증 실패')
            return self.send_error(401)
        try:
            size = int(self.headers.get('Content-Length', 0))
            if not 0 < size <= BODY_MAX:
                log('본문 크기 오류', size=size)
                return self.send_error(400)
            material = json.loads(self.rfile.read(size))
        except (ValueError, OSError):
            log('본문 형식 오류')
            return self.send_error(400)

        run, slots = self.server.routes[self.path]
        if run is None or not slots.acquire(blocking=False):
            log('사용할 수 없음', path=self.path, reason='키 없음' if run is None else '동시 실행 초과')
            return self.send_error(503)
        try:
            answer = run(material)
        except ValueError as error:
            log('재료 오류', reason=str(error))
            return self.send_error(400)
        except (RuntimeError, KeyError, TypeError) as error:
            log('처리 실패', path=self.path, reason=str(error) if isinstance(error, RuntimeError) else type(error).__name__)
            return self.send_error(502)
        finally:
            slots.release()

        data = json.dumps(answer, ensure_ascii=False).encode()
        self.send_response(200)
        self.send_header('Content-Type', 'application/json; charset=utf-8')
        self.send_header('Cache-Control', 'no-store')
        self.send_header('Content-Length', str(len(data)))
        self.end_headers()
        self.wfile.write(data)


def lectures_or_refresh(service):
    """1. videoIds가 있으면 저장한 영상 정보 갱신, 없으면 과목별 강의 검색"""
    return lambda body: service.refresh(body) if isinstance(body, dict) and 'videoIds' in body else service.find(body)


def routes(client):
    """1. 경로마다 실행할 함수와 동시 실행 제한. 키가 없는 기능은 None (503)"""
    curriculum = CurriculumService(client)
    lecture = lectures.from_env(log)
    study = research.from_env(client, log)
    writing = BoundedSemaphore(4)
    return {
        '/curricula': (curriculum.plan, writing),
        '/guides': (curriculum.guide, writing),
        '/orders': (curriculum.order, writing),
        '/extras': (ExtraService(client).write, BoundedSemaphore(4)),
        '/pdf': (paper.answer, BoundedSemaphore(12)),
        '/lectures': (lectures_or_refresh(lecture) if lecture else None, BoundedSemaphore(8)),
        '/research': (study.run if study else None, BoundedSemaphore(1)),
    }


def main():
    """1. 내부 토큰(32자 이상)과 GMS 키 확인
    2. 기본값으로 루프백 8097에만 열기
    """
    if hasattr(sys.stdout, 'reconfigure'):
        sys.stdout.reconfigure(encoding='utf-8')
    token = os.environ.get('STUDY_AGENT_INTERNAL_TOKEN', '').strip()
    if len(token) < 32:
        raise SystemExit('STUDY_AGENT_INTERNAL_TOKEN(32자 이상)이 필요합니다.')
    client = gms.from_env()
    address = (os.environ.get('STUDY_AGENT_BIND_HOST', '127.0.0.1'), int(os.environ.get('STUDY_AGENT_PORT', '8097')))
    with ThreadingHTTPServer(address, AgentHandler) as server:
        server.authorization = ('Bearer ' + token).encode()
        server.routes = routes(client)
        log(f'준비 완료 ({address[0]}:{address[1]}, 모델 {client.model}, 추론 {client.reasoning or "기본"}, '
            f'강의 검색 {"켜짐" if server.routes["/lectures"][0] else "꺼짐"}, '
            f'공부법 조사 {"켜짐" if server.routes["/research"][0] else "꺼짐"})')
        server.serve_forever()


if __name__ == '__main__':
    main()
