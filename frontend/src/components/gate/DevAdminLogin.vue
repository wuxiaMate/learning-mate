<script setup>
// 개발용: local 백엔드의 테스트 로그인(/api/dev/login)으로 admin 계정에 바로 들어가요.
// 개발 서버에서 VITE_DEV_ADMIN_NICKNAME이 있을 때만 정문에 붙어요. 배포용 빌드에는 들어가지 않아요. (README 참고)
// id(UUID)는 DB를 다시 만들 때마다 바뀌어서, 시더가 늘 같은 이름으로 만드는 무호로 들어가요.
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { devLogin } from '@/api/auth'
import { errorMessage } from '@/api/errors'

const props = defineProps({
  nickname: { type: String, required: true },
})

const router = useRouter()
const loading = ref(false)
const error = ref('')

async function enter() {
  if (loading.value) return
  loading.value = true
  error.value = ''
  try {
    await devLogin(props.nickname)
    await router.replace({ name: 'yard' })
  } catch (e) {
    error.value = errorMessage(
      e,
      'admin 계정으로 들어가지 못했어요. local 백엔드가 켜져 있는지 확인해 주세요.',
    )
    loading.value = false
  }
}
</script>

<template>
  <div class="dev-login">
    <button type="button" :disabled="loading" @click="enter">
      {{ loading ? '들어가는 중…' : 'admin 계정으로 입장' }}
    </button>
    <p :class="{ error: Boolean(error) }" :role="error ? 'alert' : undefined">
      {{ error || `개발용 · local 백엔드 ${nickname} 계정` }}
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
