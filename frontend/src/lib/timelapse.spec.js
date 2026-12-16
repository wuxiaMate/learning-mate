import { describe, expect, it } from 'vitest'
import { videosToRemove } from './timelapse'

const video = (id, savedAt, size) => ({ id, savedAt, blob: { size } })

describe('타임랩스 보관 한도', () => {
  it('등록할 영상까지 포함해 10개가 넘으면 가장 오래된 영상부터 제거해요', () => {
    const videos = Array.from({ length: 10 }, (_, i) => video(String(i), i, 1)).reverse()
    expect(videosToRemove(videos, 1).map(({ id }) => id)).toEqual(['0'])
    expect(videosToRemove(videos.slice(0, 9), 1)).toEqual([])
  })

  it('10개가 되기 전에도 500MB를 넘으면 필요한 만큼 오래된 영상을 제거해요', () => {
    const videos = [video('old', 1, 100_000_000), video('recent', 2, 300_000_000)]
    expect(videosToRemove(videos, 100_000_000)).toEqual([])
    expect(videosToRemove(videos, 150_000_000).map(({ id }) => id)).toEqual(['old'])
  })
})
