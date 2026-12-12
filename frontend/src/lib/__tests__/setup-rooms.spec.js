import { beforeEach, describe, expect, it } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import { resolveEnvironment, validMinutes } from '../setup'
import { hasTimeline, recordEvents } from '../records'
import { sideReferences } from '../references'
import { useRoomsStore } from '@/stores/rooms'

describe('수련 환경 기본값', () => {
  it('처음에는 폐관 동굴과 매화 처마, 빗소리 35%로 시작해요', () => {
    expect(resolveEnvironment({}, 'prepare')).toEqual({
      place: 'cave',
      sound: '빗소리',
      volume: 35,
      skyTime: 'cycle',
      incense: true,
    })
    expect(resolveEnvironment({}, 'breathing').place).toBe('plum')
  })

  it('지난번 선택을 이어 쓰고, 다른 수련의 장소면 기본 장소로 바꿔요', () => {
    const settings = {
      trainingSetup: { breathing: { environment: { place: 'yard', sound: '바람 소리' } } },
    }
    expect(resolveEnvironment(settings, 'breathing')).toMatchObject({
      place: 'yard',
      sound: '바람 소리',
    })
    expect(resolveEnvironment({}, 'breathing', { place: 'cave' }).place).toBe('pavilion')
    expect(resolveEnvironment({}, 'prepare', { place: 'plum' }).place).toBe('cave')
  })

  it('집중 시간은 1~180분 정수만 받아요', () => {
    expect(validMinutes('50')).toBe(50)
    expect(validMinutes(0)).toBeNull()
    expect(validMinutes(181)).toBeNull()
    expect(validMinutes(12.5)).toBeNull()
    expect(validMinutes(undefined)).toBeNull()
  })
})

describe('수련 구간', () => {
  it('시각과 이름이 있는 이벤트만 쓰고, 목표 달성 전까지의 구간을 봐요', () => {
    const events = recordEvents({
      events: [
        { label: '수련 시작', time: 0 },
        { label: 3, time: 5 },
        { label: '수동 일시정지', time: 1000 },
      ],
    })
    expect(events).toHaveLength(2)
    expect(hasTimeline(events)).toBe(true)
    expect(
      hasTimeline([
        { label: '목표 달성', time: 0 },
        { label: '출관', time: 10 },
      ]),
    ).toBe(false)
    expect(hasTimeline([])).toBe(false)
  })
})

describe('문파 합동 수련방', () => {
  beforeEach(() => setActivePinia(createPinia()))

  it('비밀번호·정원·닉네임 중복을 확인하고 입장해요', () => {
    const rooms = useRoomsStore()
    const civil = rooms.getRoom('civil')
    expect(civil.members).toHaveLength(17)
    expect(rooms.joinError(civil, { password: '1111', nickname: '청연' })).toBe(
      '비밀번호가 맞지 않아요.',
    )
    expect(rooms.joinError(civil, { password: '0412', nickname: '청풍' })).toBe(
      '이 방에 같은 닉네임이 있어요. 다른 닉네임을 써 주세요.',
    )
    expect(rooms.joinError(civil, { password: '0412', nickname: '청연_일행' })).toBe('')

    rooms.enter(civil, { nickname: '청연_일행', status: '', display: 'pet', look: 'gold' })
    expect(rooms.joinedRoom).toBe('civil')
    expect(rooms.myProfile(civil)).toMatchObject({ nickname: '청연_일행', state: 'studying' })
    expect(rooms.memberCount(civil)).toBe(18)
    rooms.leave()
    expect(rooms.joinedRoom).toBeNull()
    expect(rooms.myProfile(civil).state).toBe('offline')
  })

  it('합동방 참조 화면에서 초대 링크 대신 방 목록을 안내해요', () => {
    const reference = sideReferences[32].markup
    expect(reference).not.toMatch(/초대 복사|초대 링크/)
    expect(reference).toContain('수련방 목록에서 입장')
  })

  it('계정 탈퇴 시 이전 계정의 접속과 방 캐시를 지워요', () => {
    const rooms = useRoomsStore()
    const civil = rooms.getRoom('civil')
    const id = '70f71952-b391-4b38-847b-e80116832f14'
    rooms.rememberDirectoryRoom({ id, member: true, category: 'CODING', goalMinutes: 120 })
    rooms.enter(civil, { nickname: '청연_일행', status: '', display: 'pet', look: 'gold' })
    rooms.clearWithdrawnAccount()
    expect(rooms.joinedRoom).toBeNull()
    expect(rooms.getRoom(id)).toBeUndefined()
    expect(rooms.myProfile(rooms.getRoom('civil'))).toBeNull()
    expect(rooms.me.nickname).toBe('')
  })

  it('서버에서 만들어진 방의 정원과 방장 여부를 입장 준비에 넘겨요', () => {
    const rooms = useRoomsStore()
    const room = rooms.rememberDirectoryRoom(
      {
        id: 'f3ca8311-e0a0-4f37-8e61-3b5a1f083710',
        name: '새 방',
        category: 'LANGUAGE',
        goalMinutes: 180,
        capacity: 2,
        passwordProtected: true,
        memberCount: 1,
      },
      { owned: true },
    )
    expect(room).toMatchObject({ owned: true, category: '어학', goalHours: 3, capacity: 2 })
    expect(rooms.memberCount(room)).toBe(1)
    expect(room).not.toHaveProperty('code')
    expect(room).not.toHaveProperty('password')
  })
})
