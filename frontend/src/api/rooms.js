import client from './client'

export const ROOM_CATEGORY_LABELS = {
  CERTIFICATE: '자격증',
  LANGUAGE: '어학',
  CIVIL_SERVICE: '공무원',
  NCS_JOB: 'NCS·취업',
  CODING: '코딩',
  SELF_GROWTH: '자기계발',
}

export async function listRooms({ category = '', query = '', joined = false } = {}, signal) {
  const response = await client.get('/rooms', {
    params: {
      category: category || undefined,
      q: query.trim() || undefined,
      joined: joined || undefined,
    },
    signal,
  })
  return response.data.data
}

export async function leaveRoom(id, participationId, signal) {
  await client.delete(`/rooms/${id}/participations/me`, { params: { participationId }, signal })
}

export async function quitRoom(id, memberId, signal) {
  await client.delete(`/rooms/${id}/members/me`, { params: { memberId }, signal })
}

export async function updateRoomSettings(id, settings, signal) {
  await client.patch(`/rooms/${id}`, settings, { signal })
}

export async function transferRoomHost(id, memberId, version, signal) {
  await client.put(`/rooms/${id}/host`, { memberId, version }, { signal })
}

export async function listRoomActivities(id, beforeId, signal) {
  const response = await client.get(`/rooms/${id}/activities`, { params: { beforeId }, signal })
  return response.data.data
}

/** 1. 방 멤버끼리 다시 매긴 누적·주간 내공 순위표를 요청하고 데이터 반환 */
export async function getRoomRanking(id, period, signal) {
  const response = await client.get(`/rooms/${id}/rankings`, { params: { period }, signal })
  return response.data.data
}

export async function getRoomNotices(id, signal) {
  const response = await client.get(`/rooms/${id}/notices`, { signal })
  return response.data.data
}

export async function createRoomNotice(id, text) {
  const response = await client.post(`/rooms/${id}/notices`, { text })
  return response.data.data
}

export async function updateRoomNoticePin(id, noticeId, pinned, version) {
  const response = await client.patch(`/rooms/${id}/notices/${noticeId}`, { pinned, version })
  return response.data.data
}

export async function deleteRoomNotice(id, noticeId, version) {
  const response = await client.delete(`/rooms/${id}/notices/${noticeId}`, { params: { version } })
  return response.data.data
}

export async function createRoomNoticeReply(id, noticeId, text) {
  const response = await client.post(`/rooms/${id}/notices/${noticeId}/replies`, { text })
  return response.data.data
}

export async function deleteRoomNoticeReply(id, noticeId, replyId) {
  const response = await client.delete(`/rooms/${id}/notices/${noticeId}/replies/${replyId}`)
  return response.data.data
}

export async function getRoomSnapshot(id, signal) {
  const response = await client.get(`/rooms/${id}`, { signal })
  return response.data.data
}

export async function getRoomEntry(id, signal) {
  const response = await client.get(`/rooms/${id}/entry`, { signal })
  return response.data.data
}

export async function updateRoomSeat(id, request, signal) {
  const response = await client.patch(`/rooms/${id}/members/me`, request, { signal })
  return response.data.data
}

export async function joinRoom(id, request, signal) {
  const response = await client.post(`/rooms/${id}/participations`, request, { signal })
  return response.data.data
}

export async function createRoom(request, signal) {
  const response = await client.post('/rooms', request, { signal })
  return response.data.data
}

export async function roomInvite(id, issue, signal) {
  const response = await client.request({
    url: '/rooms/' + id + '/invite',
    method: issue ? 'post' : 'get',
    signal,
  })
  return response.data.data
}

export async function resolveInvite(code, signal) {
  const response = await client.get('/rooms/invite', { params: { code }, signal })
  return response.data.data
}
