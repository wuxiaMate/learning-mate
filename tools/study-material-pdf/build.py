"""단원별 학습 자료(JSON)를 종이로 풀 수 있는 A4 PDF로 만든다.

실행: python tools/study-material-pdf/build.py
- backend/src/main/resources/studyagent/materials/*.json을 모두 읽어 같은 폴더의 pdf/에 저장한다.
- 파일 이름은 {종목 코드}-{단계}-{단원 번호}.pdf이고, 단원 번호는 시험 지식의 단원 순서로 정한다. (서버와 같은 규칙)
- 설치된 Chrome 또는 Edge로 인쇄하므로 따로 설치할 패키지가 없다.
- 학습 자료 JSON을 고치면 다시 실행한다.
"""

from concurrent.futures import ThreadPoolExecutor
from html import escape
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
from urllib.parse import quote

ROOT = Path(__file__).resolve().parents[2] / 'backend/src/main/resources/studyagent'
BROWSERS = ('Google/Chrome/Application/chrome.exe', 'Microsoft/Edge/Application/msedge.exe')
NUMBERS = '①②③④⑤⑥⑦⑧⑨'

STYLE = """
@page { size: A4; margin: 17mm 16mm 18mm;
  @bottom-left { content: "LearningMate · __TITLE__"; color: #777; font: 8pt 'Malgun Gothic'; }
  @bottom-right { content: counter(page) " / " counter(pages); color: #777; font: 8pt 'Malgun Gothic'; } }
* { box-sizing: border-box; }
body { margin: 0; color: #1d1d1d; font: 10pt/1.65 'Malgun Gothic', 'Apple SD Gothic Neo', sans-serif;
  word-break: keep-all; overflow-wrap: anywhere; print-color-adjust: exact; -webkit-print-color-adjust: exact; }
h1 { margin: 0; font-size: 21pt; line-height: 1.3; }
h2 { margin: 26pt 0 8pt; padding: 0 0 4pt; border-bottom: 1.5pt solid #9e3c32; font-size: 15pt; line-height: 1.35; }
h3 { margin: 14pt 0 5pt; font-size: 11.5pt; }
h2, h3, caption { break-after: avoid; }
p, ul, ol { margin: 0 0 6pt; }
ul, ol { padding-left: 17pt; }
header { padding-bottom: 10pt; border-bottom: 2.5pt solid #1c343c; }
header p { margin: 4pt 0 0; color: #555; }
nav { margin-top: 12pt; padding: 9pt 14pt; border: .7pt solid #ccc; border-radius: 4pt; columns: 2; }
nav div { break-inside: avoid; }
code { padding: 0 3pt; border-radius: 2pt; background: #f1ead9; font: .95em Consolas, 'Malgun Gothic', monospace; }
pre { margin: 0 0 8pt; padding: 7pt 10pt; border: .7pt solid #c9c2b3; border-left: 3pt solid #1c343c; background: #f8f6f1;
  font: 9pt/1.5 Consolas, 'Malgun Gothic', monospace; white-space: pre-wrap; break-inside: avoid; }
table { margin: 0 0 9pt; border-collapse: collapse; font-size: 9pt; }
caption { padding-bottom: 2pt; color: #555; text-align: left; }
th, td { padding: 3pt 8pt; border: .7pt solid #b9b3a5; text-align: left; }
th { background: #ebefe4; }
tr, .note, .flow > div, .quiz, .recall, .answer { break-inside: avoid; }
.note { margin: 0 0 8pt; padding: 7pt 11pt; border-left: 3pt solid #5f7d56; background: #f0f4ec; }
.note.trap { border-color: #9e3c32; background: #fbefea; }
.note p { margin: 2pt 0 0; }
.flow { margin: 0 0 8pt; }
.flow > div { margin-bottom: 5pt; }
.flow b { display: block; font-size: 9pt; }
.flow span { display: inline-block; margin: 2pt 0; padding: 1pt 7pt; border: .7pt solid #444; border-radius: 3pt; }
.quiz, .recall { margin: 9pt 0; padding: 8pt 12pt; border: .8pt solid #999; border-radius: 4pt; }
.quiz ol { margin: 5pt 0 0; padding: 0; list-style: none; }
.quiz li { padding: 1.5pt 0; }
.recall i { display: block; height: 19pt; border-bottom: .5pt solid #bbb; }
.no { color: #9e3c32; font-weight: 700; }
.answers { break-before: page; }
.answer { margin-bottom: 8pt; }
.answer p { margin: 1pt 0 0; }
.answer .why { color: #555; font-size: 9pt; }
a { color: #1c4f8a; }
"""


def rich(text):
    """`백틱`은 코드, **별표 두 개**는 강조. 나머지 글자는 태그가 있어도 그대로 보이게 바꾼다."""
    parts = []
    for index, part in enumerate(text.split('`')):
        if index % 2:
            parts.append(f'<code>{escape(part)}</code>')
        else:
            parts += [f'<strong>{escape(p)}</strong>' if i % 2 else escape(p) for i, p in enumerate(part.split('**'))]
    return ''.join(parts)


def table(block, caption):
    def cell(value):
        return 'NULL' if value is None else escape(str(value))
    head = ''.join(f'<th>{escape(column)}</th>' for column in block['columns'])
    rows = ''.join('<tr>' + ''.join(f'<td>{cell(v)}</td>' for v in row) + '</tr>' for row in block['rows'])
    rows = rows or f'<tr><td colspan="{len(block["columns"])}">결과 없음 (0행)</td></tr>'
    return f'<table><caption>{escape(caption or "")}</caption><thead><tr>{head}</tr></thead><tbody>{rows}</tbody></table>'


class Paper:
    """단원 하나의 본문과, 뒤에 모아 둘 정답을 함께 만든다."""

    def __init__(self):
        self.answers = []

    def number(self, answer):
        self.answers.append(answer)
        return f'<span class="no">문제 {len(self.answers)}</span>'

    def block(self, block):
        kind = block['type']
        if kind == 'heading':
            return f'<h3>{escape(block["text"])}</h3>'
        if kind == 'text':
            return f'<p>{rich(block["text"])}</p>'
        if kind == 'list':
            tag = 'ol' if block.get('ordered') else 'ul'
            return f'<{tag}>' + ''.join(f'<li>{rich(item)}</li>' for item in block['items']) + f'</{tag}>'
        if kind == 'note':
            trap = block['kind'] == 'trap'
            return (f'<div class="note{" trap" if trap else ""}"><strong>{"주의" if trap else "도움말"} · '
                    f'{escape(block["title"])}</strong><p>{rich(block["text"])}</p></div>')
        if kind == 'flow':
            rows = ''.join(
                f'<div><b>{escape(row["label"])}</b>'
                + (' → ' if row.get('arrow') else ' ').join(f'<span>{escape(item)}</span>' for item in row['items'])
                + '</div>' for row in block['rows'])
            return f'<div class="flow">{rows}</div>'
        if kind == 'link':
            url = 'https://www.youtube.com/results?search_query=' + quote(block['query'])
            return f'<p><a href="{url}">▶ {escape(block["text"])}</a></p>'
        if kind == 'recall':
            label = self.number(f'<p>{rich(block["answer"])}</p>')
            return f'<div class="recall">{label} {rich(block["question"])}<i></i><i></i></div>'
        if kind == 'quiz':
            right = block['answer']
            wrong = ''.join(f'<p class="why">{NUMBERS[i]} {rich(why)}</p>'
                            for i, why in enumerate(block['why']) if i != right)
            label = self.number(f'<p><strong>{NUMBERS[right]} {escape(str(block["choices"][right]))}</strong><br>'
                                f'{rich(block["why"][right])}</p>{wrong}')
            code = f'<pre>{escape(block["code"])}</pre>' if block.get('code') else ''
            choices = ''.join(f'<li>{NUMBERS[i]} {escape(str(c))}</li>' for i, c in enumerate(block['choices']))
            return f'<div class="quiz"><p>{label} <strong>{rich(block["question"])}</strong></p>{code}<ol>{choices}</ol></div>'
        if kind in ('table', 'sql', 'code'):
            code = f'<pre>{escape(block["code"])}</pre>' if block.get('code') else ''
            caption = '실행 결과' if kind == 'sql' else block.get('caption')
            return code + (table(block, caption) if block.get('columns') else '')
        raise ValueError(f'모르는 블록: {kind}')


def document(exam, subject, unit):
    """1. 표지 제목과 차례 → 단계별 본문 → 새 쪽에 정답과 해설"""
    paper = Paper()
    body, answers = [], []
    for index, step in enumerate(unit['steps'], 1):
        first = len(paper.answers)
        body.append(f'<section><h2>{index}. {escape(step["title"])}</h2>'
                    + ''.join(paper.block(block) for block in step['blocks']) + '</section>')
        found = paper.answers[first:]
        if found:
            answers.append(f'<h3>{index}. {escape(step["title"])}</h3>' + ''.join(
                f'<div class="answer"><span class="no">문제 {first + i}</span>{text}</div>'
                for i, text in enumerate(found, 1)))
    toc = ''.join(f'<div>{i}. {escape(step["title"])}</div>' for i, step in enumerate(unit['steps'], 1))
    title = escape(unit['name'])
    style = STYLE.replace('__TITLE__', unit['name'].replace('\\', '').replace('"', ''))
    return (f'<!doctype html><html lang="ko"><meta charset="utf-8"><title>{title}</title><style>{style}</style>'
            f'<header><h1>{title}</h1><p>{escape(exam)} · {escape(subject)}<br>'
            f'정답과 해설은 맨 뒤에 있어요. AI가 작성한 학습 자료예요.</p></header><nav>{toc}</nav>'
            + ''.join(body) + '<section class="answers"><h2>정답과 해설</h2>' + ''.join(answers) + '</section></html>')


def browser():
    for folder in ('PROGRAMFILES', 'PROGRAMFILES(X86)', 'LOCALAPPDATA'):
        for name in BROWSERS:
            path = Path(os.environ.get(folder, '')) / name
            if path.is_file():
                return path
    raise SystemExit('Chrome 또는 Edge가 필요합니다.')


def render(program, html, target):
    """1. 임시 폴더에서 인쇄해 성공했을 때만 기존 파일을 바꿈"""
    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as folder:
        page, printed = Path(folder) / 'page.html', Path(folder) / 'page.pdf'
        page.write_text(html, encoding='utf-8')
        subprocess.run([program, '--headless', '--disable-gpu', '--no-pdf-header-footer', f'--user-data-dir={folder}/profile',
                        f'--print-to-pdf={printed}', page.as_uri()], check=True, capture_output=True, timeout=120)
        data = printed.read_bytes()
    if not data.startswith(b'%PDF'):
        raise RuntimeError(f'{target.name} 인쇄 실패')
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
            html = document(f'{exam["name"]} {stage["label"]}', subject['name'], unit)
            jobs.append((html, output / f'{file["targetCode"]}-{file["stage"]}-{key}.pdf'))
    program = browser()
    with ThreadPoolExecutor(2) as pool:
        for line in pool.map(lambda job: render(program, *job), jobs):
            print(line)


if __name__ == '__main__':
    main()
