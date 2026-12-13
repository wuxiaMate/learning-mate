import { expect, test } from '@playwright/test'
import { enterYard, openFromNav, panel, startTraining } from './support.js'

test('타임랩스는 기기에서 촬영·재생하고 영상이 있는 수련만 찾을 수 있어요', async ({ page }) => {
  const api = await enterYard(page)
  const dialog = panel(page)
  await openFromNav(page, '설정')
  const setting = dialog.getByRole('checkbox', { name: '타임랩스 촬영' })
  await expect(setting).not.toBeChecked()
  await setting.check()
  await expect(dialog.getByText('영상은 이 기기에만 저장돼요.')).toBeVisible()
  await dialog.getByRole('button', { name: '창 닫기' }).click()
  await startTraining(page, { subject: '자유 수련' })

  const frameCount = () =>
    page.evaluate(async () => {
      if (!(await indexedDB.databases()).some(({ name }) => name === 'learning-mate-timelapses')) {
        return 0
      }
      return new Promise((resolve, reject) => {
        const open = indexedDB.open('learning-mate-timelapses')
        open.onerror = () => reject(open.error)
        open.onsuccess = () => {
          const db = open.result
          const count = db.transaction('frames').objectStore('frames').count()
          count.onsuccess = () => {
            resolve(count.result)
            db.close()
          }
          count.onerror = () => {
            reject(count.error)
            db.close()
          }
        }
      })
    })
  await expect.poll(frameCount).toBeGreaterThan(0)
  await page.evaluate(
    () =>
      new Promise((resolve, reject) => {
        const open = indexedDB.open('learning-mate-timelapses')
        open.onerror = () => reject(open.error)
        open.onsuccess = () => {
          const db = open.result
          const transaction = db.transaction('videos', 'readwrite')
          const videos = transaction.objectStore('videos')
          for (let index = 0; index < 10; index++) {
            videos.put({
              id: 'old-video-' + index,
              date: '2026-10-01',
              savedAt: index,
              exported: false,
              blob: new Blob(['old'], { type: 'video/webm' }),
            })
          }
          transaction.oncomplete = () => {
            db.close()
            resolve()
          }
          transaction.onabort = () => {
            db.close()
            reject(transaction.error)
          }
        }
      }),
  )
  const bar = page.locator('.session-bar')
  await bar.getByRole('button', { name: '일시정지' }).click()
  const pausedFrames = await frameCount()
  await page.clock.fastForward(4000)
  expect(await frameCount()).toBe(pausedFrames)
  await bar.getByRole('button', { name: '출관' }).click()
  await dialog.getByRole('button', { name: '출관', exact: true }).click()

  const video = dialog.getByLabel('수련 타임랩스')
  await expect(dialog.getByRole('alert')).toContainText('아직 기기에 따로 저장하지 않은 영상 1개')
  await expect(video).toHaveCount(0)
  await dialog.getByRole('button', { name: '오래된 영상 삭제 후 보관' }).click()
  await expect(video).toHaveAttribute('src', /^blob:/)
  await expect.poll(() => video.evaluate((element) => element.videoHeight)).toBe(480)
  const download = page.waitForEvent('download')
  await dialog.getByRole('button', { name: '기기에 저장' }).click()
  expect((await download).suggestedFilename()).toMatch(/타임랩스\.webm$/)
  await dialog.getByRole('button', { name: '연무장으로' }).click()

  await page.reload()
  await openFromNav(page, '기록 찾기')
  await dialog.getByRole('checkbox', { name: '영상 있음' }).check()
  await dialog.getByRole('button', { name: '조회' }).click()
  await expect(dialog.locator('#record-day-label')).toHaveText('찾은 기록 (1일)')
  await dialog.locator('[data-record-search-day]').click()
  await expect(dialog.locator('.record-entry')).toHaveCount(1)
  await expect(dialog.getByLabel('타임랩스 있음')).toBeVisible()
  expect(api.calls.some(({ type }) => type === 'search-record-day')).toBe(true)
})
