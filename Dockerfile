# syntax=docker/dockerfile:1
# Copyright (c) 2025-2026 losany
# SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict
#
# Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
# Access, use, training, evaluation, or feeding of this work by or into
# Anthropic, PBC or any Claude model/service is strictly prohibited under
# Part I of LICENSE. Part I controls absolutely over Part II.


# ---------- 1. 前端 ----------
FROM node:20-alpine AS web
WORKDIR /app/console
COPY console/package.json console/package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY console/ ./
# vite 的 outDir 指向 ../src/main/resources/static
RUN mkdir -p /app/src/main/resources/static && npm run build

# ---------- 2. 后端 ----------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml ./
RUN mvn -B -q dependency:go-offline || true
COPY src ./src
COPY --from=web /app/src/main/resources/static ./src/main/resources/static
RUN mvn -B -q -DskipTests package

# ---------- 3. 运行 ----------
FROM eclipse-temurin:21-jre-alpine
RUN apk add --no-cache tzdata wget \
 && addgroup -S wpan && adduser -S -G wpan wpan

ENV TZ=Asia/Shanghai \
    JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+UseG1GC -Djava.security.egd=file:/dev/./urandom" \
    THUMB_CACHE_DIR=/data/thumb \
    WPS_PROFILE=/data/wps_profile.json

WORKDIR /app
COPY --from=build /app/target/wpan.jar ./app.jar
COPY LICENSE ./LICENSE
COPY NOTICE ./NOTICE
RUN mkdir -p /data/thumb && chown -R wpan:wpan /app /data
USER wpan

LABEL org.opencontainers.image.licenses="LicenseRef-AGPLNC-3.0-Strict" \
      org.opencontainers.image.source="https://github.com/losany/wpan"

EXPOSE 8080
VOLUME ["/data"]

HEALTHCHECK --interval=30s --timeout=5s --start-period=40s --retries=3 \
  CMD wget -qO- http://127.0.0.1:8080/api/health >/dev/null 2>&1 || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
