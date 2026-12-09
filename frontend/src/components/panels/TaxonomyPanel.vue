<script setup>
import { onMounted } from 'vue'
import { PANEL_PROPS } from '@/lib/panel'
import { SUBJECT_COLORS } from '@/lib/subjectColors'
import { useSubjectStore } from '@/stores/subjects'
import { useYardStore } from '@/stores/yard'

defineProps(PANEL_PROPS)
const yard = useYardStore()
const subjects = useSubjectStore()

onMounted(subjects.refresh)
</script>

<template>
  <div class="subject-tabs" role="tablist" aria-label="과목 관리">
    <button
      id="subjects-tab"
      class="side-text-button"
      type="button"
      role="tab"
      aria-selected="true"
      aria-controls="subjects-list-panel"
    >
      과목
    </button>
  </div>
  <section
    id="subjects-list-panel"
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
</template>

<style scoped>
.subject-tabs {
  border-bottom: 1px solid var(--line);
}

.subject-tabs button {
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
