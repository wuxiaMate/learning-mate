# 브라우저 뒤로가기

[원본 frontend/src/lib/yardBack.js](../../../frontend/src/lib/yardBack.js) · [작업 기록](../README.md)

## 역할과 변경 내용

같은 주소에 열린 화면을 위한 방문 기록을 하나만 두고 중첩 창, 패널, 수련 확인 순으로 처리한다.

## 핵심 코드

```javascript
// 추가 · 브라우저 뒤로가기
import { useAuthStore } from '@/stores/auth'
import { onBeforeUnmount, onMounted, watch } from 'vue'
import { onBeforeRouteLeave } from 'vue-router'

// 주소와 인증 가드를 바꾸지 않고, 열린 패널에 뒤로가기 한 칸을 할당한다.
// 패널 간 이동은 스토어가 담당하므로 녹화나 수련 세션을 재생성하지 않는다.
export function useYardBack(yard, training) {
  const auth = useAuthStore()
  let leaving = false
  let removing = false
  const marked = () => history.state?.yardOverlay
  function sync() {
    if (leaving || removing || !auth.user) return
    if (yard.panel.open || training.sceneActive) {
      if (!marked()) history.pushState({ ...history.state, yardOverlay: true }, '')
    } else if (marked()) {
      removing = true
      history.back()
    }
  }
  function pop(event) {
    if (
      leaving ||
      !auth.user ||
      location.pathname !== new URL(import.meta.env.BASE_URL, location.origin).pathname
    )
      return
    // 같은 URL의 내부 레이어만 소비한다. 라우터의 인증 가드는 페이지 이동에만 적용한다.
    if (removing || yard.panel.open || training.sceneActive) event.stopImmediatePropagation()
    if (removing) {
      removing = false
      sync()
      return
    }
    if (event.state?.yardOverlay) return
    if (!yard.panel.open && !training.sceneActive) return
    const nested = [...document.querySelectorAll('dialog[open]:not(#yard-panel)')]
    const top = nested.find((d) => d.contains(document.activeElement)) ?? nested.at(-1)
    if (top) {
      if (top.dispatchEvent(new Event('cancel', { cancelable: true }))) top.close()
    } else if (yard.panel.open) {
      const back = document.querySelector('#yard-panel .panel-back')
      if (back) back.click()
      else yard.backPanel()
    } else if (training.session) yard.openPanel('end')
    else training.sceneActive = false
    sync()
  }
  onMounted(() => {
    window.addEventListener('popstate', pop, true)
    sync()
  })
  watch(() => [yard.panel.open, training.sceneActive], sync, { flush: 'post' })
  onBeforeRouteLeave(() => {
    leaving = true
  })
  onBeforeUnmount(() => window.removeEventListener('popstate', pop, true))
}
```
