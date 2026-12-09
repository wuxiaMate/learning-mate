import client from './client'

export async function getSubjects() {
  const response = await client.get('/subjects')
  return response.data.data
}

export async function resolveSubject(name) {
  const response = await client.post('/subjects/resolve', { name })
  return response.data.data
}

export async function createSubject(subject) {
  const response = await client.post('/subjects', subject)
  return response.data.data
}

export async function updateSubject(id, subject) {
  const response = await client.put(`/subjects/${id}`, subject)
  return response.data.data
}

export async function deleteSubject(id) {
  await client.delete(`/subjects/${id}`)
}
