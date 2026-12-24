<script setup>
import { onBeforeUnmount, ref } from 'vue'
import { getStudyMaterial } from '@/api/studyAgent'

/** 단원 자료를 새 탭으로 여는 링크. 자료가 있는지 먼저 확인하고, 단원이 바뀌면 key로 새로 만들어 쓴다. */
const props = defineProps({
  stage: { type: Number, required: true },
  unitKey: { type: String, required: true },
})

const state = ref('loading')
const name = ref('')
let controller = null

async function load() {
  const request = new AbortController()
  controller = request
  state.value = 'loading'
  try {
    const found = await getStudyMaterial(props.stage, props.unitKey, request.signal)
    name.value = found?.unitName ?? ''
    state.value = found ? 'ready' : 'empty'
  } catch {
    if (!request.signal.aborted) state.value = 'failed'
  }
}
void load()
onBeforeUnmount(() => controller?.abort())
</script>

<template>
  <RouterLink
    v-if="state === 'ready'"
    :to="{ name: 'study-material', params: { stage, unitKey } }"
    target="_blank"
    >{{ name }}.html</RouterLink
  >
  <span v-else-if="state === 'empty'">아직 준비 중이에요</span>
  <span v-else-if="state === 'failed'" role="alert">
    불러오지 못했어요
    <button class="side-text-button" type="button" @click="load">다시 불러오기</button>
  </span>
  <span v-else role="status">확인하고 있어요</span>
</template>
