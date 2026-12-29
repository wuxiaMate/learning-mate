# 실서비스용 화면. compose.yml에서 빌드한다. server는 이 폴더를 가리킨다.
# 기본(production) 방식으로 빌드하므로 카메라 건너뛰기가 빠진다. 테스트 계정 입장 버튼은 팀 전용일 때만 넣는다.
FROM node:24-slim AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci
COPY . .
ARG TEST_LOGIN
RUN VITE_TEST_LOGIN=$TEST_LOGIN npm run build

FROM caddy:2-alpine
COPY --from=server Caddyfile /etc/caddy/Caddyfile
COPY --from=server team.html /team/team.html
COPY --from=build /app/dist /srv
