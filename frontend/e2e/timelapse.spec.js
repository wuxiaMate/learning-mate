import { expect, test } from '@playwright/test'
import { enterYard, openFromNav, panel, startTraining } from './support.js'

test('타임랩스는 기기에서 촬영·재생하고 영상이 있는 수련만 찾을 수 있어요', async ({ page }) => {
  // 두 탭에서 카메라 연결 상태와 상관없이 프레임을 지속적으로 공급해요.
  await page.context().addInitScript(() => {
    const camera = { kind: 'videoinput', deviceId: 'timelapse-camera', label: '테스트 카메라' }
    navigator.mediaDevices.enumerateDevices = async () => [camera]
    navigator.mediaDevices.getUserMedia = async () => {
      const canvas = document.createElement('canvas')
      canvas.width = 32
      canvas.height = 32
      const context = canvas.getContext('2d')
      const stream = canvas.captureStream(5)
      const track = stream.getVideoTracks()[0]
      const stop = track.stop.bind(track)
      let light = false
      const timer = setInterval(() => {
        light = !light
        context.fillStyle = light ? '#222' : '#000'
        context.fillRect(0, 0, 32, 32)
      }, 250)
      track.stop = () => {
        clearInterval(timer)
        stop()
      }
      track.getSettings = () => ({ deviceId: camera.deviceId })
      return stream
    }
  })
  const api = await enterYard(page)
  const dialog = panel(page)
  await openFromNav(page, '설정')
  const setting = dialog.getByRole('checkbox', { name: '타임랩스 촬영' })
  await expect(setting).not.toBeChecked()
  await setting.check()
  await expect(dialog.getByText('영상은 이 기기에만 저장돼요.')).toBeVisible()
  await dialog.getByRole('button', { name: '창 닫기' }).click()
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
  await page.evaluate(
    () =>
      new Promise((resolve, reject) => {
        const open = indexedDB.open('learning-mate-timelapses', 1)
        open.onupgradeneeded = () => {
          const db = open.result
          db.createObjectStore('videos', { keyPath: 'id' })
          db.createObjectStore('frames', { autoIncrement: true }).createIndex('session', 'session')
        }
        open.onerror = () => reject(open.error)
        open.onsuccess = () => {
          const db = open.result
          const transaction = db.transaction(['frames', 'videos'], 'readwrite')
          transaction
            .objectStore('frames')
            .add({ session: 'previous-session', frame: new Blob(['old']) })
          const videos = transaction.objectStore('videos')
          for (let index = 0; index < 10; index++) {
            videos.put({
              id: 'old-video-' + index,
              date: '2026-10-01',
              savedAt: index,
              exported: true, // 이전 버전은 다운로드 요청만으로 이 값을 남겼어요.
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
  await startTraining(page, { subject: '자유 수련' })
  await expect.poll(frameCount).toBeGreaterThan(1)
  const bar = page.locator('.session-bar')
  await bar.getByRole('button', { name: '일시정지' }).click()
  const pausedFrames = await frameCount()
  await page.clock.fastForward(4000)
  expect(await frameCount()).toBe(pausedFrames)
  await bar.getByRole('button', { name: '출관' }).click()
  await dialog.getByRole('button', { name: '출관', exact: true }).click()

  const video = dialog.getByLabel('수련 타임랩스')
  await expect(dialog.getByRole('alert')).toContainText('오래된 영상 1개가 삭제돼요.')
  await expect(video).toHaveCount(0)

  const nextPage = await page.context().newPage()
  await enterYard(nextPage)
  await startTraining(nextPage, { subject: '자유 수련' })
  await nextPage.clock.runFor(4000)
  const nextBar = nextPage.locator('.session-bar')
  await expect(nextBar.getByText(/이전 타임랩스를 수련 상세에서/)).toBeVisible()
  await nextPage.clock.fastForward(4000)
  expect(await frameCount()).toBe(pausedFrames)

  await page.bringToFront()
  await dialog.getByRole('button', { name: '오래된 영상 삭제 후 보관' }).click()
  await expect(video).toHaveAttribute('src', /^blob:/)
  await expect.poll(() => video.evaluate((element) => element.videoHeight)).toBe(480)
  await nextPage.bringToFront()
  await nextPage.clock.runFor(4000)
  await expect(nextBar.getByText('타임랩스 촬영 준비됨')).toBeVisible()
  await expect.poll(frameCount).toBeGreaterThan(1)
  const nextDialog = panel(nextPage)
  await nextBar.getByRole('button', { name: '출관' }).click()
  await nextDialog.getByRole('button', { name: '출관', exact: true }).click()
  await nextDialog.getByRole('button', { name: '이번 영상 버리기' }).click()
  await expect(nextDialog.getByText('이 기기에 영상이 없어요.')).toBeVisible()
  expect(await frameCount()).toBe(1)
  await nextPage.close()

  // 터치 화면의 공유 경로와 다운로드 대체 경로를 각각 검사한다.
  if (await page.evaluate(() => matchMedia('(pointer: coarse)').matches)) {
    await page.evaluate(() => {
      navigator.canShare = ({ files }) => files.length === 1
      navigator.share = async ({ files }) => {
        window.sharedFilename = files[0].name
      }
    })
    await dialog.getByRole('button', { name: '기기에 저장' }).click()
    await expect.poll(() => page.evaluate(() => window.sharedFilename)).toMatch(/타임랩스\.webm$/)
    await expect(dialog.getByText('기기에서 파일이 저장됐는지 확인해 주세요.')).toBeVisible()
  }
  await page.evaluate(() => {
    navigator.canShare = () => false
    const click = HTMLAnchorElement.prototype.click
    HTMLAnchorElement.prototype.click = function () {
      HTMLAnchorElement.prototype.click = click // 브라우저가 이번 다운로드 요청을 무시해요.
    }
  })
  await dialog.getByRole('button', { name: '기기에 저장' }).click()
  await expect(dialog.getByText('기기에서 파일이 저장됐는지 확인해 주세요.')).toBeVisible()
  const storedVideo = await page.evaluate(async () => {
    const dbs = await indexedDB.databases()
    const dbName = dbs.find(({ name }) => name === 'learning-mate-timelapses').name
    return new Promise((resolve, reject) => {
      const open = indexedDB.open(dbName)
      open.onerror = () => reject(open.error)
      open.onsuccess = () => {
        const db = open.result
        const read = db.transaction('videos').objectStore('videos').getAll()
        read.onsuccess = () => {
          db.close()
          const videos = read.result
          resolve({
            oldestKept: videos.some(({ id }) => id === 'old-video-0'),
            nextOldestKept: videos.some(({ id }) => id === 'old-video-1'),
            exported: videos.find(({ id }) => !id.startsWith('old-video-'))?.exported,
          })
        }
        read.onerror = () => {
          db.close()
          reject(read.error)
        }
      }
    })
  })
  expect(storedVideo).toEqual({ oldestKept: false, nextOldestKept: true, exported: undefined })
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
