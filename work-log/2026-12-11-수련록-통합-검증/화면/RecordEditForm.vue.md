# RecordEditForm.vue

[RecordEditForm.vue](../../../frontend/src/components/panels/RecordEditForm.vue)

RecordEditForm에서 수련록 통합 검증을 처리한다.

변경된 구현을 아래에 표시했다.

```vue
        subjectId: linked.subjectId,
        examId: draft.exam || null,
      })
      if (!active) return
      if (props.index >= 0)
        journal.updateRecord(props.index, { ...draft, ...linked, tag: current.tag })
      emit('saved')
      return
    }
    const result = journal.updateRecord(props.index, { ...draft, ...linked, tag: current.tag })
```
