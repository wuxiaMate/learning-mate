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
/* 로그인 그림의 제목 왼쪽 빈 곳에 겹쳐 배치 → 그림·소셜 버튼 자리는 그대로 유지
   제목 왼쪽 끝 = 가운데에서 그림 폭(높이의 0.705배)의 23%만큼 떨어진 곳 */
.dev-login {
  position: absolute;
  top: calc(24px + var(--safe-top));
  left: 10px;
  width: calc(50cqw - min(97cqw, var(--poster-height) * 0.705) * 0.23 - 18px);
}

.dev-login-actions {
  display: grid;
  gap: 6px;
}

.dev-login button {
  grid-template-columns: minmax(0, 1fr);
  min-height: 44px;
  padding: 4px;
  border-style: dashed;
  font-size: 12px;
  line-height: 1.3;
  text-align: center;
  text-wrap: balance;
}

.dev-login p {
  margin: 6px 0 0;
  color: var(--muted);
  font-size: 11px;
  line-height: 1.4;
  text-align: center;
  text-wrap: balance;
}

/* 긴 오류 문구는 그림 위에서도 읽히도록 흰 상자로 표시 */
.dev-login p.error {
  width: min(220px, 60cqw);
  padding: 8px 10px;
  border: 1px solid var(--cinnabar);
  border-radius: 7px;
  background: #fff;
  color: var(--cinnabar);
  font-size: 13px;
  font-weight: 700;
  text-align: left;
}

/* 버튼이 빠진 만큼 그림이 가운데로 내려오지 않도록 옮기기 전 시작 위치 유지 */
:global(.app-frame .gate-login.poster:has(.dev-login)) {
  justify-content: flex-start;
  padding-top: calc(max(20px, (100dvh - 983.4px) / 2) + var(--safe-top));
}
</style>
