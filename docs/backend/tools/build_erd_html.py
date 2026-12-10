"""00-erd.md → 00-erd.html 생성기.

사용법 (저장소 루트에서):
    python docs/backend/tools/build_erd_html.py

- 머리(CSS)와 아래쪽 스크립트·확대 창은 지금 00-erd.html에서 그대로 가져오고, 본문만 md로 다시 만듦
- 도메인 다이어그램은 표의 키 컬럼(PK·FK·UNIQUE)만 그리고, 관계선은 md 도메인 다이어그램에서 가져옴
- 외부 라이브러리 없음 (표준 라이브러리만)
"""
import html
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MD = ROOT / '00-erd.md'
OUT = ROOT / '00-erd.html'

SECTION_IDS = {
    '0': 's-scope', '1': 's-principles', '2': 's-map', '3': 's-common', '5': 's-enums', '6': 's-deletion',
    '7': 's-time', '8': 's-impl', '9': 's-incidents', '10': 's-checks', '11': 's-diff', '12': 's-phases',
    '13': 's-decisions', '14': 's-decided', '15': 's-frontend', '16': 's-v5',
}
NAV_TITLES = {'2': '전체 지도'}
DOMAINS = {
    '4-1': ('d-account', '1단계', '01 인증 명세의 두 테이블에 약관 동의 이력, 설정, 날짜별 하루 목표를 더했어요.'),
    '4-2': ('d-taxonomy', '1~2 · 4단계', '과목은 지우면 모든 곳에서 사라지고, 시험은 숨기기만 해요. 국가자격 시험일정은 모두가 같이 쓰는 공공데이터 캐시예요.'),
    '4-3': ('d-plan', '2 · 4단계', '시작·끝을 시각으로 저장해 자정을 넘을 수 있어요. 반복 계획과 학습 에이전트 커리큘럼은 날짜별 계획 칸으로 펼쳐요.'),
    '4-4': ('d-focus', '1단계', '이벤트가 원본이고, 구간과 결과 컬럼은 그 원본으로 계산한 값이에요. 순공은 끝난 수련만 세요.'),
    '4-5': ('d-growth', '3 · 4단계', '판정과 원장을 나눴어요. 퀘스트 보상도 원장에 쌓고, 화산파 랭킹은 매시 스냅숏으로 보여요.'),
    '4-6': ('d-room', '3 · 4단계', '계속 유지되는 방이에요. 멤버가 방 닉네임과 자리 모습을 갖고, 입장할 때마다 참여 기록 1행을 남겨요.'),
}
DIAGRAM_CAPTION = '키 컬럼(PK·FK·UNIQUE)만 그렸어요. 전체 컬럼은 아래 표에 있어요. 상자 이름 옆의 빈 상자는 다른 도메인 테이블이에요.'
MAP_LEDE = '화살표는 FK의 부모 → 자식이에요. <code>users</code>는 거의 모든 테이블의 주인이라 소유 선은 생략했어요. 상자를 누르면 그 테이블 명세로 이동해요.'
LEGEND = ('<div class="legend"><span><i class="sw sw-base"></i>일반 테이블</span><span><i class="sw sw-origin"></i>원본 · 추가만</span>'
          '<span><i class="sw sw-derived"></i>계산 결과</span><span><i class="sw sw-cache"></i>캐시</span></div>')

sources = []


# ------------------------------------------------------------
# 1. 인라인 마크다운
# ------------------------------------------------------------
def inline(text):
    """
    인라인 변환
    1. 코드 구간을 자리표시로 빼 두고 나머지를 HTML 이스케이프
    2. 링크·굵게·취소선 변환 후 코드 구간 복원
    """
    codes = []

    def keep(m):
        codes.append('<code>' + html.escape(m.group(1), quote=False) + '</code>')
        return f'\x00{len(codes) - 1}\x00'

    text = re.sub(r'`([^`]+)`', keep, text)
    text = html.escape(text, quote=False).replace('"', '&quot;')
    text = re.sub(r'\[([^\]]+)\]\(([^)]+)\)', lambda m: f'<a href="{m.group(2)}">{m.group(1)}</a>', text)
    text = re.sub(r'\*\*(.+?)\*\*', r'<strong>\1</strong>', text)
    text = re.sub(r'~~(.+?)~~', r'<del>\1</del>', text)
    return re.sub(r'\x00(\d+)\x00', lambda m: codes[int(m.group(1))], text)


def plain(text):
    text = re.sub(r'[`*~]', '', text)
    return re.sub(r'\[([^\]]+)\]\([^)]+\)', r'\1', text)


# ------------------------------------------------------------
# 2. 블록 마크다운
# ------------------------------------------------------------
def split_row(line):
    cells = line.strip().strip('|').split('|')
    return [c.strip() for c in cells]


def render_table(lines):
    head = split_row(lines[0])
    body = [split_row(line) for line in lines[2:]]
    out = ['<div class="table-scroll"><table class="md-table"><thead><tr>']
    out += [f'<th>{inline(c)}</th>' for c in head]
    out.append('</tr></thead><tbody>')
    for row in body:
        out.append('<tr>' + ''.join(f'<td>{inline(c)}</td>' for c in row) + '</tr>')
    out.append('</tbody></table></div>')
    return ''.join(out)


def render_code(lang, code):
    if lang == 'mermaid':
        sources.append(code)
        return figure(len(sources) - 1)
    label = f'<span class="code-lang">{lang}</span>' if lang else ''
    return f'<pre class="code">{label}<code>{html.escape(code, quote=False)}</code></pre>'


def figure(index, extra=''):
    return (f'<figure class="diagram {extra}" data-mmd="{index}"><div class="diagram-tools"><button type="button" '
            f'class="ghost-btn" data-zoom="{index}">크게 보기</button></div><div class="diagram-body" id="mmd-{index}">'
            '<p class="diagram-wait">다이어그램을 그리는 중…</p></div></figure>')


def render_list(lines, start):
    """
    목록 변환
    1. 같은 들여쓰기의 '- ' 또는 '1. ' 줄을 항목으로 묶음
    2. 더 깊게 들여쓴 줄(하위 목록·코드·이어진 문장)은 항목 본문으로 다시 블록 변환
    3. 변환한 HTML과 다음에 읽을 줄 번호 반환
    """
    indent = len(lines[start]) - len(lines[start].lstrip())
    ordered = bool(re.match(r'\s*\d+\. ', lines[start]))
    tag = 'ol' if ordered else 'ul'
    items = []
    i = start
    marker = re.compile(r'(\s*)(- |\d+\. )(.*)')
    while i < len(lines):
        line = lines[i]
        m = marker.match(line)
        if m and len(m.group(1)) == indent:
            items.append([m.group(3)])
            i += 1
            continue
        if line.strip() == '':
            nxt = next((k for k in range(i + 1, len(lines)) if lines[k].strip()), None)
            if nxt is None:
                break
            nm = marker.match(lines[nxt])
            deeper = len(lines[nxt]) - len(lines[nxt].lstrip()) > indent
            if (nm and len(nm.group(1)) == indent) or deeper:
                items[-1].append('')
                i += 1
                continue
            break
        if len(line) - len(line.lstrip()) > indent:
            items[-1].append(line[indent + 2:] if line.startswith(' ' * (indent + 2)) else line.strip())
            i += 1
            continue
        break
    out = [f'<{tag}>']
    for item in items:
        first, rest = item[0], item[1:]
        body = inline(first)
        cont = []
        j = 0
        while j < len(rest) and rest[j] and not re.match(r'\s*(- |\d+\. |```)', rest[j]):
            cont.append(rest[j].strip())
            j += 1
        if cont:
            body += '\n' + inline(' '.join(cont))
        if j < len(rest):
            body += render_blocks(rest[j:])
        out.append(f'<li>{body}</li>')
    out.append(f'</{tag}>')
    return ''.join(out), i


def render_blocks(lines):
    out = []
    i = 0
    while i < len(lines):
        line = lines[i]
        stripped = line.strip()
        if not stripped or stripped == '---':
            i += 1
            continue
        if stripped.startswith('```'):
            lang = stripped[3:].strip()
            pad = len(line) - len(line.lstrip())
            j = i + 1
            code = []
            while not lines[j].strip().startswith('```'):
                code.append(lines[j][pad:] if lines[j].startswith(' ' * pad) else lines[j])
                j += 1
            out.append(render_code(lang, '\n'.join(code)))
            i = j + 1
            continue
        if stripped.startswith('|'):
            j = i
            while j < len(lines) and lines[j].strip().startswith('|'):
                j += 1
            out.append(render_table([l.strip() for l in lines[i:j]]))
            i = j
            continue
        if re.match(r'\s*(- |\d+\. )', line):
            block, i = render_list(lines, i)
            out.append(block)
            continue
        if stripped.startswith('#### '):
            out.append(f'<h4>{inline(stripped[5:])}</h4>')
            i += 1
            continue
        para = [stripped]
        j = i + 1
        while j < len(lines) and lines[j].strip() and not re.match(r'\s*(- |\d+\. |\||```|#)', lines[j]):
            para.append(lines[j].strip())
            j += 1
        out.append('<p>' + inline(' '.join(para)) + '</p>')
        i = j
    return ''.join(out)


# ------------------------------------------------------------
# 3. 테이블 카드
# ------------------------------------------------------------
def parse_table_heading(line):
    m = re.match(r'#### (~~)?`([a-z_]+)`(~~)? — (.+)', line)
    deleted = bool(m.group(1))
    rest = m.group(4).strip()
    sub = ''
    sm = re.match(r'(.*?)\s*\(([^()]*)\)\s*$', rest)
    if sm:
        rest, sub = sm.group(1).strip(), sm.group(2).strip()
    return m.group(2), rest, sub, deleted


def parse_columns(lines):
    rows = []
    for line in lines[2:]:
        cells = split_row(line)
        if len(cells) >= 5:
            rows.append(dict(name=cells[0], type=cells[1], cons=cells[2], desc=cells[3], note=cells[4]))
    return rows


def split_cons(cons):
    parts, depth, cur = [], 0, ''
    for ch in cons:
        if ch == '(':
            depth += 1
        elif ch == ')':
            depth -= 1
        if ch == ',' and depth == 0:
            parts.append(cur.strip())
            cur = ''
        else:
            cur += ch
    if cur.strip():
        parts.append(cur.strip())
    return parts


def cons_html(cons):
    """
    제약 칸 변환
    1. 쉼표로 나눈 토큰을 PK·FK·UNIQUE·NOT NULL·NULL 칩으로
    2. 생성 컬럼·기본값·CHECK 등 나머지는 글자 칩
    """
    if not cons:
        return ''
    out = []
    for raw in split_cons(cons):
        token = raw.replace('**', '')
        fk = re.match(r'FK → ([a-z_]+)', token)
        if token == 'PK':
            out.append('<span class="k k-pk">PK</span>')
        elif fk:
            out.append(f'<a class="k k-fk" href="#t-{fk.group(1)}">FK → {fk.group(1)}</a>')
            extra = token[fk.end():].strip()
            if extra:
                out.append(f'<span class="k-text">{inline(extra)}</span>')
        elif token == 'UNIQUE':
            out.append('<span class="k k-uk">UNIQUE</span>')
        elif token == 'NOT NULL':
            out.append('<span class="k k-nn">NOT NULL</span>')
        elif token == 'NULL':
            out.append('<span class="k k-null">NULL 가능</span>')
        elif token.startswith('생성 컬럼'):
            out.append('<span class="k-text">생성 컬럼</span>')
            if 'UNIQUE' in token:
                out.append(' <span class="k k-uk">UNIQUE</span>')
        else:
            out.append(f'<span class="k-text">{inline(raw)}</span>')
    return ''.join(out)


def keys_of(row):
    cons = row['cons'].replace('**', '')
    keys = []
    if re.search(r'(^|, )PK\b', cons):
        keys.append('PK')
    fk = re.search(r'FK → ([a-z_]+)', cons)
    if fk:
        keys.append('FK')
    if 'UNIQUE' in cons:
        keys.append('UK')
    return keys, (fk.group(1) if fk else None)


def card(table, all_tables):
    rows = table['rows']
    chips = []
    if table['origin']:
        chips.append('<span class="chip chip-origin">추가만 (수정·삭제 없음)</span>')
    if table['deleted']:
        chips.append('<span class="chip chip-plain">v0.7 삭제</span>')
    names = [r['name'] for r in rows]
    if rows and rows[0]['name'] == 'user_id' and 'PK' in rows[0]['cons']:
        chips.append('<span class="chip chip-plain">사용자와 1:1</span>')
    if any(n.startswith('deleted_at') for n in names):
        chips.append('<span class="chip chip-plain">soft delete</span>')
    if 'version' in names:
        chips.append('<span class="chip chip-plain">@Version</span>')
    if '신규' in table['sub']:
        chips.append('<span class="chip chip-plain">신규</span>')
    out = [f'<article class="tcard" id="t-{table["name"]}" data-search="{html.escape(table["search"].lower())}">',
           f'<header class="tcard-head"><div class="tcard-title"><h4><code>{table["name"]}</code></h4>'
           f'<span class="tcard-desc">{inline(table["desc"])}</span>'
           + (f'<span class="tcard-sub">{inline(table["sub"])}</span>' if table['sub'] else '')
           + f'</div><div class="chips">{"".join(chips)}</div></header>']
    if rows:
        out.append('<div class="table-scroll"><table class="cols"><thead><tr><th>컬럼</th><th>타입</th><th>키 · 제약</th>'
                   '<th>설명</th><th>비고 (역할)</th></tr></thead><tbody>')
        for r in rows:
            keys, _ = keys_of(r)
            name_html = ''.join(f'<code class="col-name">{html.escape(n.strip())}</code>' for n in r['name'].split('/'))
            empty = '<span class="c-empty">—</span>'
            out.append(f'<tr class="{"is-pk" if "PK" in keys else ""}"><td class="c-name">{name_html}</td>'
                       f'<td class="c-type"><code>{html.escape(r["type"])}</code></td>'
                       f'<td class="c-cons">{cons_html(r["cons"])}</td>'
                       f'<td class="c-desc">{inline(r["desc"]) if r["desc"] else empty}</td>'
                       f'<td class="c-note">{inline(r["note"]) if r["note"] else empty}</td></tr>')
        out.append('</tbody></table></div>')
        refs = []
        for r in rows:
            _, target = keys_of(r)
            if target:
                refs.append(f'<a class="rel-link" href="#t-{target}"><code>{r["name"]}</code> → {target}</a>')
        incoming = []
        for other in all_tables:
            if other['deleted'] or other['name'] == table['name']:
                continue
            for r in other['rows']:
                _, target = keys_of(r)
                if target == table['name']:
                    incoming.append(f'<a class="rel-link" href="#t-{other["name"]}">{other["name"]}.<code>{r["name"]}</code></a>')
        rels = ''
        if refs:
            rels += '<div class="rel"><span class="rel-label">참조</span>' + ''.join(refs) + '</div>'
        if incoming:
            rels += '<div class="rel"><span class="rel-label">참조됨</span>' + ''.join(incoming) + '</div>'
        if rels:
            out.append(f'<div class="rels">{rels}</div>')
    if table['notes']:
        out.append(f'<div class="notes">{render_blocks(table["notes"])}</div>')
    out.append('</article>')
    return ''.join(out)


def key_diagram(domain_tables, rel_lines):
    lines = ['erDiagram'] + ['    ' + r.strip() for r in rel_lines]
    for t in domain_tables:
        if t['deleted']:
            continue
        lines.append(f'    {t["name"]} {{')
        for r in t['rows']:
            keys, target = keys_of(r)
            if not keys or '/' in r['name']:
                continue
            typ = r['type'].lower()
            typ = typ if typ.startswith('char(') else re.sub(r'\(.*\)', '', typ)
            comment = f' "→ {target}"' if target else ''
            lines.append(f'        {typ} {r["name"]} {", ".join(keys)}{comment}')
        lines.append('    }')
    return '\n'.join(lines)


# ------------------------------------------------------------
# 4. 문서 읽기
# ------------------------------------------------------------
def split_sections(text):
    parts = re.split(r'^## ', text, flags=re.M)
    head = parts[0]
    return head, ['## ' + p for p in parts[1:]]


def parse_domain(block):
    """
    도메인(4-x) 묶음 해석
    1. 첫 mermaid 블록에서 관계선만 추출
    2. mermaid 뒤 ~ 첫 #### 앞은 도메인 소개
    3. #### 테이블마다 컬럼 표와 노트 분리
    """
    lines = block.split('\n')
    title = lines[0][4:].strip()
    num, name = title.split('. ', 1)
    start = lines.index('```mermaid')
    end = lines.index('```', start + 1)
    rel_lines = [l for l in lines[start + 1:end] if re.search(r'\|\||\}o|o\{|\|o|o\|', l) and ':' in l]
    body = lines[end + 1:]
    heads = [i for i, l in enumerate(body) if l.startswith('#### ')]
    intro = body[:heads[0]] if heads else body
    tables = []
    for k, h in enumerate(heads):
        seg = body[h:heads[k + 1] if k + 1 < len(heads) else len(body)]
        tname, desc, sub, deleted = parse_table_heading(seg[0])
        rest = seg[1:]
        tstart = next((i for i, l in enumerate(rest) if l.startswith('| 컬럼')), None)
        rows, notes = [], rest
        if tstart is not None:
            tend = tstart
            while tend < len(rest) and rest[tend].startswith('|'):
                tend += 1
            rows = parse_columns(rest[tstart:tend])
            notes = rest[:tstart] + rest[tend:]
        notes = [l for l in notes if l.strip() != '---']
        search = ' '.join([tname, tname, plain(desc), plain(sub)]
                          + [' '.join(plain(v) for v in r.values()) for r in rows] + [plain(l.strip()) for l in notes if l.strip()])
        tables.append(dict(name=tname, desc=desc, sub=sub, deleted=deleted, rows=rows, notes=notes,
                           origin='추가만' in sub, search=search))
    return dict(num=num, name=name, rel_lines=rel_lines, intro=intro, tables=tables)


def build():
    text = MD.read_text(encoding='utf-8')
    head, sections = split_sections(text)
    title = head.splitlines()[0][2:].strip()
    quote = [l[2:] for l in head.splitlines() if l.startswith('> ')]
    version = re.search(r'\((v[\d.]+)\)', title).group(1)

    domains = []
    rendered = []
    nav_start, nav_rules = [], []
    for sec in sections:
        first = sec.split('\n', 1)[0][3:].strip()
        body = sec.split('\n', 1)[1] if '\n' in sec else ''
        if first == '한눈에 보기':
            rendered.append('<section class="doc-section summary" id="s-summary" data-section><header class="section-head">'
                            f'<h2>한눈에 보기</h2></header><div class="prose">{render_blocks(body.splitlines())}</div></section>')
            nav_start.append('<li><a href="#s-summary" data-nav="s-summary">한눈에 보기</a></li>')
            continue
        num, name = first.split('. ', 1)
        if num == '4':
            subs = re.split(r'^### ', body, flags=re.M)[1:]
            for sub in subs:
                domains.append(parse_domain('### ' + sub))
            continue
        sid = SECTION_IDS[num]
        nav_title = NAV_TITLES.get(num, name)
        if num == '2':
            lines = body.splitlines()
            m1 = lines.index('```mermaid')
            e1 = lines.index('```', m1 + 1)
            m2 = lines.index('```mermaid', e1)
            e2 = lines.index('```', m2 + 1)
            flow = '\n'.join(lines[m1 + 1:e1])
            names = re.findall(r'^    ([a-z_]+)$', flow, flags=re.M)
            flow += '\n' + '\n'.join(f'  click {n} href "#t-{n}"' for n in names)
            sources.append(flow)
            sources.append('\n'.join(lines[m2 + 1:e2]))
            rest = render_blocks(lines[e2 + 1:])
            html_sec = (f'<section class="doc-section " id="{sid}" data-section><header class="section-head">'
                        f'<p class="section-num">{num}</p><h2>{nav_title}</h2><p class="section-lede">{MAP_LEDE}</p></header>'
                        f'{LEGEND}{figure(0, "diagram-map")}<div class="prose">{rest}</div>'
                        f'<details class="more"><summary>관계와 개수(카디널리티) 전체 그림 보기</summary>{figure(1)}</details></section>')
        else:
            html_sec = (f'<section class="doc-section " id="{sid}" data-section><header class="section-head">'
                        f'<p class="section-num">{num}</p><h2>{inline(name)}</h2></header>'
                        f'<div class="prose">{render_blocks(body.splitlines())}</div></section>')
        rendered.append(html_sec)
        item = f'<li><a href="#{sid}" data-nav="{sid}"><span class="nav-num">{num}</span>{html.escape(nav_title)}</a></li>'
        (nav_start if int(num) < 4 else nav_rules).append(item)

    all_tables = [t for d in domains for t in d['tables']]
    domain_html = []
    nav_domains = []
    for d in domains:
        did, stage, lede = DOMAINS[d['num']]
        live = [t for t in d['tables'] if not t['deleted']]
        sources.append(key_diagram(d['tables'], d['rel_lines']))
        idx = len(sources) - 1
        cards = ''.join(card(t, all_tables) for t in d['tables'])
        domain_html.append(
            f'<section class="doc-section domain" id="{did}" data-section><header class="section-head">'
            f'<p class="section-num">{d["num"]}</p><h2>{inline(d["name"])} <span class="stage">{stage}</span></h2>'
            f'<p class="section-lede">{lede}</p></header><p class="diagram-caption">{DIAGRAM_CAPTION}</p>{figure(idx)}'
            f'<div class="domain-intro">{render_blocks(d["intro"])}</div><div class="tcards">{cards}</div></section>')
        short = d['name'].split(' (')[0]
        subs = ''.join(f'<li><a href="#t-{t["name"]}" data-nav="t-{t["name"]}" data-table-link="{t["name"]}">{t["name"]}</a></li>'
                       for t in live)
        nav_domains.append(f'<li class="nav-domain"><a href="#{did}" data-nav="{did}"><span class="nav-num">{d["num"]}</span>'
                           f'{html.escape(short)}<span class="nav-count">{len(live)}</span></a><ul>{subs}</ul></li>')

    order = rendered[:5] + domain_html + rendered[5:]
    live_tables = [t for t in all_tables if not t['deleted']]
    stats = [(len(live_tables), '테이블'), (len(domains), '도메인'), (sum(len(t['rows']) for t in live_tables), '컬럼'),
             (sum(1 for t in live_tables if t['origin']), '추가만 하는 테이블')]

    old = OUT.read_text(encoding='utf-8')
    prefix = old[:old.index('<div class="layout" id="top">')]
    prefix = re.sub(r'<span class="brand-ver">v[\d.]+</span>', f'<span class="brand-ver">{version}</span>', prefix)
    suffix = old[old.index('<div class="zoom" id="zoom"'):]
    k = suffix.index('const SOURCES = ') + len('const SOURCES = ')
    e = suffix.index(';\n', k)
    suffix = suffix[:k] + json.dumps(sources, ensure_ascii=False) + suffix[e:]

    sidebar = ('<aside class="sidebar" id="sidebar" aria-label="목차">\n    '
               f'<p class="nav-group">시작</p><ul class="nav-list">{"".join(nav_start)}</ul>'
               f'<p class="nav-group">도메인 · 테이블</p><ul class="nav-list nav-tables">{"".join(nav_domains)}</ul>'
               f'<p class="nav-group">규칙 · 운영</p><ul class="nav-list">{"".join(nav_rules)}</ul>\n  </aside>')
    hero = ('<header class="hero">\n        <p class="hero-kicker">docs/backend/00-erd.md</p>\n'
            f'        <h1>{html.escape(title)}</h1>\n'
            f'        <p class="hero-quote">{"<br>".join(inline(q) for q in quote)}</p>\n'
            '        <div class="stats">' + ''.join(f'<div class="stat"><strong>{n}</strong><span>{l}</span></div>' for n, l in stats)
            + '</div>\n      </header>')
    page = (prefix + '<div class="layout" id="top">\n  ' + sidebar + '\n  <main>\n    <div class="content">\n      ' + hero
            + '\n      <p class="search-status" id="search-status" hidden></p>\n      ' + '\n'.join(order)
            + '\n    </div>\n  </main>\n</div>\n\n' + suffix)
    OUT.write_text(page, encoding='utf-8')
    print(f'{OUT.name}: tables {len(live_tables)}, domains {len(domains)}, columns {stats[2][0]}, diagrams {len(sources)}')


if __name__ == '__main__':
    build()
