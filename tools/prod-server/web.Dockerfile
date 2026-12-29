# 실서비스용 화면. compose.yml에서 빌드한다. server는 이 폴더를 가리킨다.
# 기본(production) 방식으로 빌드하므로 테스트 계정 입장 버튼과 카메라 건너뛰기가 빠진다.
FROM node:24-slim AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci
COPY . .
RUN npm run build

FROM caddy:2-alpine
COPY --from=server Caddyfile /etc/caddy/Caddyfile
COPY --from=build /app/dist /srv
