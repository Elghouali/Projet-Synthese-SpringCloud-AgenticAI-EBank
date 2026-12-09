FROM node:22-alpine AS build
WORKDIR /app
COPY package.json package-lock.json angular.json tsconfig.json tsconfig.app.json proxy.conf.json ./
COPY src ./src
RUN npm ci --no-audit --no-fund && npm run build
FROM nginx:stable-alpine
# Refresh packages from the supported Alpine repositories of the runtime image.
RUN apk upgrade --no-cache
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist/ebank-ui/browser/ /usr/share/nginx/html/
EXPOSE 80
