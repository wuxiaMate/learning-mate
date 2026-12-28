# 개발 서버용 화면. compose.yml에서 빌드한다. server는 이 폴더를 가리킨다.
FROM node:24-slim AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci
COPY . .
ARG APP_VERSION
# development로 빌드해야 테스트 계정 입장 버튼이 남는다. (tools/phone-tunnel.ps1과 같은 방식)
RUN NODE_ENV=development VITE_APP_VERSION=dev-$APP_VERSION VITE_DEV_SERVER_VERSION=$APP_VERSION \
    npx vite build --mode development --assetsInlineLimit 60000 --logLevel error \
    && echo "$APP_VERSION" > dist/version.txt

FROM caddy:2-alpine
COPY --from=server Caddyfile /etc/caddy/Caddyfile
COPY --from=build /app/dist /srv
