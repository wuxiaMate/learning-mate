"""단원별 학습 자료(JSON)를 종이로 풀 수 있는 A4 PDF로 만든다.

실행: python tools/study-material-pdf/build.py
- backend/src/main/resources/studyagent/materials/*.json을 모두 읽어 같은 폴더의 pdf/에 저장한다.
- 파일 이름은 {종목 코드}-{단계}-{단원 번호}.pdf이고, 단원 번호는 시험 지식의 단원 순서로 정한다. (서버와 같은 규칙)
- 설치된 Chrome 또는 Edge로 인쇄하므로 따로 설치할 패키지가 없다.
- 학습 자료 JSON을 고치면 다시 실행한다.
"""

from concurrent.futures import ThreadPoolExecutor
import json
from pathlib import Path
import sys

REPO = Path(__file__).resolve().parents[2]
ROOT = REPO / 'backend/src/main/resources/studyagent'
sys.path.insert(0, str(REPO / 'backend/study-agent'))

from paper import document, printed


def save(html, target):
    """1. 인쇄에 성공했을 때만 기존 파일을 바꿈"""
    data = printed(html)
    target.write_bytes(data)
    return f'{target.name} {len(data) // 1024}KB'


def main():
    sys.stdout.reconfigure(encoding='utf-8')
    exams = {}
    for path in (ROOT / 'knowledge').glob('*.json'):
        exam = json.loads(path.read_text(encoding='utf-8'))
        exams[exam['code']] = exam
    output = ROOT / 'materials/pdf'
    output.mkdir(exist_ok=True)
    jobs = []
    for path in sorted((ROOT / 'materials').glob('*.json')):
        file = json.loads(path.read_text(encoding='utf-8'))
        exam = exams[file['targetCode']]
        edition = next(e for e in exam['editions'] if e['effectiveFrom'] == file['editionFrom'])
        stage = edition['stages'][file['stage'] - 1]
        subject = next(s for s in stage['subjects'] if s['code'] == file['subject'])
        for unit in file['units']:
            key = f'{subject["code"]}-{subject["topics"].index(unit["name"])}'
            html = document(unit['name'], [f'{exam["name"]} {stage["label"]} · {subject["name"]}',
                                           '정답과 해설은 맨 뒤에 있어요. AI가 작성한 학습 자료예요.'], unit['steps'])
            jobs.append((html, output / f'{file["targetCode"]}-{file["stage"]}-{key}.pdf'))
    with ThreadPoolExecutor(2) as pool:
        for line in pool.map(lambda job: save(*job), jobs):
            print(line)


if __name__ == '__main__':
    main()
