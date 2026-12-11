import { version } from '../../package.json'
import client from './client'

const DEVICE_KEY = 'learning-mate-client-device-id'
const PENDING_PREFIX = 'learning-mate-pending-session:'

export function getClientDeviceId() {
  const stored = localStorage.getItem(DEVICE_KEY)
  if (stored) return stored

  const id = crypto.randomUUID()
  localStorage.setItem(DEVICE_KEY, id)
  return id
}

function clientPlatform() {
  const { userAgent, userAgentData, maxTouchPoints } = navigator
  const mobile =
    userAgentData?.mobile ||
    /Android|iPhone|iPad|iPod|Mobile/i.test(userAgent) ||
    (/Macintosh/i.test(userAgent) && maxTouchPoints > 1)
  return mobile ? 'MOBILE_WEB' : 'PC_WEB'
}

export function prepareSessionStart(owner, fields) {
  const key = PENDING_PREFIX + owner
  const deviceId = getClientDeviceId()
  const pending = JSON.parse(localStorage.getItem(key))
  if (
    pending?.clientDeviceId === deviceId &&
    Object.entries(fields).every(([name, value]) => pending[name] === value)
  ) {
    return pending
  }

  const request = {
    ...fields,
    clientKey: crypto.randomUUID(),
    clientDeviceId: deviceId,
    clientPlatform: clientPlatform(),
    clientAppVersion: import.meta.env.VITE_APP_VERSION || version,
    startedAt: new Date().toISOString(),
  }
  localStorage.setItem(key, JSON.stringify(request))
  return request
}

export function clearSessionStart(owner, request) {
  const key = PENDING_PREFIX + owner
  const pending = JSON.parse(localStorage.getItem(key))
  if (pending?.clientKey === request.clientKey) localStorage.removeItem(key)
}

export async function startFocusSession(request) {
  const response = await client.post('/sessions', request, { timeout: 10000 })
  return response.data.data
}

export async function getActiveFocusSession() {
  const response = await client.get('/sessions/active', {
    params: { clientDeviceId: getClientDeviceId() },
    timeout: 10000,
  })
  return response.data.data
}

export async function getAutoEndedFocusSession(sessionId) {
  const response = await client.get('/sessions/' + sessionId + '/recovery-result', {
    timeout: 10000,
  })
  return response.data.data
}

export async function endFocusSessionFromOtherDevice(sessionId) {
  const response = await client.post(
    '/sessions/' + sessionId + '/end-from-other-device',
    { clientDeviceId: getClientDeviceId() },
    { timeout: 10000 },
  )
  return response.data.data
}

export async function endFocusSession(sessionId, endedAt) {
  const response = await client.post(
    '/sessions/' + sessionId + '/end',
    { clientDeviceId: getClientDeviceId(), endedAt },
    { timeout: 10000 },
  )
  return response.data.data
}
