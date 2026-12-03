<script setup>
// 진행 중인 수련 복구: 수련 중에 폐관 수련·운기 조식을 다시 누르거나, 새로고침 뒤 돌아왔을 때 열려요.
import { formatDuration } from '@/lib/dates'
import { PANEL_PROPS } from '@/lib/panel'
import { useTrainingStore } from '@/stores/training'
import { useYardStore } from '@/stores/yard'

defineProps(PANEL_PROPS)
const training = useTrainingStore()
const yard = useYardStore()

const session = training.session
const elapsed = training.currentElapsed()
const breathing = session?.target === null
const detail = session
  ? [session.subject, breathing ? '운기 조식' : '폐관 수련'].filter(Boolean).join(' / ')
  : ''
const totals = session
  ? [
      ['저장된 순공', formatDuration(elapsed)],
      ...(breathing ? [] : [['목표', formatDuration(session.target)]]),
      [
        '마지막 저장',
        new Date(session.savedAt || Date.now()).toLocaleTimeString('ko-KR', {
          hour: '2-digit',
          minute: '2-digit',
        }),
      ],
    ]
  : []
const achieved = Boolean(session) && !breathing && elapsed >= session.target
</script>

<template>
  <div class="side-data">
    <h3 id="recovery-name">{{ session?.name }}</h3>
    <p id="recovery-detail" class="side-note">{{ detail }}</p>
    <dl id="recovery-totals" class="overview-totals">
      <div v-for="[label, value] in totals" :key="label">
        <dt>{{ label }}</dt>
        <dd>{{ value }}</dd>
      </div>
    </dl>
    <div class="choices dialog-actions">
      <button
        class="side-text-button"
        type="button"
        data-open="recovery-example"
        @click="yard.openPanel('recovery-example')"
      >
        카메라 복구 예시
      </button>
      <button class="quiet-button" type="button" data-action="close" @click="yard.closePanel()">
        나중에
      </button>
      <button
        class="primary"
        type="button"
        data-action="resume-session"
        @click="yard.resumeSession()"
      >
        {{ achieved ? '출관' : '수련 이어하기' }}
      </button>
    </div>
  </div>
</template>
