import { ref } from 'vue'

/**
 * 영상 대신 움직이는 그림(WebP)을 써야 하는지. 한 번 막히면 모든 배경과 캐릭터가 함께 바꾼다.
 * - Safari와 아이폰의 모든 브라우저: 투명 영상을 그리지 못하고 저전력 모드에서 자동 재생을 막아 처음부터 그림 사용
 * - 그 밖의 브라우저: 영상을 쓰다가 재생이 막히면 그림으로 교체
 */
export const filmBlocked = ref('GestureEvent' in window)

/** 영상 재생. 화면에서 빠지거나 멈춰서 취소된 경우가 아니면 막힌 것으로 기록한다. */
export async function playFilm(video) {
  try {
    await video.play()
    return true
  } catch (cause) {
    if (cause.name !== 'AbortError') filmBlocked.value = true
    return false
  }
}

const ANIMATION_FRAME = 0x414e4d46 // 'ANMF'

/**
 * 움직이는 WebP의 전체 재생 시간(ms)
 * 1. 파일 머리말(12바이트) 뒤의 조각을 차례대로 확인
 * 2. 장면 조각에 적힌 표시 시간을 모두 더함
 */
function pictureDuration(buffer) {
  const view = new DataView(buffer)
  let duration = 0
  let offset = 12
  while (offset + 8 <= view.byteLength) {
    const size = view.getUint32(offset + 4, true)
    if (view.getUint32(offset) === ANIMATION_FRAME) {
      duration += view.getUint32(offset + 20, true) & 0xffffff
    }
    offset += 8 + size + (size % 2)
  }
  return duration
}

export async function loadPicture(url) {
  const response = await fetch(url)
  if (!response.ok) throw new Error(`그림을 불러오지 못했습니다: ${response.status}`)
  const blob = await response.blob()
  return { blob, duration: pictureDuration(await blob.arrayBuffer()) }
}

/** 같은 주소의 그림은 재생 위치를 이어 가므로, 매번 새 주소를 만들어 첫 장면부터 보여 준다. */
export async function restartPicture(image, { blob }) {
  const url = URL.createObjectURL(blob)
  try {
    await new Promise((resolve, reject) => {
      image.onload = resolve
      image.onerror = reject
      image.src = url
    })
  } finally {
    URL.revokeObjectURL(url)
  }
}
