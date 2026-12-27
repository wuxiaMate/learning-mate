"""OpenAI Responses API 호출. 키는 요청 헤더에만 쓰고 오류 문구에 공급자 응답을 넣지 않는다."""

import json
import os
from urllib.error import HTTPError, URLError
from urllib.request import HTTPRedirectHandler, Request, build_opener

RESPONSES_URL = 'https://api.openai.com/v1/responses'


class NoRedirect(HTTPRedirectHandler):
    """OpenAI 인증 헤더가 다른 주소로 넘어가지 않도록 리디렉션을 따르지 않는다."""

    def redirect_request(self, req, fp, code, msg, headers, newurl):
        """리디렉션은 HTTP 오류로 돌려 자동 재호출을 막는다."""
        return None


def post_json(url, payload, *, service, key=None, timeout=5):
    """JSON 요청을 한 번 보내고 실패는 인증 정보 없는 RuntimeError로 바꾼다."""
    headers = {'Content-Type': 'application/json'}
    if key:
        headers['Authorization'] = f'Bearer {key}'
    request = Request(url, data=json.dumps(payload).encode('utf-8'), headers=headers)
    try:
        with build_opener(NoRedirect()).open(request, timeout=timeout) as response:
            return json.load(response)
    except HTTPError as error:
        raise RuntimeError(f'{service} 요청 실패 (HTTP {error.code}).') from None
    except (URLError, OSError):
        raise RuntimeError(f'{service}에 연결하지 못했거나 응답 시간이 초과됐습니다.') from None
    except ValueError:
        raise RuntimeError(f'{service} 응답이 JSON 형식이 아닙니다.') from None


class OpenAi:
    """모델·추론 강도·제한시간을 고정한 Responses API 호출기."""

    def __init__(self, key, model, reasoning, timeout):
        self.key = key
        self.model = model
        self.reasoning = reasoning
        self.timeout = timeout

    def structured(self, system, user, name, schema, max_output_tokens):
        """1. 시스템·사용자 입력과 strict json_schema로 한 번 호출 (재시도 없음)
        2. 출력 텍스트를 JSON으로 읽어 결과와 토큰 사용량 반환
        3. 응답 형식이 다르거나 거절·미완료면 RuntimeError
        """
        payload = {
            'model': self.model,
            'input': [
                {'role': 'system', 'content': system},
                {'role': 'user', 'content': user},
            ],
            'text': {'format': {'type': 'json_schema', 'name': name, 'schema': schema, 'strict': True}},
            'max_output_tokens': max_output_tokens,
        }
        if self.reasoning:
            payload['reasoning'] = {'effort': self.reasoning}
        response = post_json(RESPONSES_URL, payload, service='OpenAI', key=self.key, timeout=self.timeout)
        if response.get('status') not in (None, 'completed'):
            raise RuntimeError('OpenAI 응답이 완료되지 않았습니다.')
        text = output_text(response)
        try:
            data = json.loads(text)
        except (TypeError, ValueError):
            raise RuntimeError('OpenAI 출력이 JSON 형식이 아닙니다.') from None
        usage = response.get('usage') or {}
        return data, {'input': usage.get('input_tokens'), 'output': usage.get('output_tokens')}


def output_text(response):
    """1. message 출력의 output_text를 이어 붙임, 거절(refusal)이면 RuntimeError"""
    parts = []
    for item in response.get('output') or []:
        if item.get('type') != 'message':
            continue
        for content in item.get('content') or []:
            if content.get('type') == 'refusal':
                raise RuntimeError('OpenAI가 응답을 거절했습니다.')
            if content.get('type') == 'output_text':
                parts.append(content.get('text', ''))
    if not parts:
        raise RuntimeError('OpenAI 출력이 비어 있습니다.')
    return ''.join(parts)


def from_env():
    """1. 키·모델·추론 강도·제한시간을 환경 변수에서 읽음 (키 없으면 실행 중단)"""
    key = os.environ.get('OPENAI_API_KEY', '').strip()
    if not key:
        raise SystemExit('OPENAI_API_KEY가 필요합니다.')
    return OpenAi(
        key,
        os.environ.get('STUDY_AGENT_MODEL', 'gpt-6-luna').strip(),
        os.environ.get('STUDY_AGENT_REASONING', 'low').strip(),
        int(os.environ.get('STUDY_AGENT_OPENAI_TIMEOUT', '35')),
    )
