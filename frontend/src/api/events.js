import client from './client'

export async function getEvents(from, to, signal) {
  const { data } = await client.get('/events', { params: { from, to }, signal })
  return data.data
}

export async function createEvent(body) {
  const { data } = await client.post('/events', body)
  return data.data
}

export async function updateEvent(id, scope, body) {
  const { data } = await client.put('/events/' + id, body, { params: { scope } })
  return data.data
}

export async function deleteEvent(id, scope, version) {
  await client.delete('/events/' + id, { params: { scope, version } })
}
