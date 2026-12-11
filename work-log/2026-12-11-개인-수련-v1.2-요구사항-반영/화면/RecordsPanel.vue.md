# RecordsPanel.vue

결과에서 연무장으로 돌아갈 때 수련록 화면의 선택 상태가 비어도 안전하게 표시한다. [원본 파일](../../../frontend/src/components/panels/RecordsPanel.vue)

```vue
<!-- 수정 -->
const props = defineProps(PANEL_PROPS)
const journal = useJournalStore()
const yard = useYardStore()

const view = computed(
  () =>
    yard.recordView ?? {
      date: journal.focusToday(),
      monthAll: true,
      filters: {},
    },
)
const searching = computed(() => view.value.searching)
const today = computed(() => journal.focusToday())
// 다른 화면에서 돌아와 펼쳐 둔 회차를 다시 보여 줄 때만 그 회차로 초점을 옮겨요.
const restoring = ref(view.value.expanded !== undefined)
```
