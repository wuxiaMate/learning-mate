# 문파 선택과 잠금 표시

[원본 frontend/src/views/SignupSectView.vue](../../../frontend/src/views/SignupSectView.vue) · [작업 기록](../README.md)

## 역할과 변경 내용

기존 잠금 조건과 설명을 유지하고 잠금 기호는 PNG로 표시한다.

## 핵심 코드

```vue
<!-- 수정 · 문파 선택과 잠금 표시 -->
<script setup>
// ... 기존 구현 생략
import { onMounted, ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import GateLayout from '@/components/gate/GateLayout.vue'
import { signup } from '@/api/auth'
import { errorCode, errorMessage } from '@/api/errors'
import { useSignupStore } from '@/stores/signup'
// ... 기존 구현 생략
</script>

<template>
<!-- ... 기존 구현 생략 -->
          <span v-if="!item.open" class="sect-lock">
            <img src="@/assets/icons/locked.png" width="16" height="16" alt="" />
            잠김
          </span>
<!-- ... 기존 구현 생략 -->
</template>
```
