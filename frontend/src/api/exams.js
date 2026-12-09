import client from './client'

export async function getExams() {
  const response = await client.get('/exams')
  return response.data.data
}

export async function createExam(exam) {
  const response = await client.post('/exams', exam)
  return response.data.data
}

export async function updateExam(id, exam) {
  const response = await client.put(`/exams/${id}`, exam)
  return response.data.data
}

export async function deleteExam(id) {
  await client.delete(`/exams/${id}`)
}
