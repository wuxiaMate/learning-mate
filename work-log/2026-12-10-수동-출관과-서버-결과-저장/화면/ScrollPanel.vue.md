# ScrollPanel.vue

Escape 키도 출관 요청 상태를 확인하는 닫기 함수를 타도록 연결해요. [원본 파일](../../../frontend/src/components/yard/ScrollPanel.vue)

```vue
<!-- 추가 또는 수정 -->
  <dialog
    id="yard-panel"
    ref="dialog"
    class="panel"
    aria-labelledby="panel-title"
    :data-panel="name || null"
    :class="{ 'side-reference-panel': isReferencePanel(name) }"
    @cancel.prevent="yard.closePanel()"
    @close="onClose"
    @click="onClick"
  >
    <div class="panel-fabric" aria-hidden="true"></div>
    <header class="panel-heading">
<!-- … 기존 구현 생략 -->
```
