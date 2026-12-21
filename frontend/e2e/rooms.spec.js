import { expect, test } from '@playwright/test'
import { enterYard, mockExampleRoomDirectory, openFromNav, panel, panelTitle } from './support.js'

/**
 * 1. 공동 순위와 집계 시각이 포함된 누적 응답으로 단상·내 순위 표시 확인
 * 2. 주간 탭으로 전환해 내 주간 점수가 없을 때의 안내 확인
 */
test('랭킹은 서버 집계 시각과 공동 순위, 순위가 없는 상태를 표시해요', async ({ page }) => {
  await enterYard(page)
  await page.route('**/api/rankings/hwasan?*', (route) => {
    const period = new URL(route.request().url()).searchParams.get('period')
    const member = {
      position: 1,
      rank: 1,
      changeType: 'NEW',
      rankDelta: null,
      nickname: '봄비',
      realmCode: 'SAMRYU',
      realmTier: 'JUNGSU',
      score: 350,
      weekFocusSeconds: 600,
      isMe: true,
      topPercent: 50,
    }
    const inTotal = period === 'TOTAL'
    return route.fulfill({
      json: {
        success: true,
        data: {
          period,
          periodStart: period === 'WEEK' ? '2026-11-30' : null,
          capturedAt: '2026-12-02T03:00:00Z',
          memberCount: 2,
          top: inTotal ? [member, { ...member, position: 2, nickname: '겨울비', isMe: false }] : [],
          nearMe: [],
          me: inTotal ? member : null,
          emptyReason: inTotal ? null : 'NO_WEEK_SCORE',
        },
        error: null,
      },
    })
  })
  await openFromNav(page, '랭킹')
  const dialog = panel(page)
  await expect(dialog.locator('.ranking-updated')).toContainText('12:00 기준')
  await expect(dialog.locator('.ranking-updated')).toHaveText('12.2 (수) 12:00 기준')
  await expect(dialog.locator('.podium-rank')).toHaveText(['1', '1'])
  // 첫 진입(NEW)은 따로 표시하지 않고 순위 유지와 같이 대시로 보여요.
  await expect(dialog.locator('.ranking-mine')).not.toContainText('NEW')
  await expect(dialog.locator('.ranking-mine .rank-same')).toHaveText('–')
  await dialog.locator('#ranking-week-tab').click()
  await expect(dialog.getByText('이번 주에 내공을 얻으면 순위에 올라요')).toBeVisible()
})

/**
 * 1. 한국 시각 일요일 자정 직전에 전주 순위 표시
 * 2. 월요일 0시를 넘긴 후 서버 응답이 전주 집계여도 해당 순위 미표시 확인
 */
test('한국 시간 월요일에는 전주 랭킹을 표시하지 않아요', async ({ page }) => {
  const sunday = new Date('2026-12-06T23:59:30+09:00')
  await enterYard(page, { time: sunday, paused: true })
  const member = {
    position: 1,
    rank: 1,
    changeType: 'NEW',
    nickname: '지난주문하생',
    realmCode: 'SAMRYU',
    realmTier: 'HASU',
    score: 50,
    weekFocusSeconds: 600,
    isMe: false,
  }
  await page.route('**/api/rankings/hwasan?*', (route) => {
    const period = new URL(route.request().url()).searchParams.get('period')
    return route.fulfill({
      json: {
        success: true,
        data: {
          period,
          periodStart: period === 'WEEK' ? '2026-11-30' : null,
          capturedAt: '2026-12-06T14:00:00Z',
          memberCount: 1,
          top: [member],
          nearMe: [],
          me: null,
          emptyReason: 'NO_INNER_POWER',
        },
        error: null,
      },
    })
  })
  await openFromNav(page, '랭킹')
  const dialog = panel(page)
  await dialog.locator('#ranking-week-tab').click()
  await expect(dialog.getByText(member.nickname)).toBeVisible()
  await page.clock.fastForward(31_000)
  await expect(dialog.getByText(member.nickname)).toHaveCount(0)
})

test('서버의 카테고리별 방 목록과 정원 마감을 표시해요', async ({ page }) => {
  await enterYard(page)
  await page.route('**/api/rooms**', (route) => {
    const category = new URL(route.request().url()).searchParams.get('category')
    const rooms =
      category === 'CODING'
        ? [
            {
              id: 'd59aa201-903f-4a40-9241-cea337e97a20',
              name: '서버의 코딩방',
              category: 'CODING',
              description: '함께 문제를 풀어요',
              passwordProtected: true,
              capacity: 2,
              goalMinutes: 180,
              memberCount: 2,
              studyingCount: 1,
              member: false,
            },
          ]
        : []
    return route.fulfill({ json: { success: true, data: { rooms, totalCount: rooms.length } } })
  })
  await openFromNav(page, '문파')
  const dialog = panel(page)
  await expect(dialog.getByText(/첫 방을 만들어 보세요/)).toBeVisible()
  await dialog.locator('[data-room-category="코딩"]').click()
  await expect(dialog.locator('.room-card')).toHaveCount(1)
  await expect(dialog.getByRole('button', { name: '서버의 코딩방 입장' })).toBeDisabled()
  await expect(dialog.locator('.room-card')).toContainText('2/2명')
})

test('서버 방의 입장 준비와 비밀번호 검증을 사용해요', async ({ page }) => {
  await enterYard(page)
  const room = {
    id: '31a42e39-e612-41af-a2b2-31baa23f62a5',
    name: '서버 비밀방',
    category: 'CODING',
    description: '',
    capacity: 2,
    goalMinutes: 120,
    passwordProtected: true,
    memberCount: 1,
    studyingCount: 0,
    member: false,
  }
  const entry = { room, passwordRequired: true, owned: false, nicknameRule: '과목을 붙여 주세요' }
  let myNickname = '청연'
  await page.route(`**/api/rooms/${room.id}`, (route) =>
    route.fulfill({
      json: {
        success: true,
        data: {
          room: { ...room, member: true, memberCount: 2 },
          hostNickname: '방장님',
          pinnedNotice: '오늘 공지',
          studyingCount: 1,
          achievedCount: 1,
          seats: [
            {
              id: 'seat-host',
              nickname: '방장님',
              host: true,
              me: false,
              displayMode: 'PET',
              petLook: 'WHITE',
              todaySeconds: 7200,
              state: 'STUDYING',
              version: 0,
            },
            {
              id: 'seat-me',
              nickname: myNickname,
              host: false,
              me: true,
              displayMode: 'PET',
              petLook: 'GOLD',
              todaySeconds: 0,
              state: 'IDLE',
              version: 0,
            },
          ],
        },
      },
    }),
  )
  await page.route('**/api/rooms', (route) =>
    route.fulfill({ json: { success: true, data: { rooms: [room], totalCount: 1 } } }),
  )
  await page.route(`**/api/rooms/${room.id}/entry`, (route) =>
    route.fulfill({ json: { success: true, data: entry } }),
  )
  const replies = [{ id: 'reply-1', mine: false, author: '다른 멤버', text: '확인했어요.' }]
  const noticeRepliesPath = `**/api/rooms/${room.id}/notices/notice-1/replies`
  const board = () => ({
    json: {
      success: true,
      data: {
        room: { ...room, description: '매일 저녁 모여요.', memberCount: 2 },
        hostNickname: '방장님',
        nicknameRule: entry.nicknameRule,
        owned: false,
        myMemberId: 'seat-me',
        notices: [
          {
            id: 'notice-1',
            author: '방장님',
            text: '오늘 공지',
            pinned: true,
            createdAt: '2026-12-11T06:10:00Z',
            replies,
          },
        ],
      },
    },
  })
  await page.route(`**/api/rooms/${room.id}/notices`, (route) => route.fulfill(board()))
  await page.route(noticeRepliesPath, (route) => {
    expect(route.request().method()).toBe('POST')
    expect(route.request().postDataJSON()).toEqual({ text: '오늘 참여할게요.' })
    replies.push({
      id: 'reply-2',
      mine: true,
      author: '청연',
      text: '오늘 참여할게요.',
    })
    return route.fulfill({ ...board(), status: 201 })
  })
  await page.route(`${noticeRepliesPath}/reply-2`, (route) => {
    expect(route.request().method()).toBe('DELETE')
    replies.pop()
    return route.fulfill(board())
  })
  await page.route(`**/api/rooms/${room.id}/members/me`, (route) => {
    expect(route.request().method()).toBe('PATCH')
    const request = route.request().postDataJSON()
    expect(request).toMatchObject({
      participationId: '79066869-78fe-42e8-8e6f-8297b79bfc81',
      version: 0,
      nickname: '새좌석',
    })
    expect(request).not.toHaveProperty('password')
    myNickname = request.nickname
    return route.fulfill({
      json: {
        success: true,
        data: {
          participationId: request.participationId,
          displayMode: 'PET',
          entry: {
            ...entry,
            room: { ...room, member: true, memberCount: 2 },
            member: { id: 'seat-me', nickname: myNickname, petLook: 'GOLD', version: 1 },
          },
        },
      },
    })
  })
  await page.route(`**/api/rooms/${room.id}/activities**`, (route) =>
    route.fulfill({
      json: {
        success: true,
        data: {
          items: [
            {
              id: 'activity-1',
              type: 'JOINED',
              nickname: '검수',
              occurredAt: '2026-12-11T06:10:00Z',
            },
          ],
          nextBeforeId: null,
        },
      },
    }),
  )
  await page.route(`**/api/rooms/${room.id}/participations/me**`, (route) =>
    route.fulfill({ status: 204 }),
  )
  await page.route(`**/api/rooms/${room.id}/participations`, (route) => {
    const request = route.request().postDataJSON()
    if (request.password !== '0042') {
      return route.fulfill({
        status: 403,
        json: { success: false, error: { code: 'ROOM_PASSWORD_MISMATCH' } },
      })
    }
    return route.fulfill({
      json: {
        success: true,
        data: {
          participationId: '79066869-78fe-42e8-8e6f-8297b79bfc81',
          displayMode: 'PET',
          entry: {
            ...entry,
            passwordRequired: false,
            member: {
              id: '79a788ba-d8d8-43d4-9dbf-caf93ddce120',
              nickname: request.nickname,
              petLook: 'GOLD',
            },
            room: { ...room, member: true, memberCount: 2 },
          },
        },
      },
    })
  })
  await openFromNav(page, '문파')
  const dialog = panel(page)
  await dialog.getByRole('button', { name: '서버 비밀방 입장' }).click()
  await expect(dialog.locator('.room-rules li').first()).toHaveText('과목을 붙여 주세요')
  await dialog.locator('input[name="password"]').fill('4477')
  await dialog.getByRole('button', { name: '입장하기' }).click()
  await expect(dialog.locator('.room-join-error')).toHaveText('비밀번호가 맞지 않아요.')
  await dialog.locator('input[name="password"]').fill('0042')
  await dialog.getByRole('button', { name: '입장하기' }).click()
  await expect(panelTitle(page)).toHaveText('서버 비밀방')
  await expect(dialog.locator('.room-footer')).toContainText('영물로 앉음')
  await expect(dialog.locator('.room-notice-bar')).toContainText('오늘 공지')
  await dialog.getByRole('button', { name: /방 소개·공지/ }).click()
  await expect(dialog.locator('.room-board-info')).toContainText('매일 저녁 모여요.')
  await expect(dialog.locator('.room-board-info')).toContainText('방장님')
  await expect(dialog.locator('.room-board-info')).toContainText('비밀번호')
  await expect(dialog.locator('.room-board-info')).toContainText(entry.nicknameRule)
  await expect(dialog.locator('.room-notice')).toContainText('고정')
  await expect(dialog.locator('.room-notice time')).toHaveAttribute(
    'datetime',
    '2026-12-11T06:10:00Z',
  )
  await expect(dialog.locator('.room-replies')).toContainText('확인했어요.')
  await expect(dialog.getByRole('button', { name: '공지 올리기' })).toHaveCount(0)
  await expect(dialog.getByRole('button', { name: '답변', exact: true })).toBeDisabled()
  const replyInput = dialog.getByRole('textbox', { name: '방장님 공지에 답변' })
  await replyInput.fill('오늘 참여할게요.')
  await replyInput.press('Enter')
  await expect(dialog.locator('.room-replies')).toContainText('오늘 참여할게요.')
  await expect(dialog.getByRole('button', { name: '답변 삭제' })).toHaveCount(1)
  await dialog.getByRole('button', { name: '답변 삭제' }).click()
  await expect(dialog.locator('.room-replies li')).toHaveCount(1)
  await expect(dialog.locator('.room-replies')).toContainText('확인했어요.')
  await dialog.getByRole('button', { name: '‹ 수련방으로' }).click()
  await expect(dialog.locator('.room-seat').first()).toContainText('2:00:00')
  await expect(dialog.locator('.room-seat').first()).toContainText('목표 달성')
  await expect(dialog.locator('[data-room-studying]')).toHaveText('1명')
  await dialog.getByText('방 활동', { exact: true }).click()
  await expect(dialog.getByText('검수님이 입장했어요.')).toBeVisible()
  await dialog.getByRole('button', { name: '내 자리 설정' }).click()
  await expect(dialog.locator('input[name="password"]')).toHaveCount(0)
  await dialog.locator('input[name="nickname"]').fill('새좌석')
  await dialog.getByRole('button', { name: '내 자리 저장' }).click()
  await expect(dialog.locator('[data-seat="me"]')).toContainText('새좌석')
  const [exitRequest] = await Promise.all([
    page.waitForRequest(
      (request) => request.method() === 'DELETE' && request.url().includes('/participations/me'),
      { timeout: 5000 },
    ),
    dialog.getByRole('button', { name: '‹ 문파로 나가기' }).click(),
  ])
  expect(new URL(exitRequest.url()).searchParams.get('participationId')).toBe(
    '79066869-78fe-42e8-8e6f-8297b79bfc81',
  )
  await expect(panelTitle(page)).toHaveText('문파')
})

test('방장은 방 설정을 저장하고 수련방 정보를 갱신해요', async ({ page }) => {
  await enterYard(page)
  const room = {
    id: 'df880544-a5b7-4ef1-9535-76d01a70dc67',
    name: '설정 전 방',
    category: 'CODING',
    description: '기존 소개',
    capacity: 4,
    goalMinutes: 120,
    memberCount: 1,
    studyingCount: 0,
    passwordProtected: true,
    member: true,
  }
  const host = { id: 'ae1d9b35-4bf9-4552-881d-86d6603eadf9', nickname: '청연', petLook: 'WHITE' }
  let version = 0
  const notices = []
  const board = () => ({
    success: true,
    data: { room, hostNickname: host.nickname, owned: true, myMemberId: host.id, notices },
  })
  await page.route(`**/api/rooms/${room.id}/notices`, (route) => {
    if (route.request().method() === 'POST') {
      const { text } = route.request().postDataJSON()
      expect(text).toBe('함께 모의고사 풀어요')
      notices.push({
        id: 'notice-1',
        text,
        author: host.nickname,
        pinned: false,
        version: 0,
        createdAt: '2026-12-11T06:10:00Z',
        replies: [],
      })
      return route.fulfill({ status: 201, json: board() })
    }
    return route.fulfill({ json: board() })
  })
  await page.route(`**/api/rooms/${room.id}/notices/notice-1**`, (route) => {
    if (route.request().method() === 'PATCH') {
      const request = route.request().postDataJSON()
      expect(request.version).toBe(notices[0].version)
      notices[0].version++
      notices[0].pinned = request.pinned
    } else {
      expect(route.request().method()).toBe('DELETE')
      expect(new URL(route.request().url()).searchParams.get('version')).toBe('2')
      notices.pop()
    }
    return route.fulfill({ json: board() })
  })
  await page.route('**/api/rooms', (route) =>
    route.fulfill({ json: { success: true, data: { rooms: [room], totalCount: 1 } } }),
  )
  await page.route(`**/api/rooms/${room.id}/participations`, (route) =>
    route.fulfill({
      json: {
        success: true,
        data: {
          participationId: '831397e2-2a18-4721-8fff-42204d5290ed',
          displayMode: 'PET',
          entry: { room, member: host, owned: true },
        },
      },
    }),
  )
  await page.route(`**/api/rooms/${room.id}`, (route) => {
    if (route.request().method() === 'PATCH') {
      const request = route.request().postDataJSON()
      expect(request).toMatchObject({ name: '설정 후 방', passwordAction: 'KEEP', version: 0 })
      expect(request.password).toBeNull()
      room.name = request.name
      version++
      return route.fulfill({ json: { success: true, data: room } })
    }
    return route.fulfill({
      json: {
        success: true,
        data: {
          room,
          roomVersion: version,
          hostNickname: '청연',
          pinnedNotice: notices.find((notice) => notice.pinned)?.text,
          achievedCount: 0,
          studyingCount: 0,
          seats: [
            { ...host, me: true, host: true, state: 'IDLE', displayMode: 'PET', todaySeconds: 0 },
          ],
        },
      },
    })
  })
  await openFromNav(page, '문파')
  const dialog = panel(page)
  await dialog.getByRole('button', { name: '설정 전 방 입장' }).click()
  await dialog.getByText('방 설정', { exact: true }).click()
  await dialog.getByLabel('방 이름', { exact: true }).fill('설정 후 방')
  await dialog.getByRole('button', { name: '방 설정 저장' }).click()
  await expect(panelTitle(page)).toHaveText('설정 후 방')
  await dialog.getByRole('button', { name: /방 소개·공지/ }).click()
  const post = dialog.getByRole('button', { name: '공지 올리기' })
  await expect(post).toBeDisabled()
  await dialog.getByRole('textbox', { name: /멤버에게 알릴 공지/ }).fill('함께 모의고사 풀어요')
  await post.click()
  await expect(dialog.locator('.room-notice-body')).toHaveText('함께 모의고사 풀어요')
  await dialog.getByRole('button', { name: '고정', exact: true }).click()
  await expect(dialog.locator('.room-notice-head .room-tag')).toHaveText('고정')
  await dialog.getByRole('button', { name: '‹ 수련방으로' }).click()
  await expect(dialog.locator('.room-notice-bar')).toContainText('함께 모의고사 풀어요')
  await dialog.getByRole('button', { name: /방 소개·공지/ }).click()
  await dialog.getByRole('button', { name: '고정 해제' }).click()
  await expect(dialog.locator('.room-notice-head .room-tag')).toHaveCount(0)
  await dialog.getByRole('button', { name: '공지 삭제' }).click()
  await expect(dialog.getByText('아직 공지가 없어요.')).toBeVisible()
})

test('방장이 다른 멤버에게 방장 권한을 넘겨요', async ({ page }) => {
  await enterYard(page)
  const room = {
    id: '9ef4f5fb-56f1-49e2-b1c9-6d47181bc25c',
    name: '위임 검증 방',
    category: 'CODING',
    goalMinutes: 120,
    capacity: 2,
    memberCount: 2,
    studyingCount: 0,
    member: true,
  }
  const hostMemberId = 'a058d47b-d954-4e0c-ac77-bcd850ea2ee8'
  const guestMemberId = '9527a193-cdf6-48c7-bacd-41a04973de8b'
  let transferred = false
  await page.route('**/api/rooms', (route) =>
    route.fulfill({ json: { success: true, data: { rooms: [room], totalCount: 1 } } }),
  )
  await page.route(`**/api/rooms/${room.id}/participations`, (route) =>
    route.fulfill({
      json: {
        success: true,
        data: {
          participationId: '80fcce6f-8f66-4b9d-b976-3de14207a0ec',
          displayMode: 'PET',
          entry: {
            room,
            owned: true,
            member: { id: hostMemberId, nickname: '청연', petLook: 'WHITE' },
          },
        },
      },
    }),
  )
  await page.route(`**/api/rooms/${room.id}`, (route) =>
    route.fulfill({
      json: {
        success: true,
        data: {
          room,
          roomVersion: transferred ? 1 : 0,
          hostNickname: transferred ? '새 방장' : '청연',
          studyingCount: 0,
          achievedCount: 0,
          seats: [
            {
              id: hostMemberId,
              nickname: '청연',
              host: !transferred,
              me: true,
              displayMode: 'PET',
              petLook: 'WHITE',
              todaySeconds: 0,
              state: 'IDLE',
            },
            {
              id: guestMemberId,
              nickname: '새 방장',
              host: transferred,
              me: false,
              displayMode: 'PET',
              petLook: 'GOLD',
              todaySeconds: 0,
              state: 'IDLE',
            },
          ],
        },
      },
    }),
  )
  await page.route(`**/api/rooms/${room.id}/host`, (route) => {
    expect(route.request().method()).toBe('PUT')
    expect(route.request().postDataJSON()).toEqual({ memberId: guestMemberId, version: 0 })
    transferred = true
    return route.fulfill({ json: { success: true, data: { memberId: guestMemberId, version: 1 } } })
  })
  await openFromNav(page, '문파')
  const dialog = panel(page)
  await dialog.getByRole('button', { name: '위임 검증 방 입장' }).click()
  await dialog.getByLabel('새 방장').selectOption(guestMemberId)
  await dialog.getByRole('button', { name: '방장 넘기기' }).click()
  await expect(dialog.locator('.room-status-meta')).toContainText('방장 새 방장')
  await expect(dialog.getByRole('button', { name: '방장 넘기기' })).toHaveCount(0)
})

test('카테고리로 방을 고르고, 비밀번호 방에 닉네임·상태 메시지·영물로 들어가요', async ({
  page,
}) => {
  await enterYard(page)
  await mockExampleRoomDirectory(page)
  await openFromNav(page, '문파')
  const dialog = panel(page)
  await expect(dialog.locator('.room-card')).toHaveCount(6)
  await dialog.locator('[data-room-category="공무원"]').click()
  await expect(dialog.locator('.room-card')).toHaveCount(1)
  await dialog.getByRole('button', { name: '공시 합격 기원 화산방 입장' }).click()

  await expect(panelTitle(page)).toHaveText('입장 준비')
  await expect(dialog.locator('.room-rules li').first()).toHaveText(
    '닉네임 뒤에 직렬을 붙여 주세요. 예) 청연_일행',
  )
  await dialog.locator('input[name="password"]').fill('1111')
  await dialog.locator('input[name="nickname"]').fill('청연_일행')
  await dialog.locator('input[name="status"]').fill('행정법 총론')
  await dialog.getByRole('button', { name: '입장하기' }).click()
  await expect(dialog.locator('.room-join-error')).toHaveText('비밀번호가 맞지 않아요.')
  await dialog.locator('input[name="password"]').fill('0412')
  await dialog.getByRole('button', { name: '입장하기' }).click()

  await expect(panelTitle(page)).toHaveText('공시 합격 기원 화산방')
  const me = dialog.locator('[data-seat="me"]')
  await expect(me).toContainText('청연_일행 (나)')
  await expect(me).toContainText('행정법 총론')
  await expect(dialog.locator('.room-seat')).toHaveCount(20)
  await expect(dialog.locator('.room-footer')).toContainText('영물로 앉음')
  await dialog.getByRole('button', { name: '‹ 문파로 나가기' }).click()
  await expect(panelTitle(page)).toHaveText('문파')
})

test('카메라 모습은 영상 공유 동의가 있어야 들어가고, 공지에 답변을 달아요', async ({ page }) => {
  await enterYard(page)
  await mockExampleRoomDirectory(page)
  await openFromNav(page, '문파')
  const dialog = panel(page)
  await dialog.getByRole('button', { name: '정처기 실기 D-11 합숙 입장' }).click()
  await dialog.locator('input[name="nickname"]').fill('청연_SQL')
  await dialog.locator('input[value="camera"]').check()
  const enter = dialog.getByRole('button', { name: '입장하기' })
  await expect(enter).toBeDisabled()
  await dialog.getByLabel('이 방 멤버에게 카메라 영상 공유에 동의해요').check()
  await enter.click()

  await expect(panelTitle(page)).toHaveText('정처기 실기 D-11 합숙')
  await expect(dialog.locator('[data-seat="me"] img.seat-camera')).toBeVisible()
  await expect(dialog.locator('[data-room-studying]')).toHaveText('6명')
  await dialog.locator('.room-notice-bar').click()
  await expect(panelTitle(page)).toHaveText('방 소개와 공지')
  await expect(dialog.locator('.room-notice-compose')).toHaveCount(0)
  const reply = dialog.locator('[data-notice="notice-1"] input[name="reply"]')
  await reply.fill('저도 참여해요!')
  await reply.press('Enter')
  await expect(dialog.locator('[data-notice="notice-1"] .room-replies li').last()).toHaveText(
    /청연_SQL\s*저도 참여해요!/,
  )
  await dialog.getByRole('button', { name: '‹ 수련방으로' }).click()
  await expect(panelTitle(page)).toHaveText('정처기 실기 D-11 합숙')
  await dialog.getByRole('button', { name: '‹ 문파로 나가기' }).click()
  await dialog.getByRole('button', { name: '정처기 실기 D-11 합숙 입장' }).click()
  await expect(dialog.locator('.room-footer')).toContainText('영물로 앉음')
  await dialog.getByRole('button', { name: '‹ 문파로 나가기' }).click()
  await dialog.getByRole('button', { name: '공시 합격 기원 화산방 입장' }).click()
  await expect(panelTitle(page)).toHaveText('입장 준비')
  await expect(dialog.locator('input[value="pet"]')).toBeChecked()
  await expect(dialog.locator('input[value="camera"]')).not.toBeChecked()
})

test('방을 서버에 만들고 방장 입장 준비로 이동해요', async ({ page }) => {
  await enterYard(page)
  await mockExampleRoomDirectory(page)
  let createdRoom
  await page.route('**/api/rooms/*/entry', (route) =>
    route.fulfill({
      json: {
        success: true,
        data: {
          room: createdRoom,
          passwordRequired: false,
          owned: true,
          member: { nickname: '청연', petLook: 'WHITE' },
        },
      },
    }),
  )
  await page.route('**/api/rooms', async (route) => {
    if (route.request().method() === 'POST') {
      const { name, category, goalMinutes, capacity } = route.request().postDataJSON()
      createdRoom = {
        id: 'f3ca8311-e0a0-4f37-8e61-3b5a1f083710',
        name,
        category,
        goalMinutes,
        capacity,
        description: '',
        passwordProtected: true,
        memberCount: 1,
        studyingCount: 0,
        member: true,
      }
    }
    return route.fulfill({
      json: {
        success: true,
        data:
          route.request().method() === 'POST'
            ? createdRoom
            : { rooms: createdRoom ? [createdRoom] : [], totalCount: createdRoom ? 1 : 0 },
      },
    })
  })
  await openFromNav(page, '문파')
  const dialog = panel(page)
  await dialog.getByRole('button', { name: '+ 방 만들기' }).click()
  await expect(panelTitle(page)).toHaveText('방 만들기')
  const name = dialog.locator('input[name="name"]')
  await name.fill('   ')
  await dialog.getByRole('button', { name: '방 만들기' }).click()
  expect(await name.evaluate((input) => input.validationMessage)).toBe('방 이름을 적어 주세요.')
  await name.fill('새벽 수련')
  await dialog.locator('select[name="category"]').selectOption('LANGUAGE')
  await dialog.locator('input[name="capacity"]').fill('31')
  await dialog.getByRole('button', { name: '방 만들기' }).click()
  await expect(panelTitle(page)).toHaveText('방 만들기')
  await dialog.locator('input[name="capacity"]').fill('4')
  await dialog.locator('input[name="locked"]').check()
  await dialog.locator('input[name="password"]').fill('12')
  await dialog.getByRole('button', { name: '방 만들기' }).click()
  expect(
    await dialog.locator('input[name="password"]').evaluate((input) => input.validationMessage),
  ).toBe('비밀번호는 숫자 4~8자리로 정해 주세요.')
  await dialog.locator('input[name="password"]').fill('0042')
  await dialog.locator('textarea[name="notice"]').fill('내일은 6시에 모여요')
  const [request] = await Promise.all([
    page.waitForRequest(
      (request) => request.url().endsWith('/api/rooms') && request.method() === 'POST',
      { timeout: 5000 },
    ),
    dialog.getByRole('button', { name: '방 만들기' }).click(),
  ])
  expect(request.postDataJSON()).toMatchObject({
    category: 'LANGUAGE',
    capacity: 4,
    password: '0042',
    firstNotice: '내일은 6시에 모여요',
  })
  await expect(panelTitle(page)).toHaveText('입장 준비')
  await expect(dialog.locator('input[name="password"]')).toHaveCount(0)
  await dialog.getByRole('button', { name: '문파로', exact: true }).click()
  await expect(panel(page).locator('.room-card')).toContainText('새벽 수련')
  await expect(panel(page).locator('.room-card')).toContainText('1/4명')
})

test('랭킹에서 화산파 누적 내공과 이번 주 내공 순위를 봐요', async ({ page }) => {
  await enterYard(page)
  await openFromNav(page, '랭킹')
  const dialog = panel(page)
  await expect(panelTitle(page)).toHaveText('화산파 랭킹')
  await expect(dialog.locator('[data-ranking-mine]')).toHaveText('47위')
  await expect(dialog.locator('.ranking-mine')).not.toContainText('화산파 안 내 순위')
  await expect(dialog.locator('.ranking-me')).toContainText('청연 (나)')
  await expect(dialog.locator('.ranking-me')).toContainText('680')
  await dialog.locator('#ranking-week-tab').click()
  await expect(dialog.locator('[data-ranking-mine]')).toHaveText('21위')
  await expect(dialog.locator('.ranking-podium li').nth(1)).toContainText('홍매')
  await expect(dialog.locator('.ranking-podium small').first()).toHaveText('초절정 하수')
  await expect(dialog.locator('.ranking-table tbody')).not.toContainText('–')
})

test('랭킹 안내 문구는 스크롤과 관계없이 화면 맨 아래에 고정된다', async ({ page }) => {
  await page.setViewportSize({ width: 390, height: 844 })
  await enterYard(page)
  await openFromNav(page, '랭킹')
  const dialog = panel(page)
  const hint = dialog.locator('.ranking-hint')
  await expect(hint).toHaveText(
    '내공은 폐관 수련·운기 조식·퀘스트 보상으로 쌓여요. 이번 주 순위는 월요일 0시에 새로 집계해요.',
  )
  await expect(dialog.locator('[data-ranking-mine]')).toHaveText('47위')
  const pinned = () =>
    dialog.evaluate((root) => {
      const content = root.querySelector('.panel-content').getBoundingClientRect()
      const note = root.querySelector('.ranking-hint').getBoundingClientRect()
      return Math.abs(note.bottom - content.bottom) <= 1
    })
  expect(await pinned()).toBe(true)
  await dialog.locator('.panel-content').evaluate((el) => (el.scrollTop = el.scrollHeight))
  expect(await pinned()).toBe(true)
})

test('수련 상태를 먼저 적용하고 같은 상태에서는 오늘 순공이 긴 자리부터 표시한다', async ({
  page,
}) => {
  await enterYard(page)
  const room = {
    id: 'test-sort',
    name: '자리 정렬',
    category: 'CODING',
    capacity: 6,
    goalMinutes: 60,
    memberCount: 5,
    member: true,
  }
  const seats = [
    ['입관전', 'IDLE', 0],
    ['잠시쉼', 'AWAY', 1800],
    ['집중짧음', 'STUDYING', 120],
    ['긴휴식', 'AWAY', 3600],
    ['집중길음', 'STUDYING', 600],
  ].map(([nickname, state, todaySeconds], index) => ({
    id: 'seat-' + index,
    me: index === 0,
    displayMode: 'PET',
    petLook: 'WHITE',
    nickname,
    state,
    todaySeconds,
  }))
  const reply = (route, data) => route.fulfill({ json: { success: true, data } })
  await page.route('**/api/rooms', (route) =>
    reply(route, { rooms: [room], totalCount: 1, activeRoomId: room.id }),
  )
  await page.route('**/api/rooms/test-sort/participations', (route) =>
    reply(route, { entry: { room, member: seats[0] }, displayMode: 'PET' }),
  )
  await page.route('**/api/rooms/test-sort', (route) =>
    reply(route, { room, seats, studyingCount: 2 }),
  )
  await openFromNav(page, '문파')
  const dialog = panel(page)
  await expect(dialog.locator('.room-seat-name')).toHaveText([
    '집중길음',
    '집중짧음',
    '긴휴식',
    '잠시쉼',
    '입관전 (나)',
  ])
  await expect(dialog.locator('.state-studying')).toHaveCount(2)
  await expect(dialog.locator('.state-away .seat-clock')).toHaveCount(2)
  const mine = dialog.locator('[data-seat="me"].state-idle')
  await expect(mine.locator('img.pet-white')).toBeVisible()
  await expect(mine.locator('.seat-desk-badge')).toBeVisible()
  await expect(mine).toContainText('오늘 아직')
  await expect(dialog.locator('[data-seat="empty"] .seat-desk')).toHaveCount(1)
  await expect(dialog.locator('[data-seat="empty"] img.seat-desk')).toHaveAttribute(
    'src',
    /books.*png/,
  )
  await expect(dialog.locator('[data-seat="empty"] :is(.seat-camera,.seat-pet,video)')).toHaveCount(
    0,
  )
})
