import { searchRecords } from '@/api/records'
import { listTimelapses } from './timelapse'

// The server only applies its usual record filters. Video availability is
// intersected by session ID on this browser, before counting or paging dates.
export async function searchTimelapseDays(params, signal) {
  const { year, month, sort, page, ...criteria } = params
  const prefix = month ? year + '-' + month + '-' : year + '-'
  const videos = (await listTimelapses()).filter(({ date }) => date.startsWith(prefix))
  const dates = [...new Set(videos.map(({ date }) => date))].sort()
  if (sort !== 'OLDEST') dates.reverse()
  const ids = new Set(videos.map(({ id }) => id))
  const matches = await Promise.all(
    dates.map(async (date) => {
      const rows = (await searchRecords({ ...criteria, year, month, date }, signal)).filter(
        ({ id }) => ids.has(id),
      )
      return {
        date,
        rows,
        sessionCount: rows.length,
        focusSeconds: rows.reduce((sum, row) => sum + row.focusSeconds, 0),
      }
    }),
  )
  const matchingDays = matches.filter(({ sessionCount }) => sessionCount > 0)
  const size = month ? Math.max(matchingDays.length, 1) : 10
  return {
    days: matchingDays.slice(page * size, (page + 1) * size),
    totalDays: matchingDays.length,
    page,
    size,
  }
}
