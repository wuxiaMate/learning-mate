# RoomInvitePanel.vue

[원본 파일](../../../frontend/src/components/panels/RoomInvitePanel.vue)

멤버에게 코드와 링크, 만료 시각을 제공한다. 방장에게 발급·재발급 버튼을 표시하고 클립보드가 차단되면 수동 복사를 안내한다.

## 주요 구현

```vue
// 추가
<script setup>
import { computed, ref, watch, onScopeDispose } from 'vue'
import { roomInvite } from '@/api/rooms'
import { errorMessage } from '@/api/errors'

const props = defineProps({ room: { type: Object, required: true }, revision: Number })
const expanded = ref(false)
const invite = ref(null)
const busy = ref(false)
const feedback = ref('')
const code = computed(() => invite.value?.code.match(/.{4}/g)?.join('-') ?? '')
const link = computed(
  () => new URL(import.meta.env.BASE_URL + '?invite=' + code.value, location.origin).href,
)
const expires = computed(() =>
  new Date(invite.value?.expiresAt).toLocaleString('ko-KR', {
    timeZone: 'Asia/Seoul',
    dateStyle: 'short',
    timeStyle: 'short',
  }),
)
let request
onScopeDispose(() => request?.abort())
watch([expanded, () => props.revision], () => {
  if (expanded.value && !busy.value) load(false)
})

async function load(issue) {
  request?.abort()
  const current = new AbortController()
  request = current
  busy.value = true
  feedback.value = ''
  try {
    const result = await roomInvite(props.room.id, issue, current.signal)
    if (!current.signal.aborted) invite.value = result
  } catch (error) {
    if (!current.signal.aborted)
      feedback.value = errorMessage(error, '초대 코드를 확인하지 못했어요.')
  } finally {
    if (!current.signal.aborted) busy.value = false
  }
}
async function copy(value) {
  try {
    await navigator.clipboard.writeText(value)
    feedback.value = '복사했어요.'
  } catch {
    feedback.value = '입력칸에서 직접 복사해 주세요.'
  }
}
</script>

<template>
  <section class="room-invite">
    <button
      type="button"
      class="quiet-button"
      :aria-expanded="expanded"
      @click="expanded = !expanded"
    >
      멤버 초대
    </button>
    <template v-if="expanded">
      <p v-if="busy" role="status">초대 코드 확인 중…</p>
      <template v-else-if="invite">
        <div v-for="(value, label) in { 코드: code, 링크: link }" :key="label" class="room-copy">
          <input
            :aria-label="'초대 ' + label"
            :value="value"
            readonly
            @focus="$event.target.select()"
          />
          <button type="button" class="quiet-button" @click="copy(value)">{{ label }} 복사</button>
        </div>
        <p>한국 시간 {{ expires }}까지 유효해요. 비밀번호 방은 비밀번호도 필요해요.</p>
      </template>
      <p v-else-if="!room.owned">방장에게 초대 코드 발급을 요청해 주세요.</p>
      <button
        v-if="room.owned"
        type="button"
        class="quiet-button"
        :disabled="busy"
        @click="load(true)"
      >
        {{ invite ? '재발급하고 이전 코드 무효화' : '24시간 초대 코드 발급' }}
      </button>
      <span role="status">{{ feedback }}</span>
    </template>
  </section>
</template>
```
