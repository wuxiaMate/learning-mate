// 일정 알림 전용 서비스 워커. 화면 파일은 저장하지 않는다.

/** 1. 서버가 보낸 알림을 표시, 같은 일정의 알림은 하나로 합침 */
self.addEventListener('push', (event) => {
  const { title = '화산열공', body, tag, date } = event.data?.json() ?? {}
  event.waitUntil(
    self.registration.showNotification(title, {
      body,
      tag,
      icon: '/icon-192.png',
      badge: '/icon-192.png',
      data: { date },
    }),
  )
})

/** 1. 열려 있는 앱이 있으면 그 화면에서, 없으면 새로 열어 그날 일정 표시 */
self.addEventListener('notificationclick', (event) => {
  event.notification.close()
  const { date } = event.notification.data ?? {}
  event.waitUntil(
    (async () => {
      const [app] = await self.clients.matchAll({ type: 'window', includeUncontrolled: true })
      if (!app) return self.clients.openWindow(date ? '/?date=' + date : '/')
      if (date) app.postMessage({ type: 'open-date', date })
      return app.focus()
    })(),
  )
})
