import client from './client'

export async function getPlan(id, signal) {
  const response = await client.get('/plans/' + id, { signal })
  return response.data.data
}

export async function getNextPlan(after, signal) {
  const response = await client.get('/plans/next', { params: { after }, signal })
  return response.data.data
}

export async function getSchedule(from, to, signal) {
  const response = await client.get('/plans/schedule', { params: { from, to }, signal })
  return response.data.data
}

export async function savePlan(id, body) {
  const response = id ? await client.put(`/plans/${id}`, body) : await client.post('/plans', body)
  return response.data.data
}

export async function deletePlan({ id, version, afterPlanId }) {
  const path = afterPlanId ? `/plans/series/${id}/after/${afterPlanId}` : `/plans/${id}`
  const response = await client.delete(path, { params: { version } })
  return afterPlanId ? response.data.data.deletedPlanIds : [id]
}

export async function getPlanSeries(id) {
  const response = await client.get(`/plans/series/${id}`)
  return response.data.data
}

export async function savePlanSeries(id, body) {
  const response = id
    ? await client.put(`/plans/series/${id}`, body)
    : await client.post('/plans/series', body)
  return response.data.data
}
