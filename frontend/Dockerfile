FROM node:20-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
ARG NPM_REGISTRY=https://registry.npmjs.org/
ARG NPM_REGISTRY=https://registry.npmjs.org/
RUN npm ci --include=dev --no-audit --no-fund --registry="${NPM_REGISTRY}"
COPY . .
RUN npm run build

FROM nginx:1.27-alpine
ENV API_UPSTREAM=http://student-service:8082
ENV AUTH_API_UPSTREAM=http://auth-service:8081
ENV COURSE_API_UPSTREAM=http://course-service:8085
ENV ENROLLMENT_API_UPSTREAM=http://enrollment-service:8086
ENV NGINX_ENTRYPOINT_LOCAL_RESOLVERS=1
COPY nginx.conf.template /etc/nginx/templates/default.conf.template
# Routes du Course Service et de l'Enrollment Service (incluses par nginx.conf.template)
COPY nginx/locations/ /etc/nginx/templates/locations/
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 80
HEALTHCHECK --interval=15s --timeout=3s CMD wget -qO- http://127.0.0.1/ >/dev/null || exit 1
