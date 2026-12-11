# ScrollPanel.vue

[원본 파일](../../../frontend/src/components/yard/ScrollPanel.vue)

## 역할과 변경 내용

같은 기기, 다른 기기, 서버에 남은 수련 및 자동 종료 상태를 각각 복구 패널에 연결한다.

## 핵심 코드

```html
<!-- 수정 또는 추가 -->
<script setup>
// 화면 정중앙의 아이보리 원단 두루마리예요. 모든 기능을 이 안에서 열어요.
import { computed, nextTick, ref, watch } from 'vue'
import { sideReferences } from '@/lib/references'
import { useRoomsStore } from '@/stores/rooms'
import { useTrainingStore } from '@/stores/training'
import { PANEL_TITLES, REFERENCE_ROUTES, isReferencePanel, useYardStore } from '@/stores/yard'
import SchedulePanel from '@/components/panels/SchedulePanel.vue'
import TaxonomyPanel from '@/components/panels/TaxonomyPanel.vue'
import TaxonomyEditPanel from '@/components/panels/TaxonomyEditPanel.vue'
import RecordsPanel from '@/components/panels/RecordsPanel.vue'
import RecordDetailPanel from '@/components/panels/RecordDetailPanel.vue'
import RecordEditPanel from '@/components/panels/RecordEditPanel.vue'
import StatsPanel from '@/components/panels/StatsPanel.vue'
import PreparePanel from '@/components/panels/PreparePanel.vue'
import EndPanel from '@/components/panels/EndPanel.vue'
import RecoveryPanel from '@/components/panels/RecoveryPanel.vue'
import TogetherPanel from '@/components/panels/TogetherPanel.vue'
import TogetherCreatePanel from '@/components/panels/TogetherCreatePanel.vue'
import TogetherInvitePanel from '@/components/panels/TogetherInvitePanel.vue'
import TogetherConsentPanel from '@/components/panels/TogetherConsentPanel.vue'
import TogetherRoomPanel from '@/components/panels/TogetherRoomPanel.vue'
import SettingsPanel from '@/components/panels/SettingsPanel.vue'
import ReferencePanel from '@/components/panels/ReferencePanel.vue'

const emit = defineEmits(['closed'])
const yard = useYardStore()
const training = useTrainingStore()
const rooms = useRoomsStore()

const dialog = ref(null)
const content = ref(null)
const closeButton = ref(null)
let returnFocus = null

<!-- ... 기존 구현 생략 -->

const PANELS = {
  schedule: SchedulePanel,
  taxonomy: TaxonomyPanel,
  'taxonomy-edit': TaxonomyEditPanel,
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
  together: TogetherPanel,
  'together-create': TogetherCreatePanel,
  'together-invite': TogetherInvitePanel,
  'together-consent': TogetherConsentPanel,
  'together-room': TogetherRoomPanel,
  settings: SettingsPanel,
}
```
