<script setup>
// 과목 관리: 과목 목록과 추가·수정으로 가는 버튼
import { PANEL_PROPS } from '@/lib/panel'
import { useJournalStore } from '@/stores/journal'
import { useYardStore } from '@/stores/yard'

defineProps(PANEL_PROPS)
const journal = useJournalStore()
const yard = useYardStore()
</script>

<template>
  <section class="side-data side-list-section">
    <div class="side-section-heading">
      <button
        class="side-text-button"
        type="button"
        data-open="taxonomy-edit"
        @click="yard.openPanel('taxonomy-edit')"
      >
        + 과목 추가
      </button>
    </div>
    <ul class="side-list">
      <li v-for="(item, index) in journal.groups.subject" :key="item.name" class="side-list-row">
        <strong>{{ item.name }}</strong>
        <button
          class="side-text-button"
          type="button"
          data-open="taxonomy-edit"
          :data-key="index"
          @click="yard.openPanel('taxonomy-edit', { key: String(index) })"
        >
          수정
        </button>
      </li>
    </ul>
  </section>
</template>
