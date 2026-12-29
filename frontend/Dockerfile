# syntax=docker/dockerfile:1
#
# The proxy of the system, with the front inside. Two stages: Node builds, nginx only serves the result.
# The nginx configuration is NOT copied: compose mounts the files of deploy/nginx/, so it changes without a build.

# ---------- Stage 1: build ----------
# The Node version is the one of .nvmrc. Debian variant on purpose, never Alpine (same choice as the backend).
FROM node:26.15.1-trixie-slim AS build
WORKDIR /build

# Layer of dependencies first: it only goes again when the lock file changes (cache).
# .npmrc turns the install scripts of dependencies off (see docs/SEGURANCA.md).
COPY .npmrc package.json package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci --no-fund

COPY index.html tsconfig.json vite.config.ts ./
COPY public public
COPY src src
RUN npm run build

# ---------- Stage 2: run ----------
# The only place with the nginx version: compose builds this image and the CI runs "nginx -t" inside it
FROM nginx:1.30.9

# Without the welcome pages of the image: only what the build produced is served
RUN rm -rf /usr/share/nginx/html
COPY --from=build /build/dist /usr/share/nginx/html
