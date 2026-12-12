import { reactive, ref } from 'vue'
import { defineStore } from 'pinia'
import { useRoomMediaStore } from '@/stores/roomMedia'
import { ROOM_CATEGORY_LABELS } from '@/api/rooms'

/**
 * 문파 합동 수련방 (그룹 스터디)
 * - 방 이름·비밀번호(선택)·카테고리·하루 목표·최대 30명·소개·공지·닉네임 규칙
 * - 입장 시 방 안 닉네임·상태 메시지·자리 모습(카메라 또는 영물) 설정
 * - 서버 수련방과 기존 화면 예시를 구분하고 멤버별 순공 조회 시각을 보관
 */
export const ROOM_CAPACITY_MAX = 30
export const ROOM_STATUS_MAX = 30
export const ROOM_DESCRIPTION_MAX = 200
export const ROOM_NOTICE_MAX = 300

export const COMMON_NICKNAME_RULES = [
  '2~12자, 이 방 안에서만 보이는 이름',
  '욕설·비하·광고·연락처는 쓸 수 없음',
  '같은 방 멤버와 겹치는 이름은 쓸 수 없음',
]

// 영물 모습 (자리에서 카메라 대신 보이는 모습)
export const PET_LOOKS = [
  { id: 'white', name: '백호' },
  { id: 'gold', name: '금호' },
  { id: 'ink', name: '묵호' },
]

const HOUR = 3_600_000
const MINUTE = 60_000

function member(nickname, status, display, state, today, extra = {}) {
  return { nickname, status, display, state, today, look: 'white', ...extra }
}

/**
 * 예시 방 만들기
 * - 정처기 합숙방은 자리·공지·문답까지 채운 대표 예시
 * - 나머지 방은 목록용 인원·수련 중 인원만 지정
 */
function starterRooms() {
  return [
    {
      id: 'engineer',
      name: '정처기 실기 D-11 합숙',
      category: '자격증',
      goalHours: 6,
      capacity: 18,
      password: '',
      owner: '매화검수',
      description:
        '12월 13일 정보처리기사 실기 전까지 하루 6시간 순공을 함께 채우는 방이에요. 카메라가 부담되면 영물로 앉아도 괜찮아요.',
      nicknameRule: '닉네임 뒤에 목표 과목을 붙여 주세요. 예) 청연_SQL',
      members: [
        member(
          '매화검수',
          '기출 2020~2023 회독 중',
          'camera',
          'studying',
          6 * HOUR + 12 * MINUTE + 39_000,
          { owner: true },
        ),
        member(
          '검은고양이_SQL',
          'SQL 활용 끝내기',
          'pet',
          'studying',
          4 * HOUR + 50 * MINUTE + 39_000,
          { look: 'ink' },
        ),
        member('합격햄찌_보안', '보안 파트 암기', 'camera', 'away', HOUR + 54 * MINUTE + 9_000),
        member('운해_알고', '점심 먹고 올게요', 'pet', 'away', HOUR + 53 * MINUTE + 22_000, {
          look: 'gold',
        }),
        member('탈주닌자_네트', '', 'camera', 'away', HOUR + 16 * MINUTE + 3_000),
        member('라떼1호_SW', '오늘은 5시간만', 'pet', 'studying', HOUR + 14 * MINUTE + 33_000),
        member('모랑_DB', '정규화 다시 보기', 'camera', 'studying', 55 * MINUTE + 37_000),
        member('개미는오늘도_OS', '', 'camera', 'studying', 6 * MINUTE + 9_000),
        member('우아라이언_C', '', 'camera', 'offline', 0),
        member('좋은하루_자바', '', 'pet', 'offline', 0, { look: 'gold' }),
        member('돌격원숭이_파이썬', '', 'camera', 'offline', 0),
      ],
      notices: [
        {
          id: 'notice-1',
          author: '매화검수',
          at: '12.1 (화) 22:10',
          pinned: true,
          text: '12월 12일(토) 오후 2시에 2024년 3회 실기 모의고사를 같이 풀어요. 끝나고 30분 동안 서로 틀린 문제를 물어봐요.',
          replies: [
            { author: '모랑_DB', text: '참여할게요! 문제지는 어디서 받나요?' },
            { author: '매화검수', text: '당일 1시 50분에 공지 아래 답변으로 링크 올릴게요.' },
          ],
        },
        {
          id: 'notice-2',
          author: '매화검수',
          at: '11.28 (토) 09:00',
          text: '자리 비움이 30분을 넘으면 자동으로 쉬는 자리로 바뀌어요. 순공에는 들어가지 않으니 걱정 마세요.',
          replies: [],
        },
      ],
    },
    {
      id: 'toeic',
      name: '새벽 토익 900 문파',
      category: '어학',
      goalHours: 3,
      capacity: 30,
      password: '',
      owner: '새벽매화',
      description: '매일 새벽 5시 30분, LC 파트 2부터 같이 시작해요.',
      nicknameRule: '닉네임 뒤에 목표 점수를 붙여 주세요. 예) 청연_900',
      count: 24,
      studying: 9,
    },
    {
      id: 'civil',
      name: '공시 합격 기원 화산방',
      category: '공무원',
      goalHours: 8,
      capacity: 20,
      password: '0412',
      owner: '청풍',
      description: '9급 국가직 준비생 방이에요. 비밀번호는 오픈채팅 공지에 있어요.',
      nicknameRule: '닉네임 뒤에 직렬을 붙여 주세요. 예) 청연_일행',
      count: 17,
      studying: 12,
    },
    {
      id: 'ncs',
      name: 'NCS 모듈형 하루 2세트',
      category: 'NCS·취업',
      goalHours: 4,
      capacity: 12,
      password: '2580',
      owner: '취뽀검객',
      description: '공기업 상반기 대비, 하루 모듈형 2세트 풀고 인증해요.',
      nicknameRule: '',
      count: 8,
      studying: 3,
    },
    {
      id: 'coding',
      name: '코테 매일 두 문제',
      category: '코딩',
      goalHours: 2,
      capacity: 10,
      password: '',
      owner: '이형환위',
      description: '백준·프로그래머스 하루 두 문제. 풀이는 공지 답변으로 나눠요.',
      nicknameRule: '',
      count: 6,
      studying: 2,
    },
    {
      id: 'reading',
      name: '아침 독서 한 시간',
      category: '자기계발',
      goalHours: 1,
      capacity: 15,
      password: '',
      owner: '묵향',
      description: '출근 전 한 시간 책 읽기. 읽은 쪽수를 상태 메시지에 적어 주세요.',
      nicknameRule: '',
      count: 4,
      studying: 1,
    },
  ]
}

// 인원만 지정한 예시 방의 자리 채우기
const FILLER_NAMES = [
  '청풍',
  '묵향',
  '운검',
  '설화',
  '송학',
  '홍매',
  '백운',
  '취죽',
  '소연',
  '진해',
]

function fillMembers(room) {
  if (room.members) return
  room.members = Array.from({ length: room.count ?? 0 }, (_, index) => {
    const state = index < (room.studying ?? 0) ? 'studying' : index % 3 ? 'offline' : 'away'
    const today = state === 'offline' ? 0 : (room.goalHours * HOUR * (12 - (index % 9))) / 14
    return member(
      FILLER_NAMES[index % FILLER_NAMES.length] + (index >= FILLER_NAMES.length ? index : ''),
      '',
      index % 2 ? 'pet' : 'camera',
      state,
      Math.round(today / 1000) * 1000,
      { look: PET_LOOKS[index % PET_LOOKS.length].id, owner: index === 0 },
    )
  })
  room.notices ??= []
}

export const useRoomsStore = defineStore('rooms', () => {
  const rooms = reactive(starterRooms())
  const media = useRoomMediaStore()
  const joinedRoom = ref(null)
  const me = reactive({ nickname: '', status: '', display: 'pet', look: 'white' })

  function getRoom(id) {
    const room = rooms.find((item) => item.id === id)
    if (room) fillMembers(room)
    return room
  }

  function rememberDirectoryRoom(summary, { owned = false, nicknameRule = '' } = {}) {
    const existing = getRoom(summary.id)
    if (existing) return existing
    rooms.push({
      ...summary,
      category: ROOM_CATEGORY_LABELS[summary.category],
      goalHours: summary.goalMinutes / 60,
      owned,
      nicknameRule,
      directoryOnly: true,
      members: [],
      notices: [],
    })
    return getRoom(summary.id)
  }

  function rememberEntry(entry) {
    const room = rememberDirectoryRoom(entry.room)
    Object.assign(room, {
      owned: entry.owned,
      nicknameRule: entry.nicknameRule,
      passwordRequired: entry.passwordRequired,
      memberCount: entry.room.memberCount,
      member: Boolean(entry.member),
    })
    return room
  }

  function acceptParticipation(result) {
    const room = rememberEntry(result.entry)
    const participant = result.entry.member
    if (!participant) return room
    const seat = {
      id: participant.id,
      nickname: participant.nickname,
      status: participant.statusMessage ?? '',
      display: result.displayMode.toLowerCase(),
      look: participant.petLook.toLowerCase(),
      owner: room.owned,
      cameraAgreed: result.displayMode === 'CAMERA',
      version: participant.version,
      me: true,
      today: 0,
      state: 'offline',
    }
    room.members = [...room.members.filter((item) => !item.me), seat]
    room.participationId = result.participationId
    joinedRoom.value = room.id
    media.connect({
      roomId: room.id,
      participationId: result.participationId,
      videoAgreed: seat.cameraAgreed,
    })
    return room
  }

  function applySnapshot(snapshot) {
    const room = rememberDirectoryRoom(snapshot.room)
    const myConsent = myProfile(room)?.cameraAgreed === true
    Object.assign(room, {
      name: snapshot.room.name,
      category: ROOM_CATEGORY_LABELS[snapshot.room.category],
      goalHours: snapshot.room.goalMinutes / 60,
      capacity: snapshot.room.capacity,
      description: snapshot.room.description,
      memberCount: snapshot.room.memberCount,
      studying: snapshot.studyingCount,
      achieved: snapshot.achievedCount,
      pinnedNotice: snapshot.pinnedNotice,
      latestNotice: snapshot.latestNotice,
      sampledAt: Date.now(),
      owner: snapshot.hostNickname,
      nicknameRule: snapshot.nicknameRule,
      passwordProtected: snapshot.room.passwordProtected,
      owned: snapshot.seats.some((seat) => seat.me && seat.host),
      version: snapshot.roomVersion,
      members: snapshot.seats.map((seat) => ({
        id: seat.id,
        nickname: seat.nickname,
        status: seat.statusMessage ?? '',
        owner: seat.host,
        me: seat.me,
        display: seat.me && !myConsent ? 'pet' : seat.displayMode.toLowerCase(),
        look: seat.petLook.toLowerCase(),
        today: seat.todaySeconds * 1000,
        state: seat.state.toLowerCase(),
        version: seat.version,
        cameraAgreed: seat.me && myConsent,
      })),
    })
  }

  /**
   * 방 나가기
   * 1. 들어가 있던 방의 내 자리를 오프라인으로 변경 (멤버 자격은 유지)
   * 2. 입장 상태 비움
   */
  function stopSharing() {
    const seat = myProfile(getRoom(joinedRoom.value))
    if (seat) {
      seat.cameraAgreed = false
      seat.display = 'pet'
    }
    media.stopCamera()
  }

  function leave() {
    media.disconnect()
    const seat = myProfile(rooms.find((item) => item.id === joinedRoom.value))
    if (seat) {
      seat.state = 'offline'
      seat.cameraAgreed = false
    }
    joinedRoom.value = null
  }

  function clearWithdrawnAccount() {
    leave()
    rooms.splice(0, rooms.length, ...starterRooms())
    Object.assign(me, { nickname: '', status: '', display: 'pet', look: 'white' })
  }

  function finishExit(roomId, quit) {
    const room = getRoom(roomId)
    if (joinedRoom.value === roomId) leave()
    if (!room) return
    room.participationId = null
    if (quit) {
      room.member = false
      room.owned = false
      room.members = room.members.filter((seat) => !seat.me)
    }
  }

  function memberCount(room) {
    if (room.directoryOnly) return room.memberCount
    return room.members ? room.members.length : (room.count ?? 0)
  }

  function studyingCount(room) {
    return room.members
      ? room.members.filter((item) => item.state === 'studying').length
      : (room.studying ?? 0)
  }

  /**
   * 입장 확인
   * 2. 방장이 아닌데 비밀번호 방이면 비밀번호 비교
   * 2. 비밀번호 방이면 비밀번호 비교
   * 3. 같은 방 멤버와 닉네임이 겹치면 오류
   * @returns {string} 오류 문구, 통과하면 빈 문자열
   */
  function joinError(room, { password, nickname }) {
    if (room.directoryOnly) return '수련방 입장을 아직 이용할 수 없어요.'
    const inside = room.members.some((item) => item.me)
    if (!inside && memberCount(room) >= room.capacity) return '방 정원이 모두 찼어요.'
    if (!inside && !room.owned && room.password && room.password !== password)
      return '비밀번호가 맞지 않아요.'
    if (room.members.some((item) => !item.me && item.nickname === nickname)) {
      return '이 방에 같은 닉네임이 있어요. 다른 닉네임을 써 주세요.'
    }
    return ''
  }

  /**
   * 입장 (또는 내 자리 설정 저장)
   * 1. 내 닉네임·상태 메시지·자리 모습 저장
   * 2. 방에 내 자리가 없으면 맨 앞에 추가, 있으면 갱신
   */
  function enter(room, profile) {
    Object.assign(me, profile)
    const seat = room.members.find((item) => item.me)
    const values = {
      nickname: profile.nickname,
      status: profile.status,
      display: profile.display,
      look: profile.look,
      cameraAgreed: profile.display === 'camera' && profile.cameraAgreed === true,
    }
    if (seat) Object.assign(seat, values, { state: 'studying' })
    else {
      room.members.unshift({
        ...values,
        me: true,
        owner: Boolean(room.owned),
        state: 'studying',
        today: 0,
      })
    }
    joinedRoom.value = room.id
  }

  function myProfile(room) {
    return room?.members?.find((item) => item.me) ?? null
  }

  function addNotice(room, author, text, at) {
    room.notices.unshift({ id: crypto.randomUUID(), author, at, text, replies: [] })
  }

  function addReply(notice, author, text) {
    notice.replies.push({ author, text })
  }

  return {
    rooms,
    joinedRoom,
    me,
    getRoom,
    rememberDirectoryRoom,
    rememberEntry,
    acceptParticipation,
    applySnapshot,
    leave,
    clearWithdrawnAccount,
    finishExit,
    stopSharing,
    memberCount,
    studyingCount,
    joinError,
    enter,
    myProfile,
    addNotice,
    addReply,
  }
})
