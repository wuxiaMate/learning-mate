import client from './client'

export async function getRecord(id, signal) {
  const { data } = await client.get('/records/' + id, { signal })
  return data.data
}

export async function editRecord(id, fields) {
  const { data } = await client.patch('/records/' + id, fields)
  return data.data
}

export async function getRecords(date, signal) {
  const { data } = await client.get('/records', { params: { date }, signal })
  return data.data
}
