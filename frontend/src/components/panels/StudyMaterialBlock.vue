<script setup>
import { h, ref } from 'vue'
import { richParts } from '@/lib/studyMaterial'

/** 학습 자료의 블록 하나. 저장된 글은 항상 글자로만 넣어 태그가 있어도 실행되지 않는다. */
const props = defineProps({ block: { type: Object, required: true } })
const emit = defineEmits(['missed'])

const Rich = ({ text }) => richParts(text).map((part) => h(part.tag, part.text))
Rich.props = ['text']

const picked = ref(null)

/** 1. 고른 답을 확정하고 해설 표시, 틀렸으면 다시 볼 단계로 알림 */
function pick(index) {
  if (picked.value !== null) return
  picked.value = index
  if (index !== props.block.answer) emit('missed')
}

const youtube = (query) =>
  'https://www.youtube.com/results?search_query=' + encodeURIComponent(query)
</script>

<template>
  <h4 v-if="block.type === 'heading'">{{ block.text }}</h4>
  <p v-else-if="block.type === 'text'"><Rich :text="block.text" /></p>
  <component :is="block.ordered ? 'ol' : 'ul'" v-else-if="block.type === 'list'">
    <li v-for="(item, index) in block.items" :key="index"><Rich :text="item" /></li>
  </component>
  <div v-else-if="block.type === 'note'" class="material-note" :class="block.kind">
    <strong>{{ block.kind === 'trap' ? '주의' : '도움말' }} · {{ block.title }}</strong>
    <p><Rich :text="block.text" /></p>
  </div>
  <div v-else-if="block.type === 'flow'" class="material-flow">
    <div v-for="(row, rowIndex) in block.rows" :key="rowIndex">
      <b>{{ row.label }}</b>
      <template v-for="(item, index) in row.items" :key="index">
        <i v-if="row.arrow && index" aria-hidden="true">→</i>
        <span>{{ item }}</span>
      </template>
    </div>
  </div>
  <details v-else-if="block.type === 'recall'" class="material-recall">
    <summary>{{ block.question }}</summary>
    <p><Rich :text="block.answer" /></p>
  </details>
  <p v-else-if="block.type === 'link'">
    <a :href="youtube(block.query)" target="_blank" rel="noopener noreferrer">▶ {{ block.text }}</a>
  </p>
  <section v-else-if="block.type === 'quiz'" class="material-quiz">
    <p>{{ block.question }}</p>
    <pre v-if="block.code" tabindex="0"><code>{{ block.code }}</code></pre>
    <button
      v-for="(choice, index) in block.choices"
      :key="index"
      type="button"
      class="material-choice"
      :class="{
        right: picked !== null && index === block.answer,
        wrong: picked === index && index !== block.answer,
      }"
      :aria-disabled="String(picked !== null)"
      @click="pick(index)"
    >
      {{ index + 1 }}. {{ choice }}
    </button>
    <div aria-live="polite">
      <template v-if="picked !== null">
        <p>
          <strong>{{
            picked === block.answer ? '맞았어요.' : `정답은 ${block.answer + 1}번이에요.`
          }}</strong>
          {{ block.why[block.answer] }}
        </p>
        <p v-if="picked !== block.answer">
          <strong>{{ picked + 1 }}번이 아닌 이유:</strong> {{ block.why[picked] }}
        </p>
      </template>
    </div>
  </section>
  <template v-else>
    <pre v-if="block.code" tabindex="0"><code>{{ block.code }}</code></pre>
    <div v-if="block.columns" class="material-table" tabindex="0">
      <table>
        <caption>
          {{
            block.type === 'sql' ? '실행 결과' : block.caption
          }}
        </caption>
        <thead>
          <tr>
            <th v-for="(column, index) in block.columns" :key="index" scope="col">{{ column }}</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="(row, index) in block.rows" :key="index">
            <td v-for="(value, cell) in row" :key="cell" :class="{ null: value === null }">
              {{ value === null ? 'NULL' : value }}
            </td>
          </tr>
          <tr v-if="!block.rows.length">
            <td :colspan="block.columns.length">결과 없음 (0행)</td>
          </tr>
        </tbody>
      </table>
    </div>
  </template>
</template>

<style scoped>
h4 {
  margin: 20px 0 0;
  font-size: 18px;
  line-height: 1.45;
}
p,
ul,
ol {
  margin: 0;
}
ul,
ol {
  display: grid;
  gap: 4px;
  padding-left: 22px;
}
/* 글 조각은 함수형 컴포넌트가 그려 범위 표시가 붙지 않는다. */
:deep(code) {
  padding: 1px 5px;
  border-radius: 4px;
  background: #f3e4bf;
  font-family: Consolas, 'D2Coding', monospace;
}
pre {
  margin: 0;
  padding: 14px 16px;
  overflow-x: auto;
  border-radius: 8px;
  color: #fff2d9;
  background: #233d35;
  line-height: 1.6;
}
pre :deep(code),
pre code {
  padding: 0;
  background: none;
}
a {
  display: inline-block;
  padding-block: 8px;
  color: #8a3227;
}
.material-table {
  overflow-x: auto;
}
table {
  min-width: 50%;
  border-collapse: collapse;
  background: #fffaf1;
  font-size: 14px;
}
caption {
  padding-bottom: 4px;
  color: var(--soft);
  font-size: 13px;
  text-align: left;
}
th,
td {
  padding: 6px 10px;
  border: 1px solid #d9c5a6;
  text-align: left;
}
th {
  background: #e4eadb;
  white-space: nowrap;
}
td.null {
  color: #8a3227;
  background: #f7e2d9;
}
.material-note {
  display: grid;
  gap: 4px;
  padding: 12px 16px;
  border-radius: 8px;
  background: #e4eadb;
}
.material-note.trap {
  background: #f7e2d9;
}
.material-flow {
  display: grid;
  gap: 10px;
}
.material-flow > div {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
}
.material-flow b {
  flex-basis: 100%;
  font-size: 13px;
}
.material-flow span {
  padding: 3px 10px;
  border: 1px solid #233d35;
  border-radius: 6px;
  background: #fffaf1;
}
.material-flow i {
  font-style: normal;
}
.material-recall {
  padding: 10px 14px;
  border: 1px solid #d9c5a6;
  border-radius: 8px;
  background: #fffaf1;
}
.material-recall summary {
  padding-block: 6px;
  font-weight: 700;
  cursor: pointer;
}
.material-quiz {
  display: grid;
  gap: 8px;
  padding: 16px;
  border: 1px solid #d9c5a6;
  border-radius: 10px;
  background: #fffaf1;
}
.material-quiz > p {
  font-weight: 700;
}
.material-quiz > div {
  display: grid;
  gap: 6px;
}
.material-choice {
  min-height: 44px;
  padding: 8px 12px;
  border: 1px solid #d9c5a6;
  border-radius: 8px;
  color: inherit;
  background: #fff5e7;
  font: inherit;
  text-align: left;
}
.material-choice:hover {
  border-color: #233d35;
}
.material-choice[aria-disabled='true'] {
  cursor: default;
}
.material-choice.right {
  border-color: #233d35;
  background: #e4eadb;
}
.material-choice.wrong {
  border-color: #973e32;
  background: #f7e2d9;
}
</style>
