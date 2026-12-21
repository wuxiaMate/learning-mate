"""Spring에서만 호출하는 학습 에이전트 서버. 받은 재료로 GMS에 1주일 커리큘럼을 요청하고 검증한다."""

from hmac import compare_digest
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import json
import os
import sys
from threading import BoundedSemaphore
import time

import gms
import prompt
import validate

BODY_MAX = 32 * 1024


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
            prompt.COACHING if material.get('coachingOnly') else prompt.SYSTEM,
            prompt.user_content(material), 'weekly_curriculum',
            prompt.schema(material), prompt.max_output_tokens(material),
        )
        try:
            result = validate.plan(material, prompt.subject_codes(material), output)
        except ValueError as error:
            raise RuntimeError(f'출력 검증 실패: {error}') from None
        log('계획 완료', slots=len(material['slots']), seconds=round(time.monotonic() - started, 1), **usage)
        return {**result, 'model': self.client.model, 'promptVersion': prompt.PROMPT_VERSION, 'usage': usage}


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
        """1. 경로 /curricula만 허용 (그 외 404)
        2. 토큰 불일치 401, 본문 크기·JSON 오류 400, 동시 실행 4개 초과 503
        3. 재료 오류 400, GMS·검증 실패 502, 성공 200
        """
        if self.path != '/curricula':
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

        if not self.server.slots.acquire(blocking=False):
            return self.send_error(503)
        try:
            answer = self.server.curriculum.plan(material)
        except ValueError as error:
            log('재료 오류', reason=str(error))
            return self.send_error(400)
        except (RuntimeError, KeyError, TypeError) as error:
            log('계획 실패', reason=str(error) if isinstance(error, RuntimeError) else type(error).__name__)
            return self.send_error(502)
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
    """1. 내부 토큰(32자 이상)과 GMS 키 확인
    2. 기본값으로 루프백 8097에만 열고 동시 실행 4개로 제한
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
        server.curriculum = CurriculumService(client)
        server.slots = BoundedSemaphore(4)
        log(f'준비 완료 ({address[0]}:{address[1]}, 모델 {client.model}, 추론 {client.reasoning or "기본"})')
        server.serve_forever()


if __name__ == '__main__':
    main()
