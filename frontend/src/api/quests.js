import client from './client'

export async function getQuests(signal) {
  const { data } = await client.get('/quests', { signal })
  return data.data
}
