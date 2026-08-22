# syntax=docker/dockerfile:1.7

# ── Build stage ─────────────────────────────────────────────────────────────────
FROM node:24.18.0-bookworm-slim AS builder
ARG APP_VERSION
WORKDIR /app

RUN npm install -g pnpm@11.2.2

COPY package.json pnpm-lock.yaml* pnpm-workspace.yaml ./
RUN --mount=type=cache,target=/pnpm/store,sharing=locked \
    pnpm config set store-dir /pnpm/store \
    && pnpm install --frozen-lockfile --ignore-scripts

COPY . .
RUN --mount=type=cache,target=/pnpm/store,sharing=locked \
    pnpm config set store-dir /pnpm/store \
    && pnpm build \
    && test -f .output/server/index.mjs \
    || (echo "ERROR: pnpm build did not produce .output/server/index.mjs" && exit 1)

LABEL org.opencontainers.image.authors="Patrick Aziken <onaziken@gmail.com>"

# ── Runtime stage ───────────────────────────────────────────────────────────────
FROM node:24.18.0-alpine3.24
WORKDIR /app

COPY --from=builder --chown=65532:65532 /app/.output ./

USER 65532:65532
EXPOSE 3000
ENV HOST=0.0.0.0
ENV HOSTNAME=0.0.0.0
ENV NODE_ENV=production
ENV NUXT_PUBLIC_APP_VERSION=${APP_VERSION}
CMD ["node", "server/index.mjs"]
