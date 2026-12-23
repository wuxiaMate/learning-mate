<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { devLogin } from '@/api/auth'
import { errorMessage } from '@/api/errors'

const props = defineProps({
  adminNickname: { type: String, default: '' },
})

// LocalDataSeeder가 만드는 무호로 테스트 계정을 조회해요.
const accounts = ['테스트 계정 A', '테스트 계정 B', '테스트 계정 C'].map((nickname) => ({
  nickname,
  destination: `${nickname}로`,
}))
const adminNickname = props.adminNickname.trim()
if (
  adminNickname &&
  !accounts.some(({ nickname }) => nickname.toLowerCase() === adminNickname.toLowerCase())
) {
  accounts.unshift({ nickname: adminNickname, destination: 'admin 계정으로' })
}

const router = useRouter()
const loadingNickname = ref(null)
const error = ref('')

async function enter({ nickname, destination }) {
  if (loadingNickname.value !== null) return
  loadingNickname.value = nickname
  error.value = ''
  try {
    await devLogin(nickname)
    await router.replace({ name: 'yard' })
  } catch (e) {
    error.value = errorMessage(
      e,
      `${destination} 들어가지 못했어요. local 백엔드가 켜져 있는지 확인해 주세요.`,
    )
  } finally {
    loadingNickname.value = null
  }
}
</script>

<template>
  <div class="dev-login">
    <div class="dev-login-actions">
      <button
        v-for="account in accounts"
        :key="account.nickname"
        type="button"
        :disabled="loadingNickname !== null"
        @click="enter(account)"
      >
        {{ loadingNickname === account.nickname ? '들어가는 중…' : `${account.destination} 입장` }}
      </button>
    </div>
    <p :class="{ error: Boolean(error) }" :role="error ? 'alert' : undefined">
      {{ error || '개발용 · local 백엔드 계정' }}
    </p>
  </div>
</template>

<style scoped>
.dev-login {
  margin-top: 20px;
  padding-top: 16px;
  border-top: 1px dashed var(--line);
}

.dev-login button {
  grid-template-columns: minmax(0, 1fr);
  border-style: dashed;
}

.dev-login-actions {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 150px), 1fr));
  gap: 8px;
}

.dev-login p {
  margin: 8px 0 0;
  color: var(--muted);
  font-size: 13px;
  line-height: 1.5;
}

.dev-login p.error {
  color: var(--cinnabar);
  font-weight: 700;
}
</style>
