# TogetherJoinPanel.vue

[원본 파일](../../../frontend/src/components/panels/TogetherJoinPanel.vue)

새 입장 화면에서 영물을 기본으로 하고 이미 체크한 이번 입장의 동의만 유지한다.

```vue
<script setup>
import { computed, reactive, ref } from 'vue'
// ... 기존 선언 생략
const form = reactive({
  // ... 기존 항목 생략
  display: seat?.cameraAgreed ? seat.display : 'pet', // 수정
  look: seat?.look ?? rooms.me.look ?? 'white',
  cameraAgreed: seat?.cameraAgreed === true,
})
// ... 저장 구현 생략
</script>
```
