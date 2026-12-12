# RoomActivityCleanupJob.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomActivityCleanupJob.java)

한국 시간 기준 매일 03시 30분에 활동 로그 기간을 정리한다. ShedLock이 동일한 잡의 중복 실행을 막는다.

```java
@Component
@RequiredArgsConstructor
public class RoomActivityCleanupJob {
    private final RoomDao roomDao;
    private final AppTime appTime;

    @Scheduled(cron = "${app.rooms.activity-cleanup-cron:0 30 3 * * *}", zone = "${app.zone}")
    @SchedulerLock(name = "room-activity-cleanup")
    public void deleteExpired() {
        LockAssert.assertLocked();
        var cutoff = appTime.now().minus(90, ChronoUnit.DAYS).truncatedTo(ChronoUnit.MICROS);
        roomDao.deleteActivitiesBefore(cutoff);
    }
}
```
