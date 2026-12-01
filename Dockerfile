# Image du frontend construite depuis la racine du depot (deploiement de l'equipe).
# Identique a frontend/Dockerfile, mais avec la racine pour contexte de build.
FROM node:20-alpine AS build
WORKDIR /app
COPY frontend/package.json frontend/package-lock.json ./
ARG NPM_REGISTRY=https://registry.npmjs.org/
RUN npm ci --include=dev --no-audit --no-fund --registry="${NPM_REGISTRY}"
COPY frontend/ ./
RUN npm run build

FROM nginx:1.27-alpine
# Tout le trafic /api passe par l'API Gateway ; en deploiement sans Gateway,
# ces variables peuvent pointer directement sur chaque service.
ENV API_UPSTREAM=http://api-gateway:8080
ENV AUTH_API_UPSTREAM=http://api-gateway:8080
ENV COURSE_API_UPSTREAM=http://api-gateway:8080
ENV ENROLLMENT_API_UPSTREAM=http://api-gateway:8080
ENV NGINX_ENTRYPOINT_LOCAL_RESOLVERS=1

COPY frontend/nginx.conf.template /etc/nginx/templates/default.conf.template
# Routes du Course Service et de l'Enrollment Service (incluses par nginx.conf.template)
COPY frontend/nginx/locations/ /etc/nginx/templates/locations/
COPY --from=build /app/dist /usr/share/nginx/html

EXPOSE 80
HEALTHCHECK --interval=15s --timeout=3s --start-period=10s \
  CMD wget -qO- http://127.0.0.1/healthz >/dev/null || exit 1
