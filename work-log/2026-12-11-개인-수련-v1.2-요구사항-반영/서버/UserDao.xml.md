# UserDao.xml

탈퇴 계정으로 색인된 Spring Session을 삭제한다. [원본 파일](../../../backend/src/main/resources/mapper/UserDao.xml)

```xml
<mapper namespace="com.wuxiamate.user.dao.UserDao">

<!-- ... 기존 구현 생략 -->

<!-- 수정 -->
		SET status = #{user.status}, withdrawn_at = #{user.withdrawnAt,jdbcType=TIMESTAMP}, updated_at = #{now}
		WHERE id = #{user.id}
	</update>

	<delete id="deleteLoginSessions">
		DELETE FROM SPRING_SESSION WHERE PRINCIPAL_NAME = #{userId}
	</delete>

	<delete id="deleteById">
		DELETE FROM users WHERE id = #{userId}
	</delete>
```
