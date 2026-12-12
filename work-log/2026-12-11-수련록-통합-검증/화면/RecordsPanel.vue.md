# RecordsPanel.vue

[RecordsPanel.vue](../../../frontend/src/components/panels/RecordsPanel.vue)

RecordsPanel에서 수련록 통합 검증을 처리한다.

변경된 구현을 아래에 표시했다.

```vue
    sort: month ? undefined : sort,
    page: view.value.searchPage ?? 0,
  }
})
const datesKey = computed(() => (searchParams.value ? JSON.stringify(searchParams.value) : null))
const matchesKey = computed(() =>
  searchParams.value && view.value.searchDay
    ? JSON.stringify({ ...searchParams.value, date: view.value.searchDay })
    : null,
)
const datesQuery = useApiQuery(
  datesKey,
  async (key, signal) =>
    key ? { key, result: await searchRecordDates(JSON.parse(key), signal) } : null,
  '조건에 맞는 날짜를 불러오지 못했어요.',
)
const matchesQuery = useApiQuery(
  matchesKey,
  async (key, signal) => (key ? { key, rows: await searchRecords(JSON.parse(key), signal) } : null),
  '선택한 날짜의 기록을 불러오지 못했어요.',
)
const dateResult = computed(() =>
  datesQuery.data.value?.key === datesKey.value ? datesQuery.data.value.result : null,
```

```vue
  const seconds = monthAll
    ? summaries.value.reduce((total, day) => total + day.focusSeconds, 0)
    : records.reduce((total, { record }) => total + record.duration / 1000, 0)
  return {
    heading: monthAll
      ? Number(date.slice(5, 7)) + '월 전체'
      : date === today.value
        ? '오늘'
        : longDayFormatter.format(localDate(date)),
    empty: monthAll ? '날짜를 선택하면 그날 수련이 표시돼요.' : '이날 남긴 수련 기록이 없어요.',
    total: formatDuration(seconds * 1000),
    days: monthAll || !records.length ? [] : [{ day: date, list: records }],
  }
```

```vue
        @click="selectDay(cell.day)"
      >
        <span>{{ cell.label }}</span>
        <small v-if="cell.summary" class="record-calendar-total">
          {{ cell.summary.sessionCount }}회<br />{{
            formatDuration(cell.summary.focusSeconds * 1000)
          }}
        </small>
      </button>
    </div>
    <button
```

```vue
      이 달 전체
    </button>
  </nav>

  <form
    v-else
    id="record-filters"
    class="record-filters"
    @submit.prevent="search"
    @reset.prevent="resetFilters"
  >
    <label class="schedule-field">
      연도<input
        v-model.number="draft.year"
        name="year"
        type="number"
        min="1000"
        max="9998"
        required
      />
    </label>
    <label class="schedule-field">
      월<select v-model="draft.month" name="month">
        <option value="">전체</option>
```

```vue
    <label class="schedule-field">
      과목<select v-model="draft.subject" name="subject">
        <option value="">전체</option>
        <option value="none">과목 없음</option>
        <option v-for="subject in subjects.items" :key="subject.id" :value="subject.id">
          {{ subject.name }}
        </option>
      </select>
    </label>
    <label class="schedule-field">
      시험<select v-model="draft.examId" name="exam">
```

```vue
          :aria-expanded="String(group.day === view.searchDay)"
          :aria-controls="group.day === view.searchDay ? 'record-search-day-results' : null"
          @click="toggleSearchDay(group.day)"
        >
          {{ group.label }} · {{ group.sessionCount }}회 ·
          {{ formatDuration(group.focusSeconds * 1000) }}
          <span class="record-entry-arrow" aria-hidden="true"></span>
        </button>
        <ul
          v-if="!searching || group.day === view.searchDay"
```

```vue
      </div>
      <p v-else-if="loading" class="journal-empty" role="status">불러오는 중이에요.</p>
      <p v-else-if="!results.days.length" class="journal-empty">{{ results.empty }}</p>
    </div>
    <nav
      v-if="searching && !selected.month && dateResult?.totalDays > dateResult?.size"
      class="side-inline-links"
      aria-label="검색 결과 페이지"
    >
      <button
        class="side-text-button"
        type="button"
        :disabled="dateResult.page === 0"
        @click="changePage(dateResult.page - 1)"
      >
        이전
      </button>
      <span
        >{{ dateResult.page + 1 }} / {{ Math.ceil(dateResult.totalDays / dateResult.size) }}</span
      >
      <button
        class="side-text-button"
        type="button"
        :disabled="(dateResult.page + 1) * dateResult.size >= dateResult.totalDays"
        @click="changePage(dateResult.page + 1)"
      >
        다음
      </button>
    </nav>
  </div>
</template>

<style scoped>
.record-calendar-total {
  display: block;
  font-size: 0.65rem;
  line-height: 1.2;
}
.record-month-day[data-has-record]::after {
  display: none;
}
</style>
```
