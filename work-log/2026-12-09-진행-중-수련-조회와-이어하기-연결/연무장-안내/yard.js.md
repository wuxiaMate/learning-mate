# yard.js

[원본 파일](../../../frontend/src/stores/yard.js)

## 역할과 변경 내용

연무장 진입과 입관 충돌에서 같은 조회를 재사용한다. 내 같은 기기의 수련이나 기기 충돌, 자동 종료 결과에 맞는 패널을 열고 화면이나 계정이 바뀐 뒤 도착한 응답을 무시한다.

## 핵심 코드

```javascript
// 수정 또는 추가
import { reactive, ref } from 'vue'
import { defineStore } from 'pinia'
import { errorCode, errorMessage } from '@/api/errors'
import { getActiveFocusSession, getAutoEndedFocusSession } from '@/api/sessions'
import { dateKey } from '@/lib/dates'
import { useAuthStore } from './auth'
import { useJournalStore } from './journal'
import { useTrainingStore } from './training'

// ... 기존 구현 생략

export const useYardStore = defineStore('yard', () => {
  const panel = reactive({ open: false, name: '', options: {}, key: 0 })
  const navOpen = ref(false)

// ... 기존 구현 생략

  function openPanel(name, options = {}) {
    if (name === 'prepare' || name === 'breathing') {
      if (useAuthStore().user?.id) return checkTraining(name, options)
      if (useTrainingStore().session) return showPanel('recovery')
    }
    return showPanel(name, options)
  }

  async function checkTraining(requested, options = {}, resume) {
    const auth = useAuthStore()
    const owner = auth.user?.id
    if (!owner) return false

    const training = useTrainingStore()
    const generation = ++lookupGeneration
    const { key, open } = panel
    const isCurrent = () =>
      generation === lookupGeneration &&
      owner === auth.user?.id &&
      key === panel.key &&
      open === panel.open
    trainingLookup.value = true
    recoveryError.value = ''
    try {
      const remote = await getActiveFocusSession()
      if (!isCurrent()) return false
      if (remote) {
        if (training.wasFinishedLocally(remote.id)) {
          showPanel('recovery-awaiting-end')
          return true
        }
        training.restoreActive(remote)
        if (resume?.id === remote.id) return resume.cameraReady() && resumeSession()
        showPanel('recovery')
        return true
      }

      const staleId = training.session?.sessionId
      if (staleId) {
        try {
          const outcome = await getAutoEndedFocusSession(staleId)
          if (!isCurrent()) return false
          autoEndedSession.value = outcome
          training.discardRecovery()
          showPanel('recovery-auto-ended')
          return true
        } catch (cause) {
          if (!isCurrent()) return false
          if (cause.response?.status !== 404) throw cause
          training.discardRecovery()
          if (panel.name === 'recovery') closePanel()
        }
      }
      if (training.session) {
        showPanel('recovery')
        return true
      }
      if (requested) showPanel(requested, options)
      return false
    } catch (cause) {
      if (!isCurrent()) return false
      if (errorCode(cause) === 'SESSION_ON_OTHER_DEVICE') {
        if (training.session?.sessionId) training.discardRecovery()
        showPanel('recovery-other-device')
        return true
      }
      recoveryError.value = errorMessage(
        cause,
        '진행 중인 수련을 확인하지 못했어요. 다시 시도해 주세요.',
      )
      return false
    } finally {
      if (generation === lookupGeneration) trainingLookup.value = false
    }
  }

  function cancelTrainingLookup() {
    lookupGeneration += 1
    trainingLookup.value = false
    recoveryError.value = ''
    autoEndedSession.value = null
  }
```
