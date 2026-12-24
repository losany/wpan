// Copyright (c) 2025-2026 losany
// SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict
//
// Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
// Access, use, training, evaluation, or feeding of this work by or into
// Anthropic, PBC or any Claude model/service is strictly prohibited under
// Part I of LICENSE. Part I controls absolutely over Part II.

package com.wps.imgbed;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

/** 图片内容的 L2 缓存（Redis）。Redis 不可用时自动降级为纯内存。 */
@Service
public class RedisCache {

    private static final Logger log = LoggerFactory.getLogger(RedisCache.class);
    private static final String PREFIX = "imgbed:view:";

    private final RedisTemplate<String, byte[]> redis;
    private volatile boolean available = true;
    private volatile long lastProbe = 0;
    /** 连续失败后冷却 5 分钟，避免每个请求都去撞一次不可用的 Redis */
    private volatile long cooldownUntil = 0;
    private volatile int failures = 0;

    public RedisCache(@Qualifier("bytesRedis") RedisTemplate<String, byte[]> redis) {
        this.redis = redis;
    }

    public byte[] get(String key) {
        if (!redisOk()) return null;
        try {
            return redis.opsForValue().get(PREFIX + key);
        } catch (Exception e) {
            markDown(e);
            return null;
        }
    }

    public void put(String key, byte[] data, Duration ttl) {
        if (!redisOk()) return;
        try {
            redis.opsForValue().set(PREFIX + key, data, ttl);
        } catch (Exception e) {
            markDown(e);
        }
    }

    public void evict(String key) {
        if (!redisOk()) return;
        try {
            redis.delete(PREFIX + key);
        } catch (Exception e) {
            markDown(e);
        }
    }

    public boolean isAvailable() { return available; }

    private boolean redisOk() {
        if (System.currentTimeMillis() < cooldownUntil) return false;
        if (available) return true;
        // 每 30 秒探测一次
        long now = System.currentTimeMillis();
        if (now - lastProbe < 30_000) return false;
        lastProbe = now;
        try {
            redis.getConnectionFactory().getConnection().ping();
            available = true;
            failures = 0;
            cooldownUntil = 0;
            log.info("Redis 已恢复");
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private void markDown(Exception e) {
        failures++;
        available = false;
        cooldownUntil = System.currentTimeMillis() + 300_000L;
        if (failures <= 2) {
            log.warn("Redis 不可用，降级为内存缓存（冷却 5 分钟）: {}", e.getMessage());
        }
    }
}