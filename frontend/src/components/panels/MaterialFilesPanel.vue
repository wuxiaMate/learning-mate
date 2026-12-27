<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { getStudyExtras, studyPdf } from '@/api/studyAgent'
import { usePdfDownload } from '@/composables/usePdfDownload'
import { useStudyUnits } from '@/composables/useStudyUnits'
import { PANEL_PROPS } from '@/lib/panel'
import { examStage, studyFileName } from '@/lib/studyMaterial'

/** 학습 자료 화면에 모아 둔 시험의 자료. 열린 단원의 자료와 내가 만든 추가 자료를 단원별로 다시 받는다. */
const props = defineProps({ ...PANEL_PROPS, exam: { type: Object, required: true } })

const stage = examStage(props.exam.name)
const { state, subjects, load } = useStudyUnits(stage)
const { saving, notice, download } = usePdfDownload()
const extras = ref([])
const extrasFailed = ref(false)
const controller = new AbortController()

const units = computed(() => subjects.value.flatMap((subject) => subject.units))
const locked = computed(() => units.value.some((unit) => unit.state === 'locked'))
/** 열린 단원과 단원마다 받을 수 있는 파일 (추가 자료는 만든 순서대로) */
const groups = computed(() =>
  units.value
    .filter((unit) => !['none', 'locked'].includes(unit.state))
    .map((unit) => ({
      ...unit,
      files: [
        ...(unit.pdf ? [unitFile(unit, 'material', '학습 자료')] : []),
        ...(unit.questions ? [unitFile(unit, 'questions', '기출 유형 문제 20개')] : []),
        ...extras.value
          .filter((extra) => extra.unitKey === unit.unitKey)
          .map(({ id, title, question }) => ({
            url: studyPdf.extra(id),
            params: {},
            title,
            note: question,
            fileName: `${title}.pdf`,
          })),
      ],
    })),
)

function unitFile(unit, part, title) {
  return {
    url: studyPdf[part](unit.unitKey),
    params: { stage },
    title,
    fileName: studyFileName(props.exam, unit, part),
  }
}

/** 1. 다 만든 추가 자료만 오래된 것부터 보관, 실패하면 단원 자료만 먼저 보여 줌 */
async function loadExtras() {
  extrasFailed.value = false
  try {
    const list = await getStudyExtras(stage, undefined, controller.signal)
    extras.value = list.filter(({ status }) => status === 'READY').reverse()
  } catch {
    if (!controller.signal.aborted) extrasFailed.value = true
  }
}

onMounted(loadExtras)
onBeforeUnmount(() => controller.abort())
</script>

<template>
  <div class="agent-layout side-data">
    <p v-if="state === 'loading'" role="status">자료를 불러오고 있어요.</p>
    <p v-else-if="state === 'failed'" role="alert">
      자료를 불러오지 못했어요.
      <button class="side-text-button" type="button" @click="load">다시 불러오기</button>
    </p>
    <template v-else>
      <h3>{{ exam.name }}</h3>
      <p v-if="extrasFailed" role="alert">
        내가 만든 추가 자료를 불러오지 못했어요.
        <button class="side-text-button" type="button" @click="loadExtras">다시 불러오기</button>
      </p>
      <p v-if="notice" class="agent-note" role="alert">{{ notice }}</p>
      <p v-if="!groups.length" class="journal-empty">이 시험의 학습 자료는 아직 준비하고 있어요.</p>
      <section
        v-for="unit in groups"
        :key="unit.unitKey"
        class="file-group"
        :aria-labelledby="`files-${unit.unitKey}`"
      >
        <h4 :id="`files-${unit.unitKey}`">{{ unit.name }}</h4>
        <ul>
          <li v-for="file in unit.files" :key="file.url">
            <span>
              <strong>{{ file.title }}</strong>
              <small v-if="file.note">{{ file.note }}</small>
            </span>
            <button
              class="quiet-button"
              type="button"
              :aria-label="`${unit.name} ${file.title} 다운받기`"
              :disabled="Boolean(saving)"
              @click="download(file.url, file.params, file.fileName)"
            >
              {{ saving === file.url ? '준비 중…' : '다운받기' }}
            </button>
          </li>
        </ul>
      </section>
      <p v-if="locked" class="agent-target-note">
        학습 도우미에서 다음 단계를 열면 그 단원의 자료도 여기에 모여요.
      </p>
    </template>
  </div>
</template>

<style scoped>
h3,
h4,
p {
  margin: 0;
}
.file-group {
  display: grid;
  gap: 8px;
  padding: 14px 16px;
  border: 1px solid #c7a46b;
  border-radius: 6px;
  background: #fffaf0;
}
h4 {
  font-size: 16px;
}
ul {
  display: grid;
  margin: 0;
  padding: 0;
  list-style: none;
}
li {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 6px 0;
  border-top: 1px solid var(--line);
}
li > span {
  display: grid;
  flex: 1;
  gap: 2px;
  min-width: 0;
  overflow-wrap: anywhere;
}
li small {
  color: var(--soft);
  font-size: 13px;
}
li .quiet-button {
  flex: none;
  width: auto;
  min-width: 88px;
}
button:disabled {
  opacity: 0.5;
  cursor: default;
}
</style>
