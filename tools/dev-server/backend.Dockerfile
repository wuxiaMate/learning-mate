# 개발 서버용 백엔드. compose.yml에서 빌드한다.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN --mount=type=cache,target=/root/.m2 mvn -B -ntp package -Dmaven.test.skip=true

FROM eclipse-temurin:21-jre
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && useradd --create-home app
# 서버를 실행하던 PC와 같은 시간대
ENV TZ=Asia/Seoul
COPY --from=build /app/target/backend-*.jar /app.jar
USER app
EXPOSE 8080
CMD ["java", "-XX:MaxRAMPercentage=60", "-jar", "/app.jar"]
