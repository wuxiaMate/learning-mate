import { beforeEach, describe, expect, it } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import { resolveEnvironment, validMinutes } from '../setup'
import { hasTimeline, recordEvents } from '../records'
import { invitationCode, useRoomsStore } from '@/stores/rooms'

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

describe('문파 초대', () => {
  beforeEach(() => setActivePinia(createPinia()))

  it('초대 코드와 링크에서 코드를 꺼내요', () => {
    expect(invitationCode('HWZ-24X')).toBe('HWZ24X')
    expect(invitationCode(' hwz24x ')).toBe('HWZ24X')
    expect(invitationCode('https://learningmate.example/join/HWZ-24X')).toBe('HWZ24X')
    expect(invitationCode('/join/lib-52m/')).toBe('LIB52M')
    expect(invitationCode('HWZ-24')).toBe('')
    expect(invitationCode('')).toBe('')
  })

  it('없는 코드와 만료된 코드를 알려 줘요', () => {
    const rooms = useRoomsStore()
    expect(rooms.findInvitation('ZZZ-999', '2026-12-02')).toEqual({
      error: '초대 코드나 링크를 다시 확인해 주세요.',
    })
    expect(rooms.findInvitation('HWZ-24X', '2026-12-02').room.name).toBe('정규화 합숙')

    const room = rooms.createRoom(
      { name: '새 방', visibility: 'public', capacity: '4' },
      '2026-12-01',
    )
    expect(room).toMatchObject({
      name: '새 방',
      count: 1,
      capacity: 4,
      status: '대기 중',
      owned: true,
    })
    expect(room.code).toMatch(/^[0-9A-F]{3}-[0-9A-F]{3}$/)
    expect(rooms.findInvitation(room.code, '2026-12-02')).toEqual({
      error: '초대 코드가 만료됐어요.',
    })

    const before = room.code
    rooms.reissue(room, '2026-12-02')
    expect(room.code).not.toBe(before)
    expect(rooms.findInvitation(room.code, '2026-12-02').room.id).toBe(room.id)
  })

  it('입장하면 공유 상태를 기억하고, 목록으로 돌아가면 비워요', () => {
    const rooms = useRoomsStore()
    rooms.enter(rooms.getRoom('library'), true)
    expect(rooms.joinedRoom).toBe('library')
    expect(rooms.sharing).toBe(true)
    rooms.leave()
    expect(rooms.joinedRoom).toBeNull()
    expect(rooms.sharing).toBe(false)
  })
})
