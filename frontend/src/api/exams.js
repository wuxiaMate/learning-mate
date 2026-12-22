import client from './client'

export async function getExams(options) {
  const response = await client.get('/exams', options)
  return response.data.data
}

export async function createExam(exam, options) {
  const response = await client.post('/exams', exam, options)
  return response.data.data
}

export async function updateExam(id, exam) {
  const response = await client.put(`/exams/${id}`, exam)
  return response.data.data
}

export async function deleteExam(id) {
  await client.delete(`/exams/${id}`)
}
