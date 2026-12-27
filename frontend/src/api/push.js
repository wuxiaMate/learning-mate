import client from './client'

export async function getPushKey() {
  const { data } = await client.get('/push/key')
  return data.data.publicKey
}

export async function savePushSubscription(subscription) {
  await client.put('/push/subscription', subscription)
}

export async function deletePushSubscription(endpoint) {
  await client.delete('/push/subscription', { data: { endpoint } })
}
