import { timelapseWebm, vp8Snapshot } from './timelapseWebm'

const setting = 'learning-mate-timelapse-enabled'
const limit = 500_000_000
const maxVideos = 10
const width = 854
const height = 480
let database
const frameWrites = new Map()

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
      const request = indexedDB.open('learning-mate-timelapses', 2)
      request.onupgradeneeded = ({ oldVersion }) => {
        const db = request.result
        if (oldVersion === 0) {
          db.createObjectStore('videos', { keyPath: 'id' })
          db.createObjectStore('frames', { autoIncrement: true }).createIndex('session', 'session')
        }
        const state = db.createObjectStore('frameState')
        const frames = request.transaction.objectStore('frames').openCursor()
        let bytes = 0
        frames.onsuccess = () => {
          const cursor = frames.result
          if (cursor) {
            bytes += cursor.value.frame.size
            cursor.continue()
          } else {
            state.put({ bytes, pending: [] }, 'capture')
          }
        }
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
  return resultOf(getter(db.transaction(store).objectStore(store)))
}

function resultOf(request) {
  return new Promise((resolve, reject) => {
    request.onsuccess = () => resolve(request.result)
    request.onerror = () => reject(request.error)
  })
}

async function write(stores, update) {
  const db = await openDatabase()
  const transaction = db.transaction(stores, 'readwrite')
  const committed = new Promise((resolve, reject) => {
    transaction.oncomplete = () => resolve()
    transaction.onabort = () => reject(transaction.error)
  })
  try {
    const result = await update(transaction)
    await committed
    return result
  } catch (error) {
    // A failed request may already have aborted the transaction.
    try {
      transaction.abort()
    } catch {
      // The transaction has already finished.
    }
    await committed.catch(() => {})
    throw error
  }
}

export async function listTimelapses() {
  if (!globalThis.indexedDB) return []
  const rows = await read('videos', (store) => store.getAll())
  return rows.map(({ id, date }) => ({ id, date }))
}

function clearFrames(transaction, id, state, bytes) {
  const store = transaction.objectStore('frames')
  const cursor = store.index('session').openKeyCursor(id)
  cursor.onsuccess = () => {
    const frame = cursor.result
    if (!frame) return
    store.delete(frame.primaryKey)
    frame.continue()
  }
  state.bytes -= bytes
  state.pending = state.pending.filter((sessionId) => sessionId !== id)
  transaction.objectStore('frameState').put(state, 'capture')
}

export async function discardTimelapseFrames(id) {
  await frameWrites.get(id)
  return write(['frames', 'frameState'], async (transaction) => {
    const [state, frames] = await Promise.all([
      resultOf(transaction.objectStore('frameState').get('capture')),
      resultOf(transaction.objectStore('frames').index('session').getAll(id)),
    ])
    clearFrames(
      transaction,
      id,
      state,
      frames.reduce((sum, item) => sum + item.frame.size, 0),
    )
  })
}

function captureBlock(state) {
  if (state.pending.length) return 'approval'
  if (state.bytes >= limit) return 'limit'
  return null
}

export function createTimelapseCapture(stream, activeSession, onError, onBlocked) {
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
    const state = await read('frameState', (store) => store.get('capture'))
    const blocked = captureBlock(state)
    if (blocked || stopped) return blocked
    const scale = Math.min(width / video.videoWidth, height / video.videoHeight)
    const w = Math.round(video.videoWidth * scale)
    const h = Math.round(video.videoHeight * scale)
    context.fillStyle = '#000'
    context.fillRect(0, 0, width, height)
    context.drawImage(video, (width - w) / 2, (height - h) / 2, w, h)
    const snapshot = await new Promise((resolve) => canvas.toBlob(resolve, 'image/webp', 0.18))
    const frame = await vp8Snapshot(snapshot)
    if (!frame) throw new Error('VP8 capture is unavailable')
    return write(['frames', 'videos', 'frameState'], async (transaction) => {
      const states = transaction.objectStore('frameState')
      const videos = transaction.objectStore('videos')
      const [current, rows] = await Promise.all([
        resultOf(states.get('capture')),
        resultOf(videos.getAll()),
      ])
      const reason = captureBlock(current)
      if (reason) return reason
      if (stopped || rows.some((row) => row.id === id)) return null
      const used = rows.reduce((sum, row) => sum + row.blob.size, current.bytes)
      if (used + frame.size > limit) return 'limit'
      transaction.objectStore('frames').add({ session: id, frame })
      current.bytes += frame.size
      states.put(current, 'capture')
      return null
    })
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
      .then((reason) => {
        if (!stopped) onBlocked(reason)
      })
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
  const quota = await navigator.storage?.estimate?.().catch(() => undefined)
  return write(['videos', 'frames', 'frameState'], async (transaction) => {
    const videos = transaction.objectStore('videos')
    const states = transaction.objectStore('frameState')
    const [state, frames, rows] = await Promise.all([
      resultOf(states.get('capture')),
      resultOf(transaction.objectStore('frames').index('session').getAll(id)),
      resultOf(videos.getAll()),
    ])
    const existing = rows.find((row) => row.id === id)
    if (existing) return existing
    if (!frames.length) return null
    const blob = timelapseWebm(
      frames.map(({ frame }) => frame),
      width,
      height,
    )
    const bytes = frames.reduce((sum, item) => sum + item.frame.size, 0)
    const staged = state.bytes - bytes
    if (staged + blob.size > limit) throw new Error('Timelapse exceeds the device video limit')
    const removed = videosToRemove(rows, staged + blob.size)
    const ids = removed.map((item) => item.id)
    if (ids.length && !approveRemoval?.(ids)) {
      if (!state.pending.includes(id)) {
        state.pending.push(id)
        states.put(state, 'capture')
      }
      return { needsApproval: ids }
    }
    const freed = removed.reduce((sum, item) => sum + item.blob.size, bytes)
    if (quota?.quota && quota.usage + blob.size - freed > quota.quota)
      throw new Error('Storage quota exceeded')
    const video = { id, date, blob, savedAt: Date.now() }
    for (const item of removed) videos.delete(item.id)
    videos.put(video)
    clearFrames(transaction, id, state, bytes)
    return video
  })
}
