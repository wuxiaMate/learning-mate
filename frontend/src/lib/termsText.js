// 약관 본문(간단한 마크다운) → 화면 블록 목록
// - "# 제목" → heading, "- 항목" → list, 그 외 줄 → paragraph
// - 이어진 "- " 줄은 목록 하나로 묶음, 빈 줄에서 목록 끝
// - v-html 대신 블록 데이터로 그림 → 본문에 HTML이 섞여도 태그로 실행되지 않음
export function parseTerms(content) {
  const blocks = []
  let list = null

  for (const raw of (content ?? '').split(/\r?\n/)) {
    const line = raw.trim()
    if (!line) {
      list = null
      continue
    }
    if (line.startsWith('# ')) {
      list = null
      blocks.push({ type: 'heading', text: line.slice(2) })
    } else if (line.startsWith('- ')) {
      if (!list) {
        list = { type: 'list', items: [] }
        blocks.push(list)
      }
      list.items.push(line.slice(2))
    } else {
      list = null
      blocks.push({ type: 'paragraph', text: line })
    }
  }
  return blocks
}

// 약관 버전(시행일) 표시용: 2026-12-07 → 2026. 12. 7.
export function formatTermsDate(version) {
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(version ?? '')
  if (!match) return version ?? ''
  return `${match[1]}. ${Number(match[2])}. ${Number(match[3])}.`
}
