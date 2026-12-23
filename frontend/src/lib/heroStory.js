import { shiftDate } from '@/lib/dates'

/**
 * 영웅담 (세로 스크롤 웹툰)
 * - 원고는 폭 800px 그림을 3200px 높이로 잘라 assets/images/story/epNN에 01.webp부터 순서대로 저장
 * - requiredPower: 화를 여는 누적 내공. 0이면 처음부터 열림, null이면 조건 미정이라 잠김
 * - height: 자르기 전 원고 전체 높이(px). 그림이 없는 화는 생략
 */
export const STORY_TITLE = '화산의 검, 어둠을 베다'

const SLICE_WIDTH = 800
const SLICE_HEIGHT = 3200

const files = import.meta.glob('@/assets/images/story/*/*.webp', {
  eager: true,
  query: '?url',
  import: 'default',
})

export const EPISODES = [
  { no: 1, title: '쫓기는 아이', requiredPower: 0, height: 58840 },
  // TODO(해금 조건): 2화를 여는 내공이 정해지면 값 변경. 지금은 처음부터 열림
  { no: 2, title: '백진', requiredPower: 0, height: 55337 },
  { no: 3, title: '첫 호흡', requiredPower: null },
  { no: 4, title: '막히면 돌아가는 검', requiredPower: null },
  { no: 5, title: '무림맹이 닥치다', requiredPower: null },
  { no: 6, title: '멈춘 시간', requiredPower: null },
  { no: 7, title: '주머니의 규칙', requiredPower: null },
  { no: 8, title: '화산의 아침', requiredPower: null },
  { no: 9, title: '첫 설', requiredPower: null },
  { no: 10, title: '경맥의 벽', requiredPower: null },
  { no: 11, title: '돌아가는 길', requiredPower: null },
  { no: 12, title: '사형 명무', requiredPower: null },
  { no: 13, title: '사저 명운', requiredPower: null },
].map((episode) => ({ ...episode, ...episodeImages(episode) }))

/**
 * 1. 화 번호의 그림 폴더에서 썸네일과 원고 조각을 순서대로 조회
 * 2. 조각마다 크기를 함께 반환해 그림을 받기 전에도 스크롤 길이 유지
 */
function episodeImages({ no, height = 0 }) {
  const folder = Object.entries(files)
    .filter(([path]) => path.includes(`/ep${String(no).padStart(2, '0')}/`))
    .sort(([a], [b]) => a.localeCompare(b))
  return {
    thumbnail: folder.find(([path]) => path.endsWith('/thumb.webp'))?.[1],
    slices: folder
      .filter(([path]) => !path.endsWith('/thumb.webp'))
      .map(([, src], index) => ({
        src,
        width: SLICE_WIDTH,
        height: Math.min(SLICE_HEIGHT, height - index * SLICE_HEIGHT),
      })),
  }
}

export function findEpisode(no) {
  return EPISODES.find((episode) => episode.no === Number(no))
}

/**
 * 1. 원고가 있고 조건이 정해진 화만 누적 내공과 비교
 * 2. 성장 정보를 아직 받지 못했으면 잠김
 */
export function isOpen(episode, growth) {
  return Boolean(
    growth &&
    episode.slices.length &&
    episode.requiredPower !== null &&
    growth.innerPower >= episode.requiredPower,
  )
}

/**
 * 목록 오른쪽에 두 줄로 보여 줄 해금 정보
 * 1. 잠긴 화는 필요한 내공 (미정이면 ○○○)
 * 2. 처음부터 열린 화는 가입한 날. 입문 일수는 가입한 날을 1일째로 셈
 * 3. 내공으로 열린 화는 서버에 달성일이 없어 날짜 없이 표시
 */
export function unlockInfo(episode, growth) {
  if (!isOpen(episode, growth)) {
    return [`내공 ${episode.requiredPower?.toLocaleString('ko-KR') ?? '○○○'}`, '달성 시 해금']
  }
  if (episode.requiredPower > 0 || !growth.date || !growth.joinedDays) return ['해금']
  return [shiftDate(growth.date, 1 - growth.joinedDays).replaceAll('-', '.'), '해금']
}
