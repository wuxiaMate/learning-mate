<script setup>
import { onMounted, ref } from 'vue'
import ExamList from '@/components/panels/ExamList.vue'
import { PANEL_PROPS } from '@/lib/panel'
import { SUBJECT_COLORS } from '@/lib/subjectColors'
import { useSubjectStore } from '@/stores/subjects'
import { useYardStore } from '@/stores/yard'

const props = defineProps({ ...PANEL_PROPS, tab: { type: String, default: 'subjects' } })
const yard = useYardStore()
const subjects = useSubjectStore()
const activeTab = ref(props.tab)

function moveTab(event) {
  const keys = ['ArrowLeft', 'ArrowRight', 'Home', 'End']
  if (!keys.includes(event.key)) return
  event.preventDefault()
  if (event.key === 'Home') activeTab.value = 'subjects'
  else if (event.key === 'End') activeTab.value = 'exams'
  else activeTab.value = activeTab.value === 'subjects' ? 'exams' : 'subjects'
  event.currentTarget.querySelector(`#${activeTab.value}-tab`).focus()
}

onMounted(subjects.refresh)
</script>

<template>
  <div class="subject-tabs" role="tablist" aria-label="과목 관리" @keydown="moveTab">
    <button
      id="subjects-tab"
      class="side-text-button"
      type="button"
      role="tab"
      :aria-selected="activeTab === 'subjects'"
      aria-controls="subjects-list-panel"
      :tabindex="activeTab === 'subjects' ? 0 : -1"
      @click="activeTab = 'subjects'"
    >
      과목
    </button>
    <button
      id="exams-tab"
      class="side-text-button"
      type="button"
      role="tab"
      :aria-selected="activeTab === 'exams'"
      aria-controls="exams-list-panel"
      :tabindex="activeTab === 'exams' ? 0 : -1"
      :data-autofocus="activeTab === 'exams' ? '' : null"
      @click="activeTab = 'exams'"
    >
      시험
    </button>
  </div>
  <section
    id="subjects-list-panel"
    v-show="activeTab === 'subjects'"
    class="side-data side-list-section"
    role="tabpanel"
    aria-labelledby="subjects-tab"
    :aria-busy="subjects.loading"
  >
    <div class="side-section-heading">
      <button
        class="side-text-button"
        type="button"
        data-open="taxonomy-edit"
        @click="yard.openPanel('taxonomy-edit', { subject: null })"
      >
        + 과목 추가
      </button>
    </div>
    <p v-if="subjects.loading" class="journal-empty" role="status">과목을 불러오는 중이에요.</p>
    <div v-else-if="subjects.error" class="subject-load-error">
      <p class="hint" role="alert">{{ subjects.error }}</p>
      <button class="side-text-button" type="button" @click="subjects.refresh()">
        다시 불러오기
      </button>
    </div>
    <p v-else-if="subjects.items.length === 0" class="journal-empty">등록한 과목이 없어요.</p>
    <ul v-else class="side-list">
      <li v-for="item in subjects.items" :key="item.id" class="side-list-row">
        <div class="subject-list-item">
          <strong>{{ item.name }}</strong>
          <span
            class="subject-list-color"
            :style="{ '--subject-color': SUBJECT_COLORS[item.colorKey].swatch }"
          >
            {{ SUBJECT_COLORS[item.colorKey].label }}
          </span>
        </div>
        <button
          class="side-text-button"
          type="button"
          data-open="taxonomy-edit"
          :data-key="item.id"
          @click="yard.openPanel('taxonomy-edit', { subject: item })"
        >
          수정
        </button>
      </li>
    </ul>
  </section>
  <section
    id="exams-list-panel"
    v-show="activeTab === 'exams'"
    class="side-data side-list-section"
    role="tabpanel"
    aria-labelledby="exams-tab"
  >
    <ExamList v-if="activeTab === 'exams'" />
  </section>
</template>

<style scoped>
.subject-tabs {
  border-bottom: 1px solid var(--line);
}

.subject-tabs button[aria-selected='true'] {
  border-bottom: 2px solid var(--cinnabar);
  color: var(--cinnabar);
  font-weight: 700;
}

.subject-list-item {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: 4px 10px;
  min-width: 0;
  overflow-wrap: anywhere;
}

.subject-list-color {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  color: var(--soft);
  font-size: 13px;
}

.subject-list-color::before {
  width: 9px;
  height: 9px;
  border-radius: 50%;
  background: var(--subject-color);
  content: '';
}
</style>
