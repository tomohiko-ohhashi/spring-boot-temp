# syntax=docker/dockerfile:1

# ---- dependencies ----------------------------------------------------------
FROM node:26-alpine AS deps
WORKDIR /app
COPY package.json package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci

# ---- build ---------------------------------------------------------------
FROM node:26-alpine AS build
WORKDIR /app
ENV NEXT_TELEMETRY_DISABLED=1
COPY --from=deps /app/node_modules ./node_modules
COPY . .
RUN npm run build

# ---- runtime: standalone server only (no node_modules tree) ---------------
FROM node:26-alpine AS runtime
# Take operating system fixes released since the base image was built, and drop the package
# managers: the server only needs node, and npm's own dependencies are what scanners flag.
RUN apk upgrade --no-cache \
 && rm -rf /usr/local/lib/node_modules/npm /usr/local/lib/node_modules/corepack /opt/yarn-* \
      /usr/local/bin/npm /usr/local/bin/npx /usr/local/bin/corepack /usr/local/bin/yarn \
      /usr/local/bin/yarnpkg
WORKDIR /app
ENV NODE_ENV=production \
    NEXT_TELEMETRY_DISABLED=1 \
    PORT=3000 \
    HOSTNAME=0.0.0.0
COPY --from=build --chown=node:node /app/.next/standalone ./
COPY --from=build --chown=node:node /app/.next/static ./.next/static
# The standalone output leaves public/ out (sw.js for Web Push lives there).
COPY --from=build --chown=node:node /app/public ./public
USER node
EXPOSE 3000
# BACKEND_URL (e.g. http://backend:8080) is read at request time by src/proxy.ts.
CMD ["node", "server.js"]
