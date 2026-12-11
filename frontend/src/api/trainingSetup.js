import client from './client'

export async function getTrainingSetup(kind) {
  const response = await client.get('/users/me/training-setup/' + kind, { timeout: 5000 })
  return response.data.data
}

export async function saveTrainingSetup(kind, data) {
  const response = await client.put('/users/me/training-setup/' + kind, data, { timeout: 5000 })
  return response.data.data
}
