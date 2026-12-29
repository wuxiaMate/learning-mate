<script setup>
// 카메라 거치 화면: 내 카메라를 보며 기기를 놓고 완료를 누르면 그때의 거치 각도를 넘긴다.
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { watchPhoneAngle } from '@/lib/phoneLift'

const props = defineProps({
  stream: { type: Object, default: null },
  cancellable: { type: Boolean, default: false },
  busy: { type: Boolean, default: false },
})
const emit = defineEmits(['done', 'cancel'])

const dialog = ref(null)
const angle = watchPhoneAngle()

function onCancel() {
  if (!props.busy) emit('cancel')
}

onMounted(() => dialog.value.showModal())
onBeforeUnmount(() => angle.stop())
</script>

<template>
  <dialog ref="dialog" class="camera-setup" aria-label="카메라 거치" @cancel.prevent="onCancel">
    <video :srcObject="stream" aria-label="내 카메라" autoplay muted playsinline></video>
    <div class="camera-setup-actions">
      <button
        v-if="cancellable"
        class="quiet-button"
        type="button"
        :disabled="busy"
        @click="onCancel"
      >
        취소
      </button>
      <button
        class="primary"
        type="button"
        autofocus
        :disabled="busy"
        @click="emit('done', angle.current())"
      >
        완료
      </button>
    </div>
  </dialog>
</template>

<style scoped>
.camera-setup[open] {
  display: grid;
  grid-template-rows: minmax(0, 1fr) auto;
  gap: 16px;
  box-sizing: border-box;
  inline-size: 100%;
  block-size: 100dvh;
  max-width: none;
  max-height: none;
  margin: 0;
  padding: max(16px, var(--safe-top)) 16px max(16px, var(--safe-bottom));
  border: 0;
  background: #0d181d;
}
.camera-setup video {
  inline-size: 100%;
  block-size: 100%;
  min-block-size: 0;
  object-fit: contain;
}
.camera-setup-actions {
  display: flex;
  justify-self: center;
  gap: 8px;
  inline-size: min(100%, 420px);
}
.camera-setup-actions button {
  flex: 1;
  min-block-size: 48px;
}
</style>
