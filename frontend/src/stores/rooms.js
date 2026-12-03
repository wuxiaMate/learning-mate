import { reactive, ref } from 'vue'
import { defineStore } from 'pinia'

/**
 * 문파 합동 수련방 (시안 training-rooms.js)
 * - 방 API가 생기기 전까지 예시 방 목록을 메모리에서만 다뤄요.
 */
export const INVITE_BASE = 'https://learningmate.example/join/'

function starterRooms() {
  return [
    {
      id: 'algorithm',
      name: '알고리즘 수련방',
      count: 2,
      capacity: 5,
      status: '수련 중',
      code: 'ALD-24X',
    },
    { id: 'library', name: '화산 서재', count: 1, capacity: 4, status: '대기 중', code: 'LIB-52M' },
    {
      id: 'database',
      name: '정규화 합숙',
      count: 3,
      capacity: 6,
      status: '초대 필요',
      code: 'HWZ-24X',
      private: true,
    },
  ]
}

/** 초대 코드(HWZ-24X, hwz24x)나 초대 링크에서 코드만 꺼내요. 형식이 맞지 않으면 빈 문자열이에요. */
export function invitationCode(value) {
  const text = String(value ?? '').trim()
  try {
    const path = text.includes('/') ? new URL(text, 'https://learningmate.example').pathname : text
    const code = path.split('/').filter(Boolean).at(-1)?.toUpperCase() ?? ''
    return /^[A-Z0-9]{3}-?[A-Z0-9]{3}$/.test(code) ? code.replace('-', '') : ''
  } catch {
    return ''
  }
}

export const useRoomsStore = defineStore('rooms', () => {
  const rooms = reactive(starterRooms())
  const joinedRoom = ref(null)
  const sharing = ref(false)

  function newCode() {
    let code
    do {
      const value = crypto.randomUUID().slice(0, 6).toUpperCase()
      code = value.slice(0, 3) + '-' + value.slice(3)
    } while (rooms.some((room) => room.code === code))
    return code
  }

  function getRoom(id) {
    return rooms.find((room) => room.id === id)
  }

  /** 방 목록으로 돌아오면 입장 상태를 비워요. */
  function leave() {
    joinedRoom.value = null
    sharing.value = false
  }

  /**
   * 초대 코드나 링크로 방을 찾아요.
   * @returns {{ room } | { error: string }}
   */
  function findInvitation(value, today) {
    const code = invitationCode(value)
    const room = rooms.find((item) => item.code.replace('-', '') === code)
    if (!room) return { error: '초대 코드나 링크를 다시 확인해 주세요.' }
    if (room.issuedOn && room.issuedOn !== today) return { error: '초대 코드가 만료됐어요.' }
    return { room }
  }

  function createRoom({ name, visibility, capacity }, today) {
    const inviteOnly = visibility === 'private'
    const room = {
      id: crypto.randomUUID(),
      name,
      count: 1,
      capacity: Number(capacity),
      private: inviteOnly,
      status: inviteOnly ? '초대 필요' : '대기 중',
      code: newCode(),
      issuedOn: today,
      owned: true,
    }
    rooms.push(room)
    return getRoom(room.id)
  }

  function reissue(room, today) {
    room.code = newCode()
    room.issuedOn = today
  }

  function enter(room, share) {
    joinedRoom.value = room.id
    sharing.value = share
  }

  return { rooms, joinedRoom, sharing, getRoom, leave, findInvitation, createRoom, reissue, enter }
})
