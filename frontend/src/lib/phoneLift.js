const SMOOTH_MS = 400
const SAMPLE_MS = 100
const GAP_MS = 1000
const REST_MS = 2000
const REST_DEGREES = 1
const CALM_DEGREES = 2.5
const SETTLE_MS = 1000
const SETTLE_DEGREES = 1.5
const WOBBLE_MS = 2000
const WOBBLE_DEGREES = 5
const LIFT_DEGREES = 15
const RETURN_DEGREES = 10
const HOLD_MS = 3000

/** 두 중력 방향 사이의 각도(도) */
function angleBetween(a, b) {
  const cosine =
    (a[0] * b[0] + a[1] * b[1] + a[2] * b[2]) / (Math.hypot(...a) * Math.hypot(...b) || 1)
  return (Math.acos(Math.min(1, Math.max(-1, cosine))) * 180) / Math.PI
}

/**
 * 센서 값을 고르게 하고 가만히 있는지 확인
 * 1. 짧은 충격과 진동은 0.4초 평균으로 걸러 냄
 * 2. 1초 넘게 값이 끊기면 모아 둔 값을 지우고 다시 확인
 */
function createSteadySensor() {
  let gravity = null
  let last = 0
  let samples = []

  function add(value, now) {
    if (now - last > GAP_MS) clear()
    const weight = gravity ? 1 - Math.exp(-(now - last) / SMOOTH_MS) : 1
    gravity = value.map((axis, index) => {
      const before = gravity?.[index] ?? axis
      return before + (axis - before) * weight
    })
    last = now
    if (!samples.length || now - samples.at(-1).time >= SAMPLE_MS) {
      samples.push({ time: now, gravity })
      while (samples.length > 1 && now - samples[1].time >= REST_MS) samples.shift()
    }
    return gravity
  }

  /** 최근 duration 동안 지금 방향과 가장 많이 벌어진 각도, 그만큼 모이지 않았으면 null */
  function spread(duration) {
    if (!samples.length || last - samples[0].time < duration) return null
    const recent = samples.filter((sample) => last - sample.time <= duration)
    return Math.max(...recent.map((sample) => angleBetween(sample.gravity, gravity)))
  }

  function still(duration, limit = REST_DEGREES) {
    const degrees = spread(duration)
    return degrees !== null && degrees <= limit
  }

  function clear() {
    gravity = null
    samples = []
  }

  /** 지난 흔들림을 잊고 지금부터 다시 모으기 */
  function forget() {
    samples = samples.slice(-1)
  }

  return { add, spread, still, forget }
}

/**
 * 맞춰 둔 거치 각도에서 벗어났는지 판정
 * 1. 기준 각도에서 15도 넘게 기울거나 2초 사이 5도 넘게 흔들리면 든 것으로 보기 시작
 * 2. 3초 이어지면 lifted. 그전에 기준 각도로 돌아와 1초 동안 가만히 있으면 취소
 * 3. lifted가 된 뒤에는 기준 각도로 돌아와 2초 동안 크게 흔들리지 않아야 해제. 다른 각도로 가만히 들고 있으면 유지
 * 4. 기준 각도가 없으면 판정하지 않음
 * @param {number[] | null} reference 카메라 거치 화면에서 맞춘 각도(중력 방향)
 */
export function createLiftJudge(reference = null) {
  const sensor = createSteadySensor()
  let movedAt = null
  let lifted = false

  /** 든 상태를 풀고 지금부터 다시 판정. angle을 주면 기준 각도도 변경 */
  function restart(angle = reference) {
    reference = angle
    movedAt = null
    lifted = false
    sensor.forget()
  }

  /** @returns {{ lifted: boolean, remaining: number | null }} remaining은 멈추기까지 남은 초, 들지 않았거나 이미 멈췄으면 null */
  function update(value, now) {
    const gravity = sensor.add(value, now)
    if (!reference) return { lifted: false, remaining: null }
    const turned = angleBetween(gravity, reference)
    const near = turned <= RETURN_DEGREES
    if (lifted) {
      if (near && sensor.still(REST_MS, CALM_DEGREES)) restart()
    } else if (movedAt === null) {
      if (turned > LIFT_DEGREES || sensor.spread(WOBBLE_MS) > WOBBLE_DEGREES) movedAt = now
    } else if (near && sensor.still(SETTLE_MS, SETTLE_DEGREES)) {
      restart()
    }
    if (movedAt !== null && now - movedAt >= HOLD_MS) lifted = true
    const waiting = movedAt !== null && !lifted
    return { lifted, remaining: waiting ? (HOLD_MS - (now - movedAt)) / 1000 : null }
  }

  return { update, restart }
}

/**
 * 움직임 센서 사용 허락 요청
 * 1. 아이폰·아이패드는 버튼을 누른 직후에만 물을 수 있어, 클릭 처리의 첫 줄에서 호출
 * 2. 허락이 필요 없는 기기는 아무것도 하지 않음
 * 3. 거절하거나 실패해도 수련은 그대로 진행하고 폰 들기만 감지하지 않음
 */
export function requestMotionAccess() {
  const request = window.DeviceMotionEvent?.requestPermission
  if (!request) return
  request.call(window.DeviceMotionEvent).catch(() => {})
}

/** 폰이나 태블릿처럼 들 수 있는 기기인지 여부 */
export function canLift() {
  return 'DeviceMotionEvent' in window && window.matchMedia('(pointer: coarse)').matches
}

/** 움직임 센서 값 받기. 센서가 없거나 허락하지 않은 기기에서는 listener를 부르지 않음 */
function listenMotion(listener) {
  if (!canLift()) return () => {}
  function onMotion({ accelerationIncludingGravity: value }) {
    if (value?.x == null || value.y == null || value.z == null) return
    listener([value.x, value.y, value.z], performance.now())
  }
  window.addEventListener('devicemotion', onMotion)
  return () => window.removeEventListener('devicemotion', onMotion)
}

/**
 * 카메라 거치 화면에서 거치 각도 재기
 * 1. 2초 동안 가만히 있었던 마지막 각도 사용 (완료 버튼을 누를 때의 흔들림은 무시)
 * 2. 가만히 둔 적이 없거나 그 각도에서 15도 넘게 움직였으면 지금 각도 사용
 * @returns {{ current: () => number[] | null, stop: () => void }} current는 센서가 없으면 null
 */
export function watchPhoneAngle() {
  const sensor = createSteadySensor()
  let gravity = null
  let steady = null
  const stop = listenMotion((value, now) => {
    gravity = sensor.add(value, now)
    if (sensor.still(REST_MS)) steady = gravity
  })
  return {
    current: () => (steady && angleBetween(gravity, steady) <= LIFT_DEGREES ? steady : gravity),
    stop,
  }
}

/**
 * 수련 중인 폰이 맞춰 둔 각도에서 벗어났는지 감시
 * - onChange: { lifted, notice }. notice는 곧 멈출 때의 { reason, seconds, remaining }, 없으면 null
 * - 상태나 남은 초가 바뀔 때만 전달하고, 센서가 없으면 한 번도 부르지 않음
 * @returns {{ restart: (angle?: number[]) => void, stop: () => void }} restart는 든 상태를 풀고, angle을 주면 거치 각도를 바꾸는 함수
 */
export function watchPhoneLift(reference, onChange) {
  const judge = createLiftJudge(reference)
  let previous = ''
  const stop = listenMotion((value, now) => {
    const { lifted, remaining } = judge.update(value, now)
    const key = `${lifted}/${Math.ceil(remaining ?? 0)}`
    if (key === previous) return
    previous = key
    const notice =
      remaining === null ? null : { reason: 'PHONE_USE', seconds: HOLD_MS / 1000, remaining }
    onChange({ lifted, notice })
  })
  return {
    restart(angle) {
      judge.restart(angle)
      previous = ''
    },
    stop,
  }
}
