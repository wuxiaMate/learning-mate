<script setup>
// 약관·개인정보 처리방침 공개 페이지 /policies/terms, /policies/privacy
// - 로그인 없이 누구나 열람 (처리방침은 상시 공개 대상)
import { ref, watch } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import TermsDocument from '@/components/terms/TermsDocument.vue'
import { getPrivacyPolicy, getTerms } from '@/api/terms'
import { errorMessage } from '@/api/errors'
import { formatTermsDate } from '@/lib/termsText'

const route = useRoute()

const policy = ref(null) // { title, version, content }
const error = ref('')

// 경로의 doc → 문서 조회
// - terms: 약관 목록 중 서비스 이용약관
// - privacy: 개인정보 처리방침
async function load(doc) {
  policy.value = null
  error.value = ''
  try {
    if (doc === 'privacy') {
      policy.value = await getPrivacyPolicy()
    } else {
      const items = await getTerms()
      policy.value = items.find((item) => item.type === 'SERVICE')
    }
  } catch (e) {
    error.value = errorMessage(e, '문서를 불러오지 못했어요. 잠시 후 다시 시도해 주세요.')
  }
}

// 같은 화면 안에서 다른 문서 링크로 이동해도 다시 조회
watch(() => route.params.doc, load, { immediate: true })
</script>

<template>
  <main class="policy-page">
    <article>
      <RouterLink class="policy-brand" :to="{ name: 'login' }">
        <span class="seal" aria-hidden="true">修</span>LearningMate
      </RouterLink>

      <template v-if="policy">
        <h1>{{ policy.title }}</h1>
        <p class="policy-date">{{ formatTermsDate(policy.version) }} 시행</p>
        <TermsDocument :content="policy.content" :heading-level="2" />
      </template>
      <p v-else-if="error" class="policy-error" role="alert">{{ error }}</p>
      <p v-else role="status">문서를 불러오고 있어요.</p>

      <nav class="policy-links" aria-label="정책 문서">
        <RouterLink :to="{ name: 'policy', params: { doc: 'terms' } }">이용약관</RouterLink>
        <RouterLink :to="{ name: 'policy', params: { doc: 'privacy' } }">
          <strong>개인정보 처리방침</strong>
        </RouterLink>
      </nav>
    </article>
  </main>
</template>
