<script setup>
import { formatDuration } from '@/lib/dates'

/** 계획 하나의 강의, 시간별 할 일, 완료 기준 (미리보기와 수련 일정에서 함께 사용) */
defineProps({
  blocks: { type: Array, required: true },
  todo: { type: Array, required: true },
  check: { type: String, default: '' },
  lecture: { type: Object, default: null },
  references: { type: Array, default: () => [] },
})

const LABELS = {
  LECTURE: '강의',
  SUMMARY: '정리',
  PRACTICE: '예제',
  RECALL: '떠올리기',
  RELEARN: '다시 보기',
  SOLVE: '풀이',
  GRADE: '채점',
  CORRECT: '오답',
  RESUME: '이어 하기',
}

/** 초 → '45:00', '1:30:00' */
function position(seconds) {
  const hours = Math.floor(seconds / 3600)
  const parts = [Math.floor(seconds / 60) % 60, seconds % 60]
  if (hours) return [hours, ...parts.map((part) => String(part).padStart(2, '0'))].join(':')
  return `${parts[0]}:${String(parts[1]).padStart(2, '0')}`
}
</script>

<template>
  <div class="study-guide">
    <a
      v-if="lecture"
      class="study-guide-lecture"
      :href="lecture.url"
      target="_blank"
      rel="noopener noreferrer"
    >
      <span aria-hidden="true">▶</span>
      <span>
        <strong>{{ lecture.title }}</strong>
        <small>
          {{ lecture.channelTitle }} · {{ position(lecture.startSeconds) }}~{{
            position(lecture.endSeconds)
          }}
          {{ lecture.startSeconds ? '이어 보기' : '보기' }} (전체
          {{ position(lecture.durationSeconds) }})
        </small>
      </span>
    </a>
    <ol class="study-guide-blocks">
      <li v-for="(block, index) in blocks" :key="block.kind">
        <b>{{ LABELS[block.kind] ?? block.kind }} {{ block.minutes }}분</b>
        <span>{{ todo[index] }}</span>
      </li>
    </ol>
    <p v-if="check" class="study-guide-check">
      <b>완료 기준</b><span>{{ check }}</span>
    </p>
    <p v-if="references.length" class="study-guide-note">참고 강의 · 막힌 부분만 찾아보세요</p>
    <ul v-if="references.length" class="study-guide-links" aria-label="참고 강의">
      <li v-for="item in references" :key="item.url">
        <a :href="item.url" target="_blank" rel="noopener noreferrer">{{ item.title }}</a>
        <small v-if="item.minutes"> {{ formatDuration(item.minutes * 60000) }}</small>
      </li>
    </ul>
  </div>
</template>

<style scoped>
.study-guide {
  display: grid;
  gap: 8px;
  min-width: 0;
  overflow-wrap: anywhere;
  font-size: 14px;
  line-height: 1.5;
}
.study-guide a {
  color: var(--paper);
}
.study-guide-lecture {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr);
  gap: 8px;
  min-height: 44px;
  align-items: center;
  padding: 6px 10px;
  border: 1px solid var(--line);
  border-radius: 4px;
  background: #fff;
  text-decoration: none;
}
.study-guide-lecture > span:first-child {
  color: #9e3c32;
}
.study-guide-lecture strong,
.study-guide-lecture small {
  display: block;
}
.study-guide-lecture small,
.study-guide-links small,
.study-guide-note {
  color: var(--soft);
}
.study-guide-blocks,
.study-guide-links {
  display: grid;
  gap: 6px;
  margin: 0;
  padding: 0;
  list-style: none;
}
.study-guide-blocks li,
.study-guide-check {
  display: grid;
  grid-template-columns: 92px minmax(0, 1fr);
  gap: 8px;
}
.study-guide-blocks b,
.study-guide-check b {
  color: #9e3c32;
}
.study-guide-check,
.study-guide-note {
  margin: 0;
}
.study-guide-links a {
  display: inline-block;
  padding-block: 3px;
}
</style>
