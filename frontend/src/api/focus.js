import client from './client'

export async function startFocusSession({mode, goal, startedAt}){
    const response = await client.post('/sessions', {
        mode, goal, startedAt
    })

    return response.data.data
}