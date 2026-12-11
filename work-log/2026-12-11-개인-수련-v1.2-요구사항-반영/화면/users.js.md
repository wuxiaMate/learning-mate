# users.js

로그인 계정의 탈퇴 API를 호출한다. [원본 파일](../../../frontend/src/api/users.js)

```javascript
// 추가 또는 수정
  const res = await client.patch('/users/me/nickname', { nickname })
  return res.data.data
}

export async function withdrawAccount() {
  await client.delete('/users/me')
}

export async function getDailyGoals() {
  const res = await client.get('/users/me/daily-goals')
  return res.data.data
}
```
