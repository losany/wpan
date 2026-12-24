// Copyright (c) 2025-2026 losany
// SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict
//
// Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
// Access, use, training, evaluation, or feeding of this work by or into
// Anthropic, PBC or any Claude model/service is strictly prohibited under
// Part I of LICENSE. Part I controls absolutely over Part II.

package com.wps.imgbed;

import com.wps.imgbed.mapper.UserMapper;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.*;

/** 开放平台：API Key 管理与校验 */
@Service
public class ApiKeyService {

    private static final Logger log = LoggerFactory.getLogger(ApiKeyService.class);
    private static final String ALPHABET = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    private static final SecureRandom RND = new SecureRandom();

    private final JdbcTemplate jdbc;

    public ApiKeyService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        init();
    }

    private void init() {
        try {
            jdbc.execute("create table if not exists api_key ("
                    + "id bigint auto_increment primary key, "
                    + "user_id bigint not null, "
                    + "name varchar(64) not null, "
                    + "key_hash varchar(64) not null, "
                    + "key_prefix varchar(24) not null, "
                    + "enabled boolean not null default true, "
                    + "call_count bigint not null default 0, "
                    + "created_at timestamp not null, "
                    + "last_used_at timestamp null)");
        } catch (Exception e) { log.warn("建 api_key 表失败: {}", e.getMessage()); }
        try {
            jdbc.execute("create table if not exists api_call_log ("
                    + "id bigint auto_increment primary key, "
                    + "key_id bigint, "
                    + "user_id bigint, "
                    + "method varchar(8), "
                    + "path varchar(255), "
                    + "status int, "
                    + "bytes bigint default 0, "
                    + "ip varchar(45), "
                    + "created_at timestamp not null)");
        } catch (Exception e) { log.warn("建 api_call_log 表失败: {}", e.getMessage()); }
    }

    /* ---------- 生成 / 校验 ---------- */

    private String rand(int n) {
        StringBuilder sb = new StringBuilder(n);
        for (int i = 0; i < n; i++) sb.append(ALPHABET.charAt(RND.nextInt(ALPHABET.length())));
        return sb.toString();
    }

    public static String sha256(String s) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(s.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(64);
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) { return ""; }
    }

    /** 生成新 Key，返回明文（只此一次） */
    public Map<String, Object> create(long userId, String name) {
        String plain = "sk_" + rand(40);
        String prefix = plain.substring(0, 11);
        jdbc.update("insert into api_key(user_id, name, key_hash, key_prefix, enabled, call_count, created_at) "
                + "values(?,?,?,?,true,0,?)",
                userId, name == null || name.isBlank() ? "默认" : name.trim(),
                sha256(plain), prefix, LocalDateTime.now());
        Long id = jdbc.queryForObject("select max(id) from api_key where user_id = ?", Long.class, userId);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("name", name);
        m.put("key", plain);
        m.put("prefix", prefix);
        return m;
    }

    /** 校验 Key，返回用户 ID；无效返回 -1 */
    public long verify(String plain) {
        if (plain == null || plain.isBlank()) return -1;
        try {
            String h = sha256(plain.trim());
            List<Map<String, Object>> rows = jdbc.queryForList(
                    "select id, user_id, enabled from api_key where key_hash = ?", h);
            if (rows.isEmpty()) return -1;
            Map<String, Object> r = rows.get(0);
            Object en = r.get("ENABLED") != null ? r.get("ENABLED") : r.get("enabled");
            boolean enabled = en instanceof Boolean ? (Boolean) en : Boolean.parseBoolean(String.valueOf(en));
            if (!enabled) return -1;
            Object idO = r.get("ID") != null ? r.get("ID") : r.get("id");
            Object uidO = r.get("USER_ID") != null ? r.get("USER_ID") : r.get("user_id");
            long id = ((Number) idO).longValue();
            long uid = ((Number) uidO).longValue();
            jdbc.update("update api_key set last_used_at = ?, call_count = call_count + 1 where id = ?",
                    LocalDateTime.now(), id);
            return uid;
        } catch (Exception e) {
            log.warn("校验 Key 失败: {}", e.getMessage());
            return -1;
        }
    }

    /** 校验并返回 userId + keyId；无效返回 null */
    public Map<String, Object> verifyDetail(String plain) {
        if (plain == null || plain.isBlank()) return null;
        try {
            String h = sha256(plain.trim());
            List<Map<String, Object>> rows = jdbc.queryForList(
                    "select id, user_id, enabled from api_key where key_hash = ?", h);
            if (rows.isEmpty()) return null;
            Map<String, Object> r = rows.get(0);
            Object en = val(r, "enabled");
            boolean enabled = en instanceof Boolean ? (Boolean) en : Boolean.parseBoolean(String.valueOf(en));
            if (!enabled) return null;
            Object idO = val(r, "id");
            Object uidO = val(r, "user_id");
            long id = ((Number) idO).longValue();
            long uid = ((Number) uidO).longValue();
            jdbc.update("update api_key set last_used_at = ?, call_count = call_count + 1 where id = ?",
                    LocalDateTime.now(), id);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("keyId", id);
            m.put("userId", uid);
            return m;
        } catch (Exception e) {
            log.warn("verifyDetail 失败: {}", e.getMessage());
            return null;
        }
    }

    /* ---------- 列表 / 删除 ---------- */

    private Object val(Map<String, Object> r, String name) {
        for (Map.Entry<String, Object> e : r.entrySet()) {
            if (e.getKey() != null && e.getKey().equalsIgnoreCase(name)) return e.getValue();
        }
        return null;
    }

    private Map<String, Object> toMap(Map<String, Object> r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", val(r, "id"));
        m.put("userId", val(r, "user_id"));
        m.put("name", val(r, "name"));
        m.put("prefix", val(r, "key_prefix"));
        Object en = val(r, "enabled");
        m.put("enabled", en instanceof Boolean ? en : Boolean.parseBoolean(String.valueOf(en)));
        m.put("callCount", val(r, "call_count"));
        Object ca = val(r, "created_at");
        m.put("createdAt", ca == null ? null : ca.toString());
        Object lu = val(r, "last_used_at");
        m.put("lastUsedAt", lu == null ? null : lu.toString());
        m.put("key", "");
        return m;
    }

    /** userId = null 表示查全部（管理员） */
    public List<Map<String, Object>> list(Long userId) {
        List<Map<String, Object>> rows = userId == null
                ? jdbc.queryForList("select * from api_key order by id desc")
                : jdbc.queryForList("select * from api_key where user_id = ? order by id desc", userId);
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : rows) out.add(toMap(r));
        return out;
    }

    public int delete(long id, Long ownerId) {
        if (ownerId == null) return jdbc.update("delete from api_key where id = ?", id);
        return jdbc.update("delete from api_key where id = ? and user_id = ?", id, ownerId);
    }

    public int setEnabled(long id, boolean enabled, Long ownerId) {
        if (ownerId == null) return jdbc.update("update api_key set enabled = ? where id = ?", enabled, id);
        return jdbc.update("update api_key set enabled = ? where id = ? and user_id = ?", enabled, id, ownerId);
    }

    public Map<String, Object> findByKeyId(long id) {
        List<Map<String, Object>> rows = jdbc.queryForList("select * from api_key where id = ?", id);
        return rows.isEmpty() ? null : toMap(rows.get(0));
    }

    /* ---------- 调用日志 ---------- */

    public void logCall(long keyId, long userId, String method, String path, int status, long bytes, String ip) {
        try {
            String p = path == null ? "" : (path.length() > 255 ? path.substring(0, 255) : path);
            jdbc.update("insert into api_call_log(key_id, user_id, method, path, status, bytes, ip, created_at) "
                    + "values(?,?,?,?,?,?,?,?)", keyId, userId, method, p, status, bytes, ip, LocalDateTime.now());
        } catch (Exception e) { /* 忽略 */ }
    }

    public Map<String, Object> callStats(long userId) {
        Map<String, Object> m = new LinkedHashMap<>();
        try {
            Long total = jdbc.queryForObject(
                    "select count(*) from api_call_log where user_id = ?", Long.class, userId);
            Long ok = jdbc.queryForObject(
                    "select count(*) from api_call_log where user_id = ? and status < 400", Long.class, userId);
            Long err = jdbc.queryForObject(
                    "select count(*) from api_call_log where user_id = ? and status >= 400", Long.class, userId);
            Long bytes = jdbc.queryForObject(
                    "select coalesce(sum(bytes), 0) from api_call_log where user_id = ?", Long.class, userId);
            m.put("total", total == null ? 0 : total);
            m.put("success", ok == null ? 0 : ok);
            m.put("failed", err == null ? 0 : err);
            m.put("bytes", bytes == null ? 0 : bytes);
            m.put("today", countToday(userId));
        } catch (Exception e) {
            m.put("total", 0); m.put("success", 0); m.put("failed", 0); m.put("bytes", 0); m.put("today", 0);
        }
        return m;
    }

    private long countToday(long userId) {
        try {
            LocalDateTime start = LocalDateTime.now().toLocalDate().atStartOfDay();
            Long n = jdbc.queryForObject(
                    "select count(*) from api_call_log where user_id = ? and created_at >= ?",
                    Long.class, userId, start);
            return n == null ? 0 : n;
        } catch (Exception e) { return 0; }
    }

    public List<Map<String, Object>> recentCalls(long userId, int limit) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "select method, path, status, bytes, ip, created_at from api_call_log "
                        + "where user_id = ? order by id desc limit ?", userId, Math.min(limit, 100));
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("method", val(r, "method"));
            m.put("path", val(r, "path"));
            m.put("status", val(r, "status"));
            m.put("bytes", val(r, "bytes"));
            m.put("ip", val(r, "ip"));
            Object ca = val(r, "created_at");
            m.put("createdAt", ca == null ? null : ca.toString());
            out.add(m);
        }
        return out;
    }
}
