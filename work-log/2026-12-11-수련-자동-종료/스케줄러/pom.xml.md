# pom.xml

ShedLock의 Spring 연동과 JDBC 잠금 공급자를 추가한다. [원본 파일](../../../backend/pom.xml)

```xml
<!-- 수정 -->
<shedlock.version>7.12.0</shedlock.version>

<!-- ... 기존 구현 생략 -->

<!-- 수정 -->
<groupId>net.javacrumbs.shedlock</groupId>
			<artifactId>shedlock-spring</artifactId>
			<version>${shedlock.version}</version>
		</dependency>
		<dependency>
			<groupId>net.javacrumbs.shedlock</groupId>
			<artifactId>shedlock-provider-jdbc-template</artifactId>
			<version>${shedlock.version}</version>
		</dependency>
```
