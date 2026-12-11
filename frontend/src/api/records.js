import client from './client'

export async function getRecord(id, signal) {
  const { data } = await client.get('/records/' + id, { signal })
  return data.data
}

export async function editRecord(id, fields) {
  const { data } = await client.patch('/records/' + id, fields)
  return data.data
}

export async function getRecordCalendar(month, signal) {
  const { data } = await client.get('/records/calendar', { params: { month }, signal })
  return data.data
}

export async function searchRecordDates(params, signal) {
  const { data } = await client.get('/records/search/dates', { params, signal })
  return data.data
}

export async function searchRecords(params, signal) {
  const { data } = await client.get('/records/search', { params, signal })
  return data.data
}

export async function getRecords(date, signal) {
  const { data } = await client.get('/records', { params: { date }, signal })
  return data.data
}
