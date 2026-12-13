import { timelapseWebm, vp8Snapshot } from './timelapseWebm'

const setting = 'learning-mate-timelapse-enabled'
const limit = 500_000_000
const maxVideos = 10
const width = 854
const height = 480
let database
const frameWrites = new Map()
const videoWrites = new Map()

export function timelapseEnabled() {
  try {
    return localStorage.getItem(setting) === 'true'
  } catch {
    return false
  }
}

export function setTimelapseEnabled(enabled) {
  localStorage.setItem(setting, String(enabled))
}

function openDatabase() {
  if (!database) {
    database = new Promise((resolve, reject) => {
      const request = indexedDB.open('learning-mate-timelapses', 1)
      request.onupgradeneeded = () => {
        const db = request.result
        db.createObjectStore('videos', { keyPath: 'id' })
        db.createObjectStore('frames', { autoIncrement: true }).createIndex('session', 'session')
      }
      request.onsuccess = () => resolve(request.result)
      request.onerror = () => reject(request.error)
    }).catch((error) => {
      database = undefined
      throw error
    })
  }
  return database
}

async function read(store, getter) {
  const db = await openDatabase()
  return new Promise((resolve, reject) => {
    const request = getter(db.transaction(store).objectStore(store))
    request.onsuccess = () => resolve(request.result)
    request.onerror = () => reject(request.error)
  })
}

async function write(stores, update) {
  const db = await openDatabase()
  return new Promise((resolve, reject) => {
    const transaction = db.transaction(stores, 'readwrite')
    transaction.oncomplete = () => resolve()
    transaction.onabort = () => reject(transaction.error)
    update(transaction)
  })
}

export function getTimelapse(id) {
  return read('videos', (store) => store.get(id))
}

export async function listTimelapses() {
  if (!globalThis.indexedDB) return []
  const rows = await read('videos', (store) => store.getAll())
  return rows.map(({ id, date }) => ({ id, date }))
}

export function markTimelapseExported(id) {
  return write('videos', (transaction) => {
    const store = transaction.objectStore('videos')
    const request = store.get(id)
    request.onsuccess = () => {
      if (request.result) store.put({ ...request.result, exported: true })
    }
  })
}

function clearFrames(transaction, id) {
  const cursor = transaction.objectStore('frames').index('session').openKeyCursor(id)
  cursor.onsuccess = () => {
    const frame = cursor.result
    if (!frame) return
    transaction.objectStore('frames').delete(frame.primaryKey)
    frame.continue()
  }
}

export async function discardTimelapseFrames(id) {
  await frameWrites.get(id)
  return write('frames', (transaction) => clearFrames(transaction, id))
}

export function createTimelapseCapture(stream, activeSession, onError) {
  const video = document.createElement('video')
  video.muted = true
  video.playsInline = true
  video.srcObject = stream
  const canvas = document.createElement('canvas')
  canvas.width = width
  canvas.height = height
  const context = canvas.getContext('2d', { alpha: false })
  let pending
  let stopped = false

  async function capture(id) {
    const scale = Math.min(width / video.videoWidth, height / video.videoHeight)
    const w = Math.round(video.videoWidth * scale)
    const h = Math.round(video.videoHeight * scale)
    context.fillStyle = '#000'
    context.fillRect(0, 0, width, height)
    context.drawImage(video, (width - w) / 2, (height - h) / 2, w, h)
    const snapshot = await new Promise((resolve) => canvas.toBlob(resolve, 'image/webp', 0.18))
    const frame = await vp8Snapshot(snapshot)
    if (!frame) throw new Error('VP8 capture is unavailable')
    await write('frames', (transaction) =>
      transaction.objectStore('frames').add({ session: id, frame }),
    )
  }

  function stop() {
    stopped = true
    clearInterval(timer)
    video.pause()
    video.srcObject = null
    return pending
  }

  const timer = setInterval(() => {
    const id = activeSession()
    if (stopped || !id || pending || !video.videoWidth || video.readyState < 2) return
    pending = capture(id)
      .catch((error) => {
        stop()
        onError(error)
      })
      .finally(() => {
        if (frameWrites.get(id) === pending) frameWrites.delete(id)
        pending = undefined
      })
    frameWrites.set(id, pending)
  }, 2000)
  video.play().catch((error) => {
    if (!stopped) onError(error)
    stop()
  })
  return stop
}

export function videosToRemove(rows, bytes, count = maxVideos, budget = limit) {
  const oldest = [...rows].sort((first, second) => first.savedAt - second.savedAt)
  let used = bytes + oldest.reduce((sum, item) => sum + item.blob.size, 0)
  const removed = []
  while (oldest.length && (oldest.length >= count || used > budget)) {
    const item = oldest.shift()
    removed.push(item)
    used -= item.blob.size
  }
  return removed
}

export async function finalizeTimelapse(id, date, approveRemoval) {
  if (!globalThis.indexedDB) return null
  await frameWrites.get(id)
  const pending = videoWrites.get(id)
  if (pending) return pending
  const saveVideo = async () => {
    const existing = await getTimelapse(id)
    if (existing) return existing
    const frames = await read('frames', (store) => store.index('session').getAll(id))
    if (!frames.length) return null
    const blob = timelapseWebm(
      frames.map(({ frame }) => frame),
      width,
      height,
    )
    if (blob.size > limit) throw new Error('Timelapse exceeds the device video limit')
    const rows = await read('videos', (store) => store.getAll())
    const removed = videosToRemove(rows, blob.size)
    const unexported = removed.filter((item) => !item.exported).length
    if (unexported && !approveRemoval?.(unexported)) return { needsApproval: unexported }
    const quota = await navigator.storage?.estimate?.().catch(() => undefined)
    const freed =
      frames.reduce((sum, item) => sum + item.frame.size, 0) +
      removed.reduce((sum, item) => sum + item.blob.size, 0)
    if (quota?.quota && quota.usage + blob.size - freed > quota.quota)
      throw new Error('Storage quota exceeded')
    const video = { id, date, blob, exported: false, savedAt: Date.now() }
    await write(['videos', 'frames'], (transaction) => {
      const videos = transaction.objectStore('videos')
      for (const item of removed) videos.delete(item.id)
      videos.put(video)
      clearFrames(transaction, id)
    })
    return video
  }
  const saving = navigator.locks?.request('learning-mate-timelapse-save', saveVideo) ?? saveVideo()
  videoWrites.set(id, saving)
  try {
    return await saving
  } finally {
    videoWrites.delete(id)
  }
}
