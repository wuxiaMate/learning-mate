# index.js

[원본 파일](../../../frontend/src/router/index.js)

로그인 전에 초대 쿼리를 현재 탭에 보관하고 주소에서 제거한다. 인증을 마치면 원래 초대를 처리할 수 있다.

## 주요 구현

```javascript
import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
// 기존 구현 생략
})

// requiresAuth가 설정된 화면에 들어가기 전에 /me로 세션을 확인해요.
router.beforeEach(async (to) => {
// 수정
  if (to.name === 'yard' && typeof to.query.invite === 'string') {
    sessionStorage.setItem('room-invite', to.query.invite.slice(0, 64))
    const query = { ...to.query }
    delete query.invite
    return { name: 'yard', query, replace: true }
  }
  if (!to.meta.requiresAuth) return

  try {
    await useAuthStore().refresh()
// 기존 구현 생략
export default router
```
