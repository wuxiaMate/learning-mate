# training.spec.js

목표 초과와 몰입 보기, 다른 기기 출관, 출관 후 로그아웃 흐름을 검증한다. [원본 파일](../../../frontend/e2e/training.spec.js)

```javascript
// 추가 또는 수정
// 폐관 수련의 카메라 확인 후 이어하기 단계
  await page.evaluate(() => {
    const devices = navigator.mediaDevices
    const getUserMedia = devices.getUserMedia.bind(devices)
    devices.getUserMedia = async (constraints) => {
      const stream = await getUserMedia(constraints)
      window.recoveryVideoTrack = stream.getVideoTracks()[0]
      return stream
    }
  })
  await dialog.getByRole('button', { name: '카메라 확인 후 이어하기' }).click()
  await expect(dialog).toBeHidden()
  await expect(yard).toHaveClass(/focus-mode/)
  await expect(bar.getByRole('button', { name: '일시정지' })).toBeFocused()
  expect(await page.evaluate(() => window.recoveryVideoTrack.readyState)).toBe('live')

  await page.clock.fastForward('16:00')
  await expect(bar.locator('#elapsed')).toHaveText('26:00')
  await expect(bar.locator('.session-status')).toHaveText('목표 달성')
  await expect(bar.getByRole('button', { name: '일시정지' })).toBeVisible()
  await page.keyboard.press('f')
  await expect(yard).toHaveClass(/timer-view/)
  await expect(bar.getByRole('button', { name: '몰입 보기 닫기' })).toBeVisible()
  await page.keyboard.press('f')
  await expect(yard).not.toHaveClass(/timer-view/)

  await page.keyboard.press('Escape')
  await expect(panelTitle(page)).toHaveText('출관할까요?')
  await expect(dialog.locator('#end-summary')).toHaveText('26:00')
  await dialog.getByRole('button', { name: '출관' }).click()

  await expect(panelTitle(page)).toHaveText('수련 상세')
  await expect(yard).not.toHaveClass(/focus-mode/)
  const body = dialog.locator('.record-detail-body')
  await expect(body.locator('h3')).toHaveText('폐관 수련')
  await expect(body.locator('.record-inspect-meta')).toHaveText(
    /12월 2일 \(수\) 13:00\s*알고리즘\s*카메라 연결/,
  )
  await expect(body.locator('.record-detail-metrics dt')).toHaveText([
    '계획 순공',
    '실제 순공',
    '달성률',
    '넘친 시간',
    '수련 내공',
  ])
  await expect(body.locator('.record-detail-metrics dd')).toHaveText([
    '25분',
    '26분',
    '104%',
    '1분',
    '+31 (폐관 보너스 +5)',
  ])
  await expect(body.locator('.record-segments span')).toHaveCount(3)
  await expect(body.locator('.record-legend span')).toHaveText(['집중', '일시정지'])

// ... 기존 구현 생략

// 추가 또는 수정
  await finish.getByRole('button', { name: '계획 완료 처리' }).click()
  await expect(finish.getByRole('button', { name: '계획 완료' })).toBeDisabled()
  await expect(finish.getByRole('button', { name: '다음 계획 수련 준비 ›' })).toBeVisible()

  await dialog.getByRole('button', { name: '연무장으로' }).click()
  await openFromNav(page, '수련록')
  await expect(panelTitle(page)).toHaveText('수련록')
  await dialog.locator('[data-record-day][aria-current="date"]').click()
  await expect(dialog.locator('#record-day-label')).toHaveText('오늘')
  await expect(dialog.locator('.record-entry').last()).toContainText('정규화 개념 정리 (20분)')
  await page.keyboard.press('Escape')
  await expect(page.locator('#status-totals dd').last()).toHaveText('3/5 완료')

// ... 기존 구현 생략

// 추가 또는 수정
  await page.clock.runFor(3000)
  await expect(page.locator('#elapsed')).toHaveText('02:03')
})

test('입관 중 다른 기기의 수련을 발견하면 이어하기 대신 다른 기기 출관을 제공해요', async ({
  page,
}) => {
  const api = await enterYard(page)
  await page.route('**/api/sessions', async (route) => {
    api.activeSession = { id: '660ab044-0707-430b-b21b-7d1296a5af7f', clientDeviceId: '다른 기기' }
    await route.fallback()
  })
  await page.locator('.training-actions').getByRole('button', { name: '운기 조식' }).click()
  const dialog = panel(page)

// ... 기존 구현 생략

// 추가 또는 수정
  await dialog.getByRole('button', { name: '다음' }).click()
  await dialog.getByRole('button', { name: '시작' }).click()
  await expect(dialog.getByRole('status')).toHaveText('다른 기기에서 수련 중이에요.')
  await expect(dialog.getByRole('button', { name: '카메라 확인 후 이어하기' })).toHaveCount(0)
  await dialog.getByRole('button', { name: '그 수련 출관하기' }).click()
  await expect(dialog.getByText('3분', { exact: true })).toBeVisible()
  expect(api.activeSession).toBeNull()
})

test('수련 중 로그아웃은 출관을 저장한 뒤에만 진행해요', async ({ page }) => {
  const api = await enterYard(page, { paused: true })
  await startTraining(page, { subject: '알고리즘', minutes: 30 })
  await page.clock.fastForward('02:00')
  const bar = page.locator('.session-bar')
  await bar.getByRole('button', { name: '일시정지' }).click()
  await bar.getByRole('button', { name: '연무장' }).click()
  await openFromNav(page, '설정')
  await panel(page).getByRole('button', { name: '로그아웃', exact: true }).click()
  const confirm = page.getByRole('dialog', { name: '로그아웃할까요?' })
  await expect(confirm.getByText('수련 중에는 출관한 뒤 로그아웃할 수 있어요')).toBeVisible()
  await confirm.getByRole('button', { name: '출관하고 로그아웃' }).click()
  await expect
    .poll(() =>
      api.calls
        .filter(({ type }) => ['end-session', 'logout'].includes(type))
        .map(({ type }) => type),
    )
    .toEqual(['end-session', 'logout'])
  expect(api.activeSession).toBeNull()
})

test('출관 응답을 잃으면 새로고침 뒤 같은 시각으로 재시도하고 다시 입관할 수 있어요', async ({
  page,

// 카메라를 껐다 켜는 검증은 테스트에서 제어하는 영상 트랙을 사용한다.
test('카메라를 끄면 다시 켤 때까지 시작할 수 없어요', async ({ page }) => {
  await enterYard(page, { paused: true })
  // ... 기존 구현 생략
})
```
