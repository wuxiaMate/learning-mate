import { computed, reactive, ref } from 'vue'
import { defineStore } from 'pinia'
import { errorCode, errorMessage } from '@/api/errors'
import { getActiveFocusSession, getAutoEndedFocusSession } from '@/api/sessions'
import { canLift } from '@/lib/phoneLift'
import { useAuthStore } from './auth'
import { useJournalStore } from './journal'
import { useTrainingStore } from './training'

/**
 * 연무장 화면 상태: 패널, 하단 탐색, 수련 현황판,
 * 그리고 통계·수련록이 다시 열려도 이어지는 보기 상태를 담아요.
 */

// 두루마리로 여는 화면과 제목
export const PANEL_TITLES = {
  training: '수련 선택',
  journal: '기록',
  stats: '순공 통계',
  recovery: '진행 중인 수련 복구',
  'recovery-other-device': '진행 중인 수련',
  'recovery-awaiting-end': '서버에 남아 있는 수련',
  'recovery-auto-ended': '자동 종료된 수련 결과',
  'recovery-other-ended': '다른 기기 수련 결과',
  prepare: '폐관 수련',
  breathing: '운기 조식',
  records: '수련록',
  'record-detail': '수련 상세',
  together: '문파',
  'together-create': '방 만들기',
  'together-join': '입장 준비',
  'together-room': '합동 수련방',
  'together-notice': '방 소개와 공지',
  'together-ranking': '방 순위',
  ranking: '화산파 랭킹',
  settings: '설정',
  end: '출관할까요?',
  'record-edit': '수련 기록 정리',
  taxonomy: '과목 관리',
  'taxonomy-edit': '과목 추가',
  exams: '시험 일정',
  'exam-edit': '시험 추가',
  growth: '무인 성장',
  quests: '퀘스트',
  story: '영웅담',
  'story-episode': '영웅담',
  'study-agent': '학습 도우미',
  'study-plan-edit': '새 계획 만들기',
  'study-note': '비법 노트',
  'study-materials': '학습 자료',
  'material-files': '모아 둔 자료',
  'material-exam': '학습 자료',
  'material-index': '목차',
}

// 시안 화면 예시(v0.4)로 여는 경로와 그 안의 장면들
export const REFERENCE_ROUTES = {
  'camera-state': ['14', '15', '18', '19', '20', '21', '22'],
  'record-history': ['23', '24', '25', '27'],
  'together-reference': ['32', '33'],
  'recovery-example': ['04'],
}

// 하위 화면이 속한 시작 메뉴
const OWNERS = {
  records: 'journal',
  stats: 'journal',
  'record-history': 'journal',
  'record-edit': 'journal',
  'record-detail': 'journal',
  taxonomy: 'settings',
  'taxonomy-edit': 'settings',
  exams: 'study-agent',
  'exam-edit': 'study-agent',
  'story-episode': 'story',
  'together-create': 'together',
  'together-join': 'together',
  'together-room': 'together',
  'together-notice': 'together',
  'together-ranking': 'together',
  'together-reference': 'together',
  'study-plan-edit': 'study-agent',
  'study-note': 'study-agent',
  'material-exam': 'study-agent',
  'material-index': 'study-agent',
  'material-files': 'study-materials',
}

export function isReferencePanel(name) {
  return Boolean(REFERENCE_ROUTES[name])
}

export const useYardStore = defineStore('yard', () => {
  const panel = reactive({ open: false, name: '', options: {}, key: 0 })
  const navCurrent = ref('')
  const boardIndex = ref(0)
  const stats = reactive({
    period: 'week',
    date: undefined,
    range: undefined,
    rangeMonth: undefined,
    selectedDay: undefined,
  })
  const recordView = ref(null)
  const trainingLookup = ref(false)
  const recoveryError = ref('')
  const setupNotice = ref('')
  const autoEndedSession = ref(null)
  let lookupGeneration = 0

  function isKnown(name) {
    return Boolean(PANEL_TITLES[name] || REFERENCE_ROUTES[name])
  }

  /**
   * 두루마리에서 요청한 화면 열기
   * 1. 진행 중 수련이 있고 새 수련을 요청하면 복구 화면으로 전환
   * 2. 등록된 화면일 때 수련록 보기 상태와 화면별 옵션 설정
   * 3. 편집 과목·시험을 화면에 전달하고 탐색 위치 갱신
   */
  function openPanel(name, options = {}) {
    if (name === 'prepare' || name === 'breathing') {
      if (useAuthStore().user?.id) return checkTraining(name, options)
      if (useTrainingStore().session) return showPanel('recovery')
    }
    return showPanel(name, options)
  }

  async function checkTraining(requested, options = {}, resume) {
    const auth = useAuthStore()
    const owner = auth.user?.id
    if (!owner) return false

    const training = useTrainingStore()
    if (training.session?.pendingEndAt) {
      showPanel('end')
      return true
    }
    const generation = ++lookupGeneration
    const { key, open } = panel
    const isCurrent = () =>
      generation === lookupGeneration &&
      owner === auth.user?.id &&
      key === panel.key &&
      open === panel.open
    trainingLookup.value = true
    recoveryError.value = ''
    try {
      const remote = await getActiveFocusSession()
      if (!isCurrent()) return false
      if (remote) {
        if (training.wasFinishedLocally(remote.id)) {
          showPanel('recovery-awaiting-end', { key: remote.id })
          return true
        }
        training.restoreActive(remote)
        if (resume?.id === remote.id) {
          if (import.meta.env.DEV && resume.skipCamera) return resumeSession(undefined, true)
          const camera = resume.takeCamera()
          return camera ? resumeSession(camera) : false
        }
        showPanel('recovery')
        return true
      }

      const staleId = training.session?.sessionId
      if (staleId) {
        try {
          const outcome = await getAutoEndedFocusSession(staleId)
          if (!isCurrent()) return false
          autoEndedSession.value = outcome
          training.finish({ ...outcome, status: outcome.status ?? 'ENDED' })
          showPanel('recovery-auto-ended')
          return true
        } catch (cause) {
          if (!isCurrent()) return false
          if (cause.response?.status !== 404) throw cause
          training.discardRecovery()
          if (panel.name === 'recovery') closePanel()
        }
      }
      if (training.session) {
        showPanel('recovery')
        return true
      }
      if (requested) showPanel(requested, options)
      return false
    } catch (cause) {
      if (!isCurrent()) return false
      if (errorCode(cause) === 'SESSION_ON_OTHER_DEVICE') {
        if (training.session?.sessionId) training.discardRecovery()
        showPanel('recovery-other-device', { key: cause.response?.data?.error?.details?.sessionId })
        return true
      }
      recoveryError.value = errorMessage(
        cause,
        '진행 중인 수련을 확인하지 못했어요. 다시 시도해 주세요.',
      )
      return false
    } finally {
      if (generation === lookupGeneration) trainingLookup.value = false
    }
  }

  function cancelTrainingLookup() {
    lookupGeneration += 1
    trainingLookup.value = false
    recoveryError.value = ''
    autoEndedSession.value = null
  }

  // 완료된 동작이나 입장 준비로 되돌아가지 않도록 탐색 가능한 부모만 보관한다.
  const trail = ref([])
  const canGoBack = computed(() => trail.value.length > 0)
  const children = {
    training: ['prepare', 'breathing'],
    journal: ['records', 'stats'],
    settings: ['taxonomy'],
    taxonomy: ['taxonomy-edit'],
    exams: ['exam-edit'],
    'study-agent': ['material-exam', 'study-plan-edit', 'exams'],
    'study-note': ['material-exam'],
    'material-index': ['study-note'],
    'material-exam': ['material-index'],
    'study-materials': ['material-files'],
    records: ['record-detail', 'record-edit'],
    growth: ['story'],
    story: ['story-episode'],
    together: ['together-create', 'together-join', 'together-room'],
    'together-room': ['together-notice', 'together-ranking', 'together-join', 'training'],
  }

  function backPanel() {
    const previous = trail.value.at(-1)
    if (!previous) return closePanel()
    showPanel(previous.name, previous.options)
  }

  function showPanel(name, options = {}) {
    const journal = useJournalStore()
    if (!isKnown(name)) return
    const index = trail.value.findIndex((item) => item.name === name)
    if (!panel.open) trail.value = []
    else if (index >= 0) {
      const [parent] = trail.value.splice(index)
      if (parent.view) recordView.value = parent.view
      if (name === 'records') options = { ...options, origin: name }
    } else if (children[panel.name]?.includes(name)) {
      trail.value.push({ name: panel.name, options: panel.options, view: recordView.value })
    } else if (
      name !== panel.name &&
      !(name === 'together-join' && panel.name === 'together-create') &&
      // 새 계획을 만든 뒤에는 입력 화면이 아니라 계획 목록으로 돌아간다.
      !(name === 'study-note' && panel.name === 'study-plan-edit')
    ) {
      trail.value = []
    }
    const { key, record, origin, subject, exam, date } = options
    if (name === 'records' && (!recordView.value || origin !== name)) {
      recordView.value = {
        date: date ?? journal.focusToday(),
        open: Boolean(date),
        expanded: undefined,
      }
    }
    panel.name = name
    panel.options = {
      key,
      record,
      origin,
      ...(subject === undefined ? {} : { subject }),
      ...(exam === undefined ? {} : { exam }),
    }
    panel.key += 1
    panel.open = true
    navCurrent.value = OWNERS[name] ?? name
  }

  function closePanel() {
    if (panel.name === 'end' && useTrainingStore().ending) return
    trail.value = []
    panel.open = false
  }

  /** 준비를 마치면 수련 풍경을 띄우고 두루마리와 탐색을 접어요. */
  function startSession(options, camera, phoneAngle) {
    const training = useTrainingStore()
    training.start(options)
    training.attachCamera(camera, phoneAngle)
    closePanel()
  }

  /** 출관(마치기)하고 실제 순공·보상·이벤트를 담은 수련 상세를 바로 열어요. */
  function finishSession() {
    const training = useTrainingStore()
    if (!training.session) return
    if (!training.session.sessionId) {
      training.finish()
      openPanel('record-detail', { origin: 'session-finish' })
      return
    }
    if (training.ending) return
    if (panel.name !== 'end' || !panel.open) showPanel('end')
    return training.finishOnServer().then((result) => {
      if (result) openPanel('record-detail', { origin: 'session-finish' })
    })
  }

  /**
   * 하던 수련으로 돌아가요. 이미 목표를 채웠다면 출관해요.
   * @returns {boolean} 수련 풍경으로 돌아갔는지
   */
  function resumeSession(camera, skipCamera = false) {
    const training = useTrainingStore()
    const current = training.session
    if (!current) return false
    if (camera) {
      training.attachCamera(camera)
      current.mode = 'camera-connected'
    } else if (import.meta.env.DEV && skipCamera) {
      current.mode = 'dev-no-camera'
    }
    closePanel()
    training.sceneActive = true
    if (camera && canLift()) training.openCameraSetup()
    else if (current.started === null) training.togglePause()
    return true
  }

  function reset() {
    trail.value = []
    panel.open = false
    panel.name = ''
    navCurrent.value = ''
    boardIndex.value = 0
    Object.assign(stats, {
      period: 'week',
      date: undefined,
      range: undefined,
      rangeMonth: undefined,
      selectedDay: undefined,
    })
    recordView.value = null
  }

  return {
    panel,
    navCurrent,
    boardIndex,
    stats,
    recordView,
    openPanel,
    canGoBack,
    backPanel,
    checkTraining,
    cancelTrainingLookup,
    trainingLookup,
    recoveryError,
    setupNotice,
    autoEndedSession,
    closePanel,
    startSession,
    finishSession,
    resumeSession,
    reset,
  }
})
