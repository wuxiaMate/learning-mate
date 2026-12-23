<script setup>
// 긴 화면과 짧은 선택창의 제목, 초점, 닫기를 한 곳에서 처리한다.
import { computed, nextTick, ref, watch } from 'vue'
import { findEpisode } from '@/lib/heroStory'
import { sideReferences } from '@/lib/references'
import { useRoomsStore } from '@/stores/rooms'
import { useTrainingStore } from '@/stores/training'
import { PANEL_TITLES, REFERENCE_ROUTES, isReferencePanel, useYardStore } from '@/stores/yard'
import TrainingChoice from '@/components/yard/TrainingChoice.vue'
import SchedulePanel from '@/components/panels/SchedulePanel.vue'
import ScheduleDayPanel from '@/components/panels/ScheduleDayPanel.vue'
import TaxonomyPanel from '@/components/panels/TaxonomyPanel.vue'
import TaxonomyEditPanel from '@/components/panels/TaxonomyEditPanel.vue'
import ExamEditPanel from '@/components/panels/ExamEditPanel.vue'
import MenuChoicePanel from '@/components/panels/MenuChoicePanel.vue'
import RecordsPanel from '@/components/panels/RecordsPanel.vue'
import RecordDetailPanel from '@/components/panels/RecordDetailPanel.vue'
import RecordEditPanel from '@/components/panels/RecordEditPanel.vue'
import StatsPanel from '@/components/panels/StatsPanel.vue'
import PreparePanel from '@/components/panels/PreparePanel.vue'
import EndPanel from '@/components/panels/EndPanel.vue'
import RecoveryPanel from '@/components/panels/RecoveryPanel.vue'
import TogetherPanel from '@/components/panels/TogetherPanel.vue'
import TogetherCreatePanel from '@/components/panels/TogetherCreatePanel.vue'
import TogetherJoinPanel from '@/components/panels/TogetherJoinPanel.vue'
import TogetherRoomPanel from '@/components/panels/TogetherRoomPanel.vue'
import TogetherNoticePanel from '@/components/panels/TogetherNoticePanel.vue'
import RankingPanel from '@/components/panels/RankingPanel.vue'
import SettingsPanel from '@/components/panels/SettingsPanel.vue'
import ReferencePanel from '@/components/panels/ReferencePanel.vue'
import GrowthPanel from '@/components/panels/GrowthPanel.vue'
import QuestPanel from '@/components/panels/QuestPanel.vue'
import HeroStoryPanel from '@/components/panels/HeroStoryPanel.vue'
import StoryEpisodePanel from '@/components/panels/StoryEpisodePanel.vue'
import StudyAgentPanel from '@/components/panels/StudyAgentPanel.vue'
import StudyPlanEditPanel from '@/components/panels/StudyPlanEditPanel.vue'
import StudyNotePanel from '@/components/panels/StudyNotePanel.vue'
import StudyMaterialsPanel from '@/components/panels/StudyMaterialsPanel.vue'
import MaterialFilesPanel from '@/components/panels/MaterialFilesPanel.vue'
import MaterialExamPanel from '@/components/panels/MaterialExamPanel.vue'
import MaterialIndexPanel from '@/components/panels/MaterialIndexPanel.vue'

const emit = defineEmits(['closed'])
const yard = useYardStore()
const training = useTrainingStore()
const rooms = useRoomsStore()

const dialog = ref(null)
const content = ref(null)
const closeButton = ref(null)
let returnFocus = null

const PANELS = {
  training: TrainingChoice,
  planner: MenuChoicePanel,
  schedule: SchedulePanel,
  'schedule-day': ScheduleDayPanel,
  taxonomy: TaxonomyPanel,
  'taxonomy-edit': TaxonomyEditPanel,
  'exam-edit': ExamEditPanel,
  library: MenuChoicePanel,
  records: RecordsPanel,
  'record-search': RecordsPanel,
  'record-detail': RecordDetailPanel,
  'record-edit': RecordEditPanel,
  stats: StatsPanel,
  prepare: PreparePanel,
  breathing: PreparePanel,
  end: EndPanel,
  recovery: RecoveryPanel,
  'recovery-other-device': RecoveryPanel,
  'recovery-awaiting-end': RecoveryPanel,
  'recovery-auto-ended': RecoveryPanel,
  'recovery-other-ended': RecoveryPanel,
  together: TogetherPanel,
  'together-create': TogetherCreatePanel,
  'together-join': TogetherJoinPanel,
  'together-room': TogetherRoomPanel,
  'together-notice': TogetherNoticePanel,
  'together-ranking': RankingPanel,
  ranking: RankingPanel,
  settings: SettingsPanel,
  growth: GrowthPanel,
  quests: QuestPanel,
  story: HeroStoryPanel,
  'story-episode': StoryEpisodePanel,
  'study-agent': StudyAgentPanel,
  'study-plan-edit': StudyPlanEditPanel,
  'study-note': StudyNotePanel,
  'study-materials': StudyMaterialsPanel,
  'material-files': MaterialFilesPanel,
  'material-exam': MaterialExamPanel,
  'material-index': MaterialIndexPanel,
}

const name = computed(() => yard.panel.name)
const options = computed(() => yard.panel.options)
const component = computed(() =>
  isReferencePanel(name.value) ? ReferencePanel : PANELS[name.value],
)
// 'key'는 Vue가 따로 쓰는 이름이라 itemKey로 넘겨요.
const panelProps = computed(() => {
  const { key, ...rest } = options.value
  return { name: name.value, itemKey: key, ...rest }
})

function referenceScene() {
  const states = REFERENCE_ROUTES[name.value]
  return states.includes(options.value.key) ? options.value.key : states[0]
}

const title = computed(() => {
  const panel = name.value
  if (isReferencePanel(panel)) return sideReferences[referenceScene()].label
  if (panel === 'end' && training.breathing) return '운기 조식을 마칠까요?'
  if (panel === 'taxonomy-edit') {
    return options.value.subject ? '과목 수정' : '과목 추가'
  }
  if (panel === 'exam-edit') {
    return options.value.exam ? '시험 수정' : '시험 추가'
  }
  if (panel === 'together-room') {
    return rooms.getRoom(options.value.key)?.name ?? PANEL_TITLES[panel]
  }
  if (panel === 'story-episode') {
    const episode = findEpisode(options.value.key)
    if (episode) return `${episode.no}화 ${episode.title}`
  }
  return PANEL_TITLES[panel] ?? ''
})

// 내용이 바뀔 때마다 맨 위에서 시작하고, 내용이 정한 곳(data-autofocus)이나 닫기 버튼에 초점을 둬요.
async function focusContent() {
  await nextTick()
  if (!content.value) return
  content.value.scrollTop = 0
  const target = content.value.querySelector('[data-autofocus]') || closeButton.value
  target?.focus({ preventScroll: true })
}

watch(
  () => [yard.panel.open, yard.panel.key],
  ([open]) => {
    const element = dialog.value
    if (!element) return
    if (open) {
      if (!element.open) {
        returnFocus = document.activeElement
        element.showModal()
      }
      focusContent()
    } else if (element.open) {
      element.close()
    }
  },
)

function goBack() {
  const step = content.value?.querySelector('[data-setup-back]:not([hidden])')
  if (step) step.click()
  else yard.backPanel()
}

function onClose() {
  if (dialog.value?.open) return
  yard.closePanel()
  // 수련을 마친 뒤 풍경만 남아 있으면 연무장으로 돌아가요.
  if (!training.session && training.sceneActive) training.sceneActive = false
  const target =
    returnFocus?.isConnected && returnFocus.getClientRects().length ? returnFocus : null
  returnFocus = null
  emit('closed', target)
}

function onClick(event) {
  if (event.target !== dialog.value) return
  const bounds = dialog.value.getBoundingClientRect()
  if (
    event.clientX < bounds.left ||
    event.clientX > bounds.right ||
    event.clientY < bounds.top ||
    event.clientY > bounds.bottom
  ) {
    yard.closePanel()
  }
}
</script>

<template>
  <dialog
    id="yard-panel"
    ref="dialog"
    class="panel"
    aria-labelledby="panel-title"
    :data-panel="name || null"
    :class="{ 'side-reference-panel': isReferencePanel(name) }"
    @cancel.prevent="yard.backPanel()"
    @close="onClose"
    @click="onClick"
  >
    <header class="panel-heading">
      <button
        v-if="yard.canGoBack"
        class="panel-back"
        type="button"
        aria-label="뒤로 가기"
        @click="goBack"
      >
        ‹
      </button>
      <h2 id="panel-title">{{ title }}</h2>
      <button
        ref="closeButton"
        class="close-button"
        type="button"
        data-action="close"
        aria-label="창 닫기"
        @click="yard.closePanel()"
      >
        <svg viewBox="0 0 18 18" aria-hidden="true"><path d="M2 2 16 16M16 2 2 16" /></svg>
      </button>
    </header>
    <div ref="content" class="panel-content">
      <component
        :is="component"
        v-if="yard.panel.open && component"
        :key="yard.panel.key"
        v-bind="panelProps"
      />
    </div>
  </dialog>
</template>
