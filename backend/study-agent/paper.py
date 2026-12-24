"""학습 자료와 문제지를 A4 PDF로 만든다. 설치된 Chrome 또는 Edge로 인쇄하므로 따로 설치할 패키지가 없다.
- 단원 자료(tools/study-material-pdf/build.py), 추가 학습자료와 문제지(server.py의 /pdf)가 함께 쓴다.
"""

from base64 import b64encode
from html import escape
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
from threading import BoundedSemaphore
from urllib.parse import quote

BROWSERS = ('Google/Chrome/Application/chrome.exe', 'Microsoft/Edge/Application/msedge.exe')
COMMANDS = ('google-chrome', 'chromium', 'chromium-browser', 'microsoft-edge')
NUMBERS = '①②③④⑤⑥⑦⑧⑨'
QUESTIONS_MAX = 30
# 한꺼번에 세 개만 인쇄하고 나머지는 차례를 기다린다. 기다림과 인쇄를 합쳐 Spring 읽기 제한 40초보다 짧게 한다.
PRINTERS = BoundedSemaphore(3)
WAIT_SECONDS = 10
PRINT_SECONDS = 25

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


# 문제지는 실제 시험지처럼 두 단으로 나눈다.
SHEET_STYLE = """
@page { size: A4; margin: 14mm 13mm 16mm;
  @bottom-center { content: counter(page) " / " counter(pages); font: 9pt 'Batang', serif; } }
* { box-sizing: border-box; }
body { margin: 0; color: #111; font: 10pt/1.6 'Nanum Myeongjo', 'Batang', 'AppleMyungjo', serif;
  word-break: keep-all; overflow-wrap: anywhere; print-color-adjust: exact; -webkit-print-color-adjust: exact; }
header { margin-bottom: 5mm; padding-bottom: 2.5mm; border-bottom: 2.5pt solid #111; }
h1 { margin: 0; font-size: 20pt; line-height: 1.3; }
header p { margin: 1mm 0 0; font-size: 9.5pt; }
main, .answers { columns: 2; column-gap: 10mm; column-rule: .6pt solid #111; }
.q, .ex { break-inside: avoid; }
.q { padding-bottom: 6mm; }
.stem { margin: 0; }
.stem { padding-left: 7mm; text-indent: -7mm; font-weight: 700; }
.stem b { display: inline-block; width: 7mm; text-indent: 0; }
.box { margin: 2mm 0 0 7mm; padding: 1.8mm 2.5mm; border: .6pt solid #111; white-space: pre-line; }
pre, .sql { font: 9pt/1.55 Consolas, 'Malgun Gothic', monospace; white-space: pre-wrap; }
pre.box { white-space: pre-wrap; }
table { margin: 2mm 0 0 7mm; border-collapse: collapse; font-size: 9pt; }
caption { text-align: left; }
th, td { padding: .5mm 2mm; border: .6pt solid #111; text-align: center; overflow-wrap: break-word; }
th { background: #ececec; font-weight: 400; }
/* 열이 6개 이상인 표는 단 너비를 넘지 않게 낱말도 나눈다 */
:is(th, td):nth-last-child(n+6), :is(th, td):nth-last-child(n+6) ~ * { overflow-wrap: anywhere; }
ol { margin: 1.5mm 0 0 7mm; padding: 0; list-style: none; }
li { padding: .4mm 0 .4mm 5mm; text-indent: -5mm; }
.last { break-before: page; }
.keys { width: 100%; margin: 0 0 5mm; table-layout: fixed; }
.keys td { padding: .8mm 0; }
.ex { padding-bottom: 4mm; font-size: 9pt; line-height: 1.55; }
.ex p { margin: 0; }
.ex ol { margin: .5mm 0 0; color: #333; }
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


def document(title, lines, steps):
    """1. 표지 제목과 차례 → 단계별 본문 → 새 쪽에 정답과 해설"""
    paper = Paper()
    body, answers = [], []
    for index, step in enumerate(steps, 1):
        first = len(paper.answers)
        body.append(f'<section><h2>{index}. {escape(step["title"])}</h2>'
                    + ''.join(paper.block(block) for block in step['blocks']) + '</section>')
        found = paper.answers[first:]
        if found:
            answers.append(f'<h3>{index}. {escape(step["title"])}</h3>' + ''.join(
                f'<div class="answer"><span class="no">문제 {first + i}</span>{text}</div>'
                for i, text in enumerate(found, 1)))
    toc = ''.join(f'<div>{i}. {escape(step["title"])}</div>' for i, step in enumerate(steps, 1))
    # 쪽 아래 이름은 CSS 문자열이라 따옴표와 태그 기호를 뺀다.
    footer = ''.join(letter for letter in title if letter not in '\\"<>\n')
    return (f'<!doctype html><html lang="ko"><meta charset="utf-8"><title>{escape(title)}</title>'
            f'<style>{STYLE.replace("__TITLE__", footer)}</style>'
            f'<header><h1>{escape(title)}</h1><p>{"<br>".join(map(escape, lines))}</p></header><nav>{toc}</nav>'
            + ''.join(body) + '<section class="answers"><h2>정답과 해설</h2>' + ''.join(answers) + '</section></html>')


def sheet(title, lines, questions):
    """1. 두 단 문제지 → 새 쪽에 정답표와 해설 (정답 번호는 1~4)"""
    body, answers = [], []
    for index, item in enumerate(questions, 1):
        passage = f'<p class="box">{escape(item["passage"])}</p>' if item['passage'] else ''
        code = f'<pre class="box">{escape(item["code"])}</pre>' if item['code'] else ''
        tables = ''.join(table(block, f'[{block["name"]}]' if block['name'] else '') for block in item['tables'])
        kind = ' class="sql"' if item['choiceIsSql'] else ''
        choices = ''.join(f'<li{kind}>{NUMBERS[i]} {escape(text)}</li>' for i, text in enumerate(item['choices']))
        body.append(f'<div class="q"><p class="stem"><b>{index}.</b>{escape(item["stem"])}</p>'
                    f'{passage}{tables}{code}<ol>{choices}</ol></div>')
        reasons = ''.join(f'<li>{NUMBERS[i]} {escape(text)}</li>' for i, text in enumerate(item['reasons'], 0))
        answers.append(f'<div class="ex"><p><b>{index}. {NUMBERS[item["answer"] - 1]}</b> {escape(item["explain"])}</p>'
                       f'<ol>{reasons}</ol></div>')
    keys = ''
    for start in range(0, len(questions), 10):
        row = questions[start:start + 10]
        keys += ('<tr>' + ''.join(f'<th>{start + i}</th>' for i in range(1, len(row) + 1)) + '</tr><tr>'
                 + ''.join(f'<td>{NUMBERS[item["answer"] - 1]}</td>' for item in row) + '</tr>')
    return (f'<!doctype html><html lang="ko"><meta charset="utf-8"><title>{escape(title)}</title><style>{SHEET_STYLE}</style>'
            f'<header><h1>{escape(title)}</h1><p>{"<br>".join(map(escape, lines))}</p></header><main>{"".join(body)}</main>'
            f'<header class="last"><h1>정답과 해설</h1></header><table class="keys">{keys}</table>'
            f'<div class="answers">{"".join(answers)}</div></html>')


def browser():
    for folder in ('PROGRAMFILES', 'PROGRAMFILES(X86)', 'LOCALAPPDATA'):
        for name in BROWSERS:
            path = Path(os.environ.get(folder, '')) / name
            if path.is_file():
                return path
    for name in COMMANDS:
        if path := shutil.which(name):
            return path
    raise RuntimeError('Chrome 또는 Edge가 필요합니다.')


def printed(html):
    """1. 차례를 기다린 뒤 인쇄, 너무 오래 밀리면 RuntimeError"""
    if not PRINTERS.acquire(timeout=WAIT_SECONDS):
        raise RuntimeError('PDF 인쇄가 밀려 있습니다.')
    try:
        return print_page(html)
    finally:
        PRINTERS.release()


def print_page(html):
    """1. 임시 폴더에서 인쇄해 PDF 바이트 반환, 실패하면 RuntimeError"""
    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as folder:
        page, target = Path(folder) / 'page.html', Path(folder) / 'page.pdf'
        page.write_text(html, encoding='utf-8')
        try:
            subprocess.run([browser(), '--headless', '--disable-gpu', '--no-first-run', '--no-pdf-header-footer',
                            f'--user-data-dir={folder}/profile', f'--print-to-pdf={target}', page.as_uri()],
                           check=True, capture_output=True, timeout=PRINT_SECONDS)
            data = target.read_bytes()
        except (OSError, subprocess.SubprocessError) as error:
            raise RuntimeError(f'PDF 인쇄 실패 ({type(error).__name__})') from None
    if not data.startswith(b'%PDF'):
        raise RuntimeError('PDF 인쇄 실패')
    return data


def answer(material):
    """1. 단계(steps)는 학습 자료, 문제(questions)는 문제지로 인쇄해 {'pdf': base64} 반환
    2. 형식이 다르면 ValueError, 브라우저가 없거나 인쇄에 실패하면 RuntimeError
    """
    try:
        title, lines = str(material['title']), [str(line) for line in material['lines']]
        if material.get('steps'):
            html = document(title, lines, material['steps'])
        else:
            assert 0 < len(material['questions']) <= QUESTIONS_MAX
            html = sheet(title, lines, material['questions'])
    except (KeyError, TypeError, IndexError, AssertionError, AttributeError):
        raise ValueError('PDF 재료') from None
    return {'pdf': b64encode(printed(html)).decode()}
