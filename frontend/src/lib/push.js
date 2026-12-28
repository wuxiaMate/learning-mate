// 일정 알림: 이 기기의 권한 요청, 푸시 주소 등록과 해제
import { deletePushSubscription, getPushKey, savePushSubscription } from '@/api/push'

const STORAGE_KEY = 'event-alarm:'
const SYNC_ATTEMPTS = 3
const SYNC_DELAY = 10_000

const supported = () =>
  'serviceWorker' in navigator && 'PushManager' in window && 'Notification' in window

/** 1. 아이폰·아이패드의 브라우저 탭인지 확인 (홈 화면에 추가한 앱에서만 푸시를 쓸 수 있음) */
function needsInstall() {
  const apple =
    /iPhone|iPad|iPod/.test(navigator.userAgent) ||
    (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1)
  return apple && !matchMedia('(display-mode: standalone)').matches && !navigator.standalone
}

/** 1. 이 기기에서 고른 값 반환: on, off, 아직 고르지 않았으면 null */
export function alarmChoice(userId) {
  try {
    return localStorage.getItem(STORAGE_KEY + userId)
  } catch {
    return null
  }
}

export function chooseAlarm(userId, choice) {
  try {
    localStorage.setItem(STORAGE_KEY + userId, choice)
  } catch {
    return
  }
}

/**
 * 이 기기의 알림 상태
 * 1. install: 홈 화면에 추가해야 함, unsupported: 쓸 수 없는 브라우저
 * 2. denied: 브라우저 설정에서 차단됨
 * 3. on: 허용하고 켬, off: 꺼짐
 */
export function alarmStatus(userId) {
  if (needsInstall()) return 'install'
  if (!supported()) return 'unsupported'
  if (Notification.permission === 'denied') return 'denied'
  return Notification.permission === 'granted' && alarmChoice(userId) === 'on' ? 'on' : 'off'
}

function keyBytes(value) {
  const text = atob(value.replaceAll('-', '+').replaceAll('_', '/'))
  return Uint8Array.from(text, (character) => character.charCodeAt(0))
}

/**
 * 푸시 주소를 만들어 서버에 등록
 * 1. 서버 키가 없으면 오류
 * 2. 다른 서버 키로 만든 주소는 버리고 새로 발급
 */
async function subscribe() {
  const key = await getPushKey()
  if (!key) throw new Error('PUSH_NOT_CONFIGURED')
  await navigator.serviceWorker.register(import.meta.env.BASE_URL + 'sw.js')
  const { pushManager } = await navigator.serviceWorker.ready
  const applicationServerKey = keyBytes(key)
  let current = await pushManager.getSubscription()
  const used = new Uint8Array(current?.options.applicationServerKey ?? [])
  if (current && used.join() !== applicationServerKey.join()) {
    await current.unsubscribe()
    current = null
  }
  current ??= await pushManager.subscribe({ userVisibleOnly: true, applicationServerKey })
  const { endpoint, keys } = current.toJSON()
  await savePushSubscription({ endpoint, p256dh: keys.p256dh, auth: keys.auth })
}

/**
 * 알림 켜기
 * 1. 버튼을 누른 직후에 권한부터 요청 (사파리는 다른 작업 뒤의 요청을 막음)
 * 2. 허용하면 기기를 등록하고 선택 저장
 * 3. 허용 여부 반환
 */
export async function enableAlarm(userId) {
  if ((await Notification.requestPermission()) !== 'granted') return false
  await subscribe()
  chooseAlarm(userId, 'on')
  return true
}

/** 1. 서버 등록을 지우고 푸시 주소 폐기, 다시 로그인하면 켤 수 있게 선택은 바꾸지 않음 */
export async function releaseAlarm() {
  if (!supported()) return
  const registration = await navigator.serviceWorker.getRegistration()
  const current = await registration?.pushManager.getSubscription()
  if (!current) return
  await deletePushSubscription(current.endpoint)
  await current.unsubscribe()
}

export async function disableAlarm(userId) {
  await releaseAlarm()
  chooseAlarm(userId, 'off')
}

/**
 * 이미 켠 기기를 로그인할 때 다시 등록
 * 1. 켜 둔 기기가 아니면 아무것도 하지 않음
 * 2. 실패하면 10초 간격으로 두 번 더 시도, 화면을 떠났으면 중단
 */
export async function syncAlarm(userId, isActive) {
  for (let attempt = 0; attempt < SYNC_ATTEMPTS; attempt += 1) {
    if (!isActive() || alarmStatus(userId) !== 'on') return
    try {
      return await subscribe()
    } catch {
      await new Promise((resolve) => window.setTimeout(resolve, SYNC_DELAY))
    }
  }
}
