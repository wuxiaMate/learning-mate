# RoomInactiveHostJob.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomInactiveHostJob.java)

한국 시간 기준 매일 03시 40분에 장기 미접속 방장의 방을 찾는다. 무작위 순서의 후보를 검증해 위임하고 접속 중인 멤버에게 알린다.

```java
public class RoomInactiveHostJob {
    @Scheduled(cron = "${app.rooms.inactive-host-cron:0 40 3 * * *}", zone = "${app.zone}")
    @SchedulerLock(name = "room-inactive-host")
    public void delegate() {
        LockAssert.assertLocked();
        var cutoff = appTime.now().minus(30, ChronoUnit.DAYS).truncatedTo(ChronoUnit.MICROS);
        for (var roomId : roomDao.findInactiveHostRooms(cutoff)) {
            try {
                for (var candidate : roomDao.findRecentHostCandidates(roomId, cutoff)) {
                    if (administration.delegateInactiveHost(roomId, candidate, cutoff)) {
                        signals.notifyChanged(roomId);
                        break;
                    }
                }
            } catch (RuntimeException cause) {
                log.error("미접속 방장 위임 실패 (roomId={})", roomId, cause);
            }
        }
    }
}
```
