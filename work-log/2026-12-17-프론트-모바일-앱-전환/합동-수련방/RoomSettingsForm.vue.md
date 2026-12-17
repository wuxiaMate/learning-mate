# 방장 설정 편집

[원본 frontend/src/components/panels/RoomSettingsForm.vue](../../../frontend/src/components/panels/RoomSettingsForm.vue) · [작업 기록](../README.md)

## 역할과 변경 내용

열기 전에 초기화하여 뒤늦은 toggle 이벤트가 방장이 입력한 이름을 덮어쓰지 않게 한다.

## 핵심 코드

```vue
<!-- 수정 · 방장 설정 편집 -->
<script setup>
import { onScopeDispose, reactive, ref } from 'vue'
import { errorMessage } from '@/api/errors'
import { ROOM_CATEGORY_LABELS, updateRoomSettings } from '@/api/rooms'
import { ROOM_NAME_MAX } from '@/lib/inputLimits'
import { ROOM_CAPACITY_MAX, ROOM_DESCRIPTION_MAX } from '@/stores/rooms'

const props = defineProps({ room: { type: Object, required: true } })
const emit = defineEmits(['updated'])
const form = reactive({})
const details = ref(null)
const saving = ref(false)
const error = ref('')
const controller = new AbortController()
onScopeDispose(() => controller.abort())

function reset() {
  const room = props.room
  Object.assign(form, {
    version: room.version,
    name: room.name,
    category: Object.keys(ROOM_CATEGORY_LABELS).find(
      (code) => ROOM_CATEGORY_LABELS[code] === room.category,
    ),
    goalHours: room.goalHours,
    capacity: room.capacity,
    description: room.description ?? '',
    nicknameRule: room.nicknameRule ?? '',
    passwordAction: 'KEEP',
    password: '',
  })
  error.value = ''
}

// toggle 이벤트는 다음 작업에서 실행될 수 있어 첫 입력을 덮어쓴다.
function beforeToggle() {
  if (!details.value.open) reset()
}
// ... 기존 구현 생략
</script>
```
