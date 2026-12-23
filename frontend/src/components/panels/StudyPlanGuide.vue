<script setup>
import { formatDuration } from '@/lib/dates'
import StudyMaterialLink from './StudyMaterialLink.vue'

/** 계획 하나의 학습 자료와 강의 링크, 시간별 할 일, 완료 기준 (미리보기와 수련 일정에서 함께 사용) */
defineProps({
  blocks: { type: Array, required: true },
  todo: { type: Array, required: true },
  check: { type: String, default: '' },
  lecture: { type: Object, default: null },
  references: { type: Array, default: () => [] },
  stage: { type: Number, default: null },
  unitKey: { type: String, default: '' },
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
    <dl v-if="unitKey || lecture || references.length" class="study-guide-links">
      <template v-if="unitKey">
        <dt>학습 자료</dt>
        <dd><StudyMaterialLink :key="unitKey" :stage="stage" :unit-key="unitKey" /></dd>
      </template>
      <template v-if="lecture || references.length">
        <dt>강의</dt>
        <dd v-if="lecture">
          <a :href="lecture.url" target="_blank" rel="noopener noreferrer">{{ lecture.title }}</a>
          <small>
            {{ position(lecture.startSeconds) }}~{{ position(lecture.endSeconds) }}
            {{ lecture.startSeconds ? '이어 보기' : '보기' }}
          </small>
        </dd>
        <dd v-for="item in references" :key="item.url">
          <a :href="item.url" target="_blank" rel="noopener noreferrer">{{ item.title }}</a>
          <small v-if="item.minutes"> {{ formatDuration(item.minutes * 60000) }}</small>
        </dd>
      </template>
    </dl>
    <ol class="study-guide-blocks">
      <li v-for="(block, index) in blocks" :key="block.kind">
        <b>{{ LABELS[block.kind] ?? block.kind }} {{ block.minutes }}분</b>
        <span>{{ todo[index] }}</span>
      </li>
    </ol>
    <p v-if="check" class="study-guide-check">
      <b>완료 기준</b><span>{{ check }}</span>
    </p>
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
.study-guide-links {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr);
  gap: 2px 10px;
  margin: 0;
}
.study-guide-links dt {
  grid-column: 1;
  padding-block: 3px;
  font-weight: 700;
}
.study-guide-links dt::after {
  content: ':';
}
.study-guide-links dd {
  grid-column: 2;
  margin: 0;
  padding-block: 3px;
}
.study-guide-links :deep(a) {
  color: #8a3227;
  text-decoration: underline;
  text-underline-offset: 3px;
}
.study-guide-links small {
  color: var(--soft);
}
.study-guide-blocks {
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
.study-guide-check {
  margin: 0;
}
</style>
