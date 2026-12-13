import client from './client'

export async function getQuests(signal) {
  const { data } = await client.get('/quests', { signal })
  return data.data
}

export async function claimQuest(code, { periodType, periodStart, catalogVersion }) {
  const { data } = await client.post('/quests/' + encodeURIComponent(code) + '/claim', {
    periodType,
    periodStart,
    catalogVersion,
  })
  return data.data
}
