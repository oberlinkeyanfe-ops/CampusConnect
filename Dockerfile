FROM node:20-alpine AS build

WORKDIR /app

COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci --no-audit --no-fund

COPY frontend/ ./
RUN npm run build

FROM nginx:1.27-alpine

ENV API_UPSTREAM=http://student-service:8082
ENV AUTH_API_UPSTREAM=http://auth-service:8081
ENV COURSE_API_UPSTREAM=http://course-service:8085
ENV ENROLLMENT_API_UPSTREAM=http://enrollment-service:8086
ENV NGINX_ENTRYPOINT_LOCAL_RESOLVERS=1

COPY frontend/nginx.conf.template /etc/nginx/templates/default.conf.template
COPY --from=build /app/dist /usr/share/nginx/html

EXPOSE 80

HEALTHCHECK --interval=15s --timeout=3s --start-period=10s \
  CMD wget -qO- http://127.0.0.1/healthz >/dev/null || exit 1
