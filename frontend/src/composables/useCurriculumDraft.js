import { computed, onBeforeUnmount, reactive, ref, watch } from 'vue'
import { errorCode } from '@/api/errors'
import { getSchedule } from '@/api/plans'
import { recalculateCurriculum, saveCurriculum } from '@/api/studyAgent'
import { restOfWeek, shiftDate, weekBounds } from '@/lib/dates'
import { planFromResponse, planMinutes, slotOnDate } from '@/lib/plans'
import { AGENT_PLAN_COLOR } from '@/lib/studyAgent'

// 기간을 시작일부터 7일로 짠 이전 보관 값(study-agent-draft)은 이어 열지 않는다.
const STORAGE_KEY = 'study-agent-draft-week'
const SUBJECT_COLORS = ['NAVY', 'GREEN', 'ORANGE', 'PURPLE', 'BLUE']
const EXTRA_UNITS = {
  full: { short: '전범위', name: '전 범위', color: 'RED' },
  review: { short: '복습', name: '이번 주 복습', color: 'YELLOW' },
  general: { short: '이어서', name: '지난 과제', color: 'BLACK' },
}

const kinds = (item) => (item.blocks ?? []).map((block) => block.kind)

/** 사용자가 고칠 수 있는 값. title·todos는 직접 쓴 글만 담고 비어 있으면 자동 문구를 쓴다. */
function entryOf(item) {
  return {
    slotId: item.slotId,
    date: item.date,
    time: item.time,
    end: item.end,
    unitKey: item.unitKey ?? null,
    activity: item.activity ?? null,
    resumeMinutes: item.resumeMinutes ?? 0,
    lecture: true,
    title: null,
    todos: {},
  }
}

export function draftPeriod({ date, time, end }) {
  const start = Date.parse(`${date}T${time}:00+09:00`)
  return {
    startsAt: new Date(start).toISOString(),
    endsAt: new Date(start + planMinutes(time, end) * 60000).toISOString(),
  }
}

export function overlaps(left, right) {
  return (
    Date.parse(left.startsAt) < Date.parse(right.endsAt) &&
    Date.parse(right.startsAt) < Date.parse(left.endsAt)
  )
}

/** 임시 보관한 커리큘럼 읽기 (다른 사용자의 것이거나 모두 지난 계획이면 지우고 null) */
export function loadDraft(owner, today) {
  try {
    const saved = JSON.parse(sessionStorage.getItem(STORAGE_KEY))
    if (saved?.owner === owner && weekBounds(saved.startDate).to >= today) return saved
  } catch {
    // 읽을 수 없는 값은 아래에서 지운다.
  }
  clearDraft()
  return null
}

export function clearDraft() {
  sessionStorage.removeItem(STORAGE_KEY)
}

/**
 * 저장하기 전의 커리큘럼 수정
 * 1. 처음 제안(original)은 그대로 두고 사용자가 고친 값(entries)만 따로 보관
 * 2. 시간·과목·강의를 바꾸면 서버가 시간 배분과 이어 볼 구간을 다시 계산 (AI 미사용)
 * 3. 기존 일정과의 겹침은 화면에서 먼저 표시하고 완료할 때 서버가 다시 확인
 */
export function useCurriculumDraft() {
  const state = reactive({
    startDate: '',
    lastDate: '',
    stage: null,
    studyMode: null,
    examId: null,
    subjectName: null,
    subjects: [],
    original: [],
    entries: [],
    items: [],
    removed: null,
    requestId: '',
  })
  const existing = ref([])
  const existingFailed = ref(false)
  const busy = ref(false)
  let context = null
  let request = null

  const tracked = computed(() => Boolean(state.stage))
  const dates = computed(() => (state.startDate ? restOfWeek(state.startDate) : []))

  // ------------------------------------------------------------
  // 1. 화면에 보일 계획
  // ------------------------------------------------------------

  function subjectOf(item) {
    const index = state.subjects.findIndex((subject) => subject.code === item.subject)
    const subject = state.subjects[index]
    if (subject) {
      const color = SUBJECT_COLORS[index % SUBJECT_COLORS.length]
      return { short: subject.shortName, name: subject.name, color }
    }
    return (
      EXTRA_UNITS[item.unitKey] ?? { short: item.tag, name: item.title, color: AGENT_PLAN_COLOR }
    )
  }

  /**
   * 다시 계산한 결과와 글 합치기
   * 1. 직접 쓴 이름과 할 일을 가장 먼저 사용
   * 2. 항목이 처음 제안과 같으면 처음 받은 안내 문구 유지
   * 3. 항목이 바뀌었거나 새로 생긴 할 일은 서버의 기본 문구 사용
   * 4. 직접 쓴 할 일의 시간이 없어졌으면 지우지 않고 마지막 할 일에 표시
   */
  function view(entry) {
    const item = state.items.find(({ slotId }) => slotId === entry.slotId)
    const original = state.original.find(({ slotId }) => slotId === entry.slotId)
    const same = original.unitKey === item.unitKey
    const originalKinds = kinds(original)
    const todo = kinds(item).map(
      (kind, index) =>
        entry.todos[kind] ??
        (same ? original.todo?.[originalKinds.indexOf(kind)] : null) ??
        item.todo[index],
    )
    const moved = Object.keys(entry.todos).find((kind) => !kinds(item).includes(kind))
    if (moved && !entry.todos[kinds(item).at(-1)]) todo[todo.length - 1] = entry.todos[moved]
    const sameShape = same && originalKinds.join() === kinds(item).join()
    return {
      ...item,
      ...draftPeriod(item),
      subjectInfo: subjectOf(item),
      title: entry.title ?? item.title,
      focus: same ? original.focus : item.focus,
      reason: same ? original.reason : null,
      check: sameShape ? original.check : item.check,
      todo,
      entry,
      edited: JSON.stringify(entry) !== JSON.stringify(entryOf(original)),
    }
  }

  const plans = computed(() => {
    const views = state.entries
      .map(view)
      .sort((left, right) => left.startsAt.localeCompare(right.startsAt))
    return views.map((plan) => ({
      ...plan,
      conflicts: [...existing.value, ...views.filter((other) => other.slotId !== plan.slotId)]
        .filter((other) => overlaps(plan, other))
        .map((other) => ({ ...other, name: other.name ?? other.title })),
    }))
  })
  const conflicted = computed(() => plans.value.filter((plan) => plan.conflicts.length))
  const edited = computed(
    () => state.entries.length !== state.original.length || plans.value.some((plan) => plan.edited),
  )

  /** 하루에 걸친 조각 목록 (분 단위 시작·끝) */
  function piecesOn(list, day) {
    return list.flatMap((plan) => {
      const slot = slotOnDate(plan.startsAt, plan.endsAt, day)
      return slot ? [{ plan, ...slot }] : []
    })
  }

  // ------------------------------------------------------------
  // 2. 열기와 임시 보관
  // ------------------------------------------------------------

  function open(result, options) {
    const items = result.items.map((item, index) => ({
      ...item,
      slotId: item.slotId ?? `c${index}`,
    }))
    Object.assign(state, {
      ...options,
      subjects: result.subjects ?? [],
      original: items,
      entries: items.map(entryOf),
      items,
      removed: null,
      requestId: crypto.randomUUID(),
    })
    void refreshExisting()
  }

  function restore(saved) {
    Object.assign(state, saved)
    void refreshExisting()
  }

  /** 1. 보관할 화면 정보를 정하고 이후 바뀔 때마다 같은 탭에 저장 (저장 공간을 쓸 수 없으면 보관만 생략) */
  function keep(owner, page) {
    context = { owner, page }
    persist()
  }

  function persist() {
    if (!context || !state.original.length) return
    try {
      sessionStorage.setItem(
        STORAGE_KEY,
        JSON.stringify({ ...context, startDate: state.startDate, state }),
      )
    } catch {
      // 저장 공간이 막힌 브라우저에서는 창을 닫기 전까지만 유지한다.
    }
  }
  watch(state, persist)

  function close() {
    context = null
    request?.abort()
    clearDraft()
    Object.assign(state, { original: [], entries: [], items: [], removed: null })
  }

  /** 1. 그 주 일요일과 자정을 넘긴 다음 날까지 기존 일정 조회 (실패하면 완료할 때 서버가 확인) */
  async function refreshExisting() {
    request?.abort()
    const controller = new AbortController()
    request = controller
    try {
      const data = await getSchedule(
        state.startDate,
        shiftDate(weekBounds(state.startDate).to, 1),
        controller.signal,
      )
      if (controller.signal.aborted) return
      existing.value = data.plans.map(({ plan }) => planFromResponse(plan))
      existingFailed.value = false
    } catch {
      if (!controller.signal.aborted) existingFailed.value = true
    }
  }
  onBeforeUnmount(() => request?.abort())

  // ------------------------------------------------------------
  // 3. 수정
  // ------------------------------------------------------------

  function body(entries) {
    return {
      stage: state.stage,
      studyMode: state.studyMode,
      examId: state.examId,
      subjectName: state.subjectName,
      items: entries.map(
        ({ slotId, date, time, end, unitKey, activity, resumeMinutes, lecture }) => ({
          slotId,
          date,
          time,
          end,
          unitKey,
          activity,
          resumeMinutes,
          lecture: tracked.value && lecture,
        }),
      ),
    }
  }

  /**
   * 고친 값 반영
   * 1. 정보처리기사는 서버에서 다시 계산한 뒤 한 번에 교체, 실패하면 이전 상태 유지
   * 2. 다른 시험은 날짜와 시각만 화면에서 반영
   * 3. 내용이 바뀌면 완료 요청 번호도 새로 만듦
   */
  async function change(entries, removed = null) {
    if (busy.value) return false
    busy.value = true
    try {
      let items = []
      if (tracked.value && entries.length) items = await recalculateCurriculum(body(entries))
      else {
        items = entries.map((entry) => ({
          ...state.original.find(({ slotId }) => slotId === entry.slotId),
          date: entry.date,
          time: entry.time,
          end: entry.end,
          minutes: planMinutes(entry.time, entry.end),
        }))
      }
      Object.assign(state, { entries, items, removed, requestId: crypto.randomUUID() })
      return true
    } finally {
      busy.value = false
    }
  }

  const update = (entry) =>
    change(state.entries.map((item) => (item.slotId === entry.slotId ? entry : item)))

  const remove = (slotId) =>
    change(
      state.entries.filter((entry) => entry.slotId !== slotId),
      state.entries.find((entry) => entry.slotId === slotId),
    )

  const undoRemove = () => change([...state.entries, state.removed])

  const originalEntry = (slotId) => entryOf(state.original.find((item) => item.slotId === slotId))

  const reset = (slotId) => update(originalEntry(slotId))

  function resetAll() {
    if (busy.value) return
    Object.assign(state, {
      entries: state.original.map(entryOf),
      items: state.original,
      removed: null,
      requestId: crypto.randomUUID(),
    })
  }

  // ------------------------------------------------------------
  // 4. 완료
  // ------------------------------------------------------------

  /** 1. 모든 계획을 한 요청으로 저장, 겹침 오류면 기존 일정을 다시 불러와 표시 */
  async function save() {
    if (busy.value) return 0
    busy.value = true
    try {
      const draft = body(state.entries)
      const views = new Map(plans.value.map((plan) => [plan.slotId, plan]))
      const { count } = await saveCurriculum({
        ...draft,
        requestId: state.requestId,
        items: draft.items.map((item) => {
          const { title, focus, todo, check, detail, subjectInfo } = views.get(item.slotId)
          return {
            ...item,
            title,
            colorKey: subjectInfo.color,
            ...(tracked.value ? { focus, todo, check, detail } : {}),
          }
        }),
      })
      context = null
      clearDraft()
      return count
    } catch (cause) {
      if (errorCode(cause) === 'PLAN_OVERLAP') await refreshExisting()
      throw cause
    } finally {
      busy.value = false
    }
  }

  return reactive({
    state,
    tracked,
    dates,
    plans,
    existing,
    existingFailed,
    conflicted,
    edited,
    busy,
    piecesOn,
    open,
    restore,
    keep,
    close,
    update,
    remove,
    undoRemove,
    originalEntry,
    reset,
    resetAll,
    save,
  })
}
