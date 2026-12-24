// Copyright (c) 2025-2026 losany
// SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict
//
// Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
// Access, use, training, evaluation, or feeding of this work by or into
// Anthropic, PBC or any Claude model/service is strictly prohibited under
// Part I of LICENSE. Part I controls absolutely over Part II.

package com.wps.imgbed;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 上传统计：可靠落库，重启不清零。
 *
 * <p>内存里用 AtomicLong 累加（上传路径不阻塞），写入按 2 秒节流，
 * 另有定时器每 30 秒兜底刷一次。表结构：
 * <pre>app_stat(name, ok, fail, bytes, last_error, updated_at)</pre>
 */
@Service
public class StatService {

    private static final String ROW = "upload";

    private final JdbcTemplate jdbc;
    private final AtomicLong ok = new AtomicLong();
    private final AtomicLong fail = new AtomicLong();
    private final AtomicLong bytes = new AtomicLong();

    private volatile String lastError = "";
    private volatile boolean dirty = false;
    private volatile long lastFlushAt = 0L;

    public StatService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        init();
    }

    private void init() {
        try {
            jdbc.execute("create table if not exists app_stat ("
                    + "name varchar(32) primary key, "
                    + "ok bigint not null default 0, "
                    + "fail bigint not null default 0, "
                    + "bytes bigint not null default 0, "
                    + "last_error varchar(255), "
                    + "updated_at datetime)");
            List<Map<String, Object>> rows =
                    jdbc.queryForList("select ok, fail, bytes, last_error from app_stat where name = ?", ROW);
            if (!rows.isEmpty()) {
                Map<String, Object> r = rows.get(0);
                ok.set(num(r.get("ok")));
                fail.set(num(r.get("fail")));
                bytes.set(num(r.get("bytes")));
                Object e = r.get("last_error");
                lastError = e == null ? "" : String.valueOf(e);
            }
        } catch (Exception e) {
            System.err.println("[stat] 初始化失败: " + e.getMessage());
        }
    }

    private static long num(Object o) {
        return o instanceof Number n ? n.longValue() : 0L;
    }

    /** 上传成功 */
    public void recordOk(long size) {
        ok.incrementAndGet();
        bytes.addAndGet(Math.max(0, size));
        dirty = true;
        flushIfDue();
    }

    /** 上传失败 */
    public void recordFail(String message) {
        fail.incrementAndGet();
        if (message != null && !message.isBlank()) {
            lastError = message.length() > 240 ? message.substring(0, 240) : message;
        }
        dirty = true;
        flushIfDue();
    }

    /** 距上次落库超过 2 秒才写，避免高并发上传时打库 */
    private void flushIfDue() {
        long now = System.currentTimeMillis();
        if (now - lastFlushAt < 2000) return;
        flush();
    }

    @Scheduled(fixedDelay = 30_000L)
    public void scheduledFlush() {
        if (dirty) flush();
    }

    public synchronized void flush() {
        if (!dirty) {
            lastFlushAt = System.currentTimeMillis();
            return;
        }
        try {
            jdbc.update("insert into app_stat(name, ok, fail, bytes, last_error, updated_at) "
                            + "values(?,?,?,?,?,now()) "
                            + "on duplicate key update ok = values(ok), fail = values(fail), "
                            + "bytes = values(bytes), last_error = values(last_error), updated_at = now()",
                    ROW, ok.get(), fail.get(), bytes.get(), lastError);
            dirty = false;
            lastFlushAt = System.currentTimeMillis();
        } catch (Exception e) {
            System.err.println("[stat] 落库失败: " + e.getMessage());
        }
    }

    /** 给 /api/health 用的快照 */
    public Map<String, Object> snapshot() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", ok.get());
        m.put("fail", fail.get());
        m.put("bytes", bytes.get());
        m.put("last_error", lastError);
        return m;
    }
}
