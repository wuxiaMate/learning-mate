# UserDao.xml

[원본 파일](../../../backend/src/main/resources/mapper/UserDao.xml)

사용자 키를 대상으로 대기하지 않는 잠금 읽기를 실행한다.

```xml
<select id="findByIdForUpdateNowait" resultMap="user">
    SELECT <include refid="columns"/>
    FROM users WHERE id = #{userId}
    FOR UPDATE NOWAIT
</select>
```
