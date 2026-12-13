# RoundDetail.vue

[RoundDetail.vue](../../../frontend/src/components/panels/RoundDetail.vue)

RoundDetail에서 수련록 기록 수정을 처리한다.

변경된 구현을 아래에 표시했다.

```vue
const props = defineProps({
  record: { type: Object, default: null },
  index: { type: Number, required: true },
})
const emit = defineEmits(['saved'])
const journal = useJournalStore()

const editing = ref(false)
const message = ref('')
```

```vue

async function onSaved() {
  editing.value = false
  message.value = '기록을 저장했어요.'
  emit('saved')
  await nextTick()
  editButton.value?.focus()
}

```

```vue
      <button
        ref="editButton"
        class="side-text-button record-detail-edit"
        type="button"
        :hidden="(!record.sessionId && index < 0) || editing"
        @click="startEdit"
      >
        기록 수정
      </button>
```

```vue
      <RecordEditForm
        v-if="editing"
        :key="formKey"
        :index="index"
        :record="record"
        @cancel="stopEdit"
        @saved="onSaved"
      />
    </div>
```
