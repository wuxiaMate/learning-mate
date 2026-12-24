<script setup>
// 설정 > 내 계정의 직업 변경 (고르면 바로 저장, 실패하면 이전 값으로 복원)
import { ref } from 'vue'
import { errorMessage } from '@/api/errors'
import { OCCUPATIONS } from '@/lib/occupations'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const saving = ref(false)
const status = ref('')

async function save(event) {
  const select = event.target
  saving.value = true
  status.value = ''
  try {
    await auth.changeOccupation(select.value)
    status.value = '직업을 변경했어요.'
  } catch (error) {
    select.value = auth.user?.occupation ?? ''
    status.value = errorMessage(error, '직업을 저장하지 못했어요. 다시 시도해 주세요.')
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <div class="occupation-setting">
    <label class="settings-row">
      <span>직업</span>
      <select
        name="occupation"
        :value="auth.user?.occupation ?? ''"
        :disabled="saving || !auth.user"
        aria-describedby="settings-occupation-status"
        @change="save"
      >
        <option value="" disabled>선택해 주세요</option>
        <option v-for="item in OCCUPATIONS" :key="item.code" :value="item.code">
          {{ item.label }}
        </option>
      </select>
    </label>
    <p id="settings-occupation-status" class="hint" role="status">{{ status }}</p>
  </div>
</template>

<style scoped>
.occupation-setting {
  margin-top: 12px;
}

.settings-row {
  grid-template-columns: minmax(0, 1fr) minmax(0, 2fr);
}

select {
  width: 100%;
  min-height: 42px;
  padding: 8px 10px;
  border: 1px solid var(--line);
  border-radius: 4px;
  background: #fcf5df;
  color: inherit;
  font: inherit;
  font-size: 16px;
}
</style>
