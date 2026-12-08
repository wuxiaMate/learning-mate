<script setup>
import { onMounted, ref } from 'vue'
import { errorCode, errorMessage } from '@/api/errors'
import { getMarketingConsent, putMarketingConsent } from '@/api/users'

const consent = ref(null)
const checked = ref(false)
const loading = ref(true)
const saving = ref(false)
const status = ref('')

/**
 * 현재 마케팅 수신 상태 조회
 * 1. 서버 상태를 스위치에 반영
 * 2. 조회 실패 시 재시도 버튼과 오류 안내 표시
 */
async function loadConsent() {
  loading.value = true
  status.value = ''
  try {
    consent.value = await getMarketingConsent()
    checked.value = consent.value.agreed
  } catch (error) {
    consent.value = null
    status.value = errorMessage(error, '마케팅 수신 상태를 불러오지 못했어요.')
  } finally {
    loading.value = false
  }
}

/**
 * 마케팅 수신 스위치 변경
 * 1. 선택한 값과 화면의 약관 버전을 서버에 전달
 * 2. 성공 시 응답 상태와 동의 또는 철회 안내 반영
 * 3. 실패 시 이전 선택 복원, 약관 버전 변경 시 현재 약관과 상태 다시 조회
 */
async function saveConsent(event) {
  if (!consent.value || saving.value) return

  checked.value = event.target.checked
  saving.value = true
  status.value = ''
  try {
    consent.value = await putMarketingConsent(checked.value, consent.value.version)
    checked.value = consent.value.agreed
    status.value = checked.value ? '마케팅 수신에 동의했어요.' : '마케팅 수신 동의를 철회했어요.'
  } catch (error) {
    checked.value = consent.value.agreed
    if (errorCode(error) === 'TERMS_VERSION_OUTDATED') await loadConsent()
    if (consent.value) {
      status.value = errorMessage(error, '마케팅 수신 설정을 저장하지 못했어요.')
    }
  } finally {
    saving.value = false
  }
}

onMounted(loadConsent)
</script>

<template>
  <div class="marketing-consent" :aria-busy="loading || saving">
    <label class="settings-row">
      <span>마케팅 수신 동의</span>
      <input
        type="checkbox"
        role="switch"
        :checked="checked"
        :disabled="loading || saving || !consent"
        :aria-describedby="consent?.summary ? 'settings-marketing-summary' : undefined"
        @change="saveConsent"
      />
    </label>
    <p v-if="consent?.summary" id="settings-marketing-summary" class="hint">
      {{ consent.summary }}
    </p>
    <div class="settings-save">
      <p class="hint" role="status">{{ status }}</p>
      <button
        v-if="!loading && !consent"
        class="side-text-button"
        type="button"
        @click="loadConsent"
      >
        다시 불러오기
      </button>
    </div>
  </div>
</template>

<style scoped>
.marketing-consent {
  margin-top: 12px;
  border-top: 1px solid var(--line);
}

input[role='switch'] {
  appearance: none;
  width: 34px;
  height: 19px;
  border: 1px solid #ae9271;
  border-radius: 12px;
  background: radial-gradient(circle at 8px 50%, #927559 0 5px, transparent 6px), #e9dbc1;
  cursor: pointer;
}

input[role='switch']:checked {
  border-color: #58674f;
  background:
    radial-gradient(circle at calc(100% - 8px) 50%, #fff3de 0 5px, transparent 6px), #728268;
}

input[role='switch']:disabled {
  opacity: 0.6;
  cursor: default;
}
</style>
