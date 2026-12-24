<script setup>
// 약관 본문 보기 창 (모달)
// - 열리면 닫기 버튼에 초점, Esc·바깥 클릭·닫기 버튼으로 닫음
// - Tab 초점은 창 안에서만 순환
// - 닫힌 뒤 초점 복귀는 연 쪽(부모)이 처리
import { onMounted, ref, useId } from 'vue'
import TermsDocument from './TermsDocument.vue'
import { formatTermsDate } from '@/lib/termsText'

defineProps({
  title: { type: String, required: true },
  version: { type: String, required: true },
  content: { type: String, required: true },
})
const emit = defineEmits(['close'])

const titleId = useId()
const dialog = ref(null)
const closeButton = ref(null)

onMounted(() => closeButton.value?.focus())

function onKeydown(event) {
  if (event.key === 'Escape') {
    event.stopPropagation()
    emit('close')
    return
  }
  if (event.key !== 'Tab') return

  // 창 안의 초점 대상: 본문(스크롤용)과 닫기 버튼
  const focusable = dialog.value.querySelectorAll('[tabindex="0"], button')
  const first = focusable[0]
  const last = focusable[focusable.length - 1]
  if (event.shiftKey && document.activeElement === first) {
    event.preventDefault()
    last.focus()
  } else if (!event.shiftKey && document.activeElement === last) {
    event.preventDefault()
    first.focus()
  }
}
</script>

<template>
  <div class="terms-dialog-backdrop" @click.self="emit('close')">
    <section
      ref="dialog"
      class="terms-dialog"
      role="dialog"
      aria-modal="true"
      :aria-labelledby="titleId"
      @keydown="onKeydown"
    >
      <header>
        <h2 :id="titleId">{{ title }}</h2>
        <p>{{ formatTermsDate(version) }} 시행</p>
      </header>
      <div class="terms-dialog-body" tabindex="0" :aria-label="`${title} 본문`">
        <TermsDocument :content="content" />
      </div>
      <footer>
        <button ref="closeButton" type="button" class="terms-dialog-close" @click="emit('close')">
          닫기
        </button>
      </footer>
    </section>
  </div>
</template>
