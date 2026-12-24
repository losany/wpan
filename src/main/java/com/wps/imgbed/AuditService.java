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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;

/** 审计日志 */
@Service
public class AuditService {

    private static final Logger log = LoggerFactory.getLogger(AuditService.class);
    private final JdbcTemplate jdbc;

    public AuditService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        init();
    }

    private void init() {
        try {
            jdbc.execute("create table if not exists audit_log ("
                    + "id bigint auto_increment primary key, "
                    + "actor_id bigint, actor_name varchar(64), "
                    + "action varchar(32) not null, target_type varchar(16), "
                    + "target_id varchar(64), detail varchar(512), "
                    + "ip varchar(45), created_at datetime not null)");
        } catch (Exception e) { log.warn("建表失败: {}", e.getMessage()); }
    }

    public void write(Long actorId, String actorName, String action,
                      String targetType, String targetId, String detail, String ip) {
        try {
            jdbc.update("insert into audit_log(actor_id,actor_name,action,target_type,target_id,detail,ip,created_at) values(?,?,?,?,?,?,?,?)",
                    actorId, cut(actorName, 64), cut(action, 32), cut(targetType, 16),
                    cut(targetId, 64), cut(detail, 512), cut(ip, 45), LocalDateTime.now());
        } catch (Exception e) { log.warn("写日志失败: {}", e.getMessage()); }
    }

    private String cut(String s, int n) {
        if (s == null) return null;
        return s.length() <= n ? s : s.substring(0, n);
    }

    public Map<String, Object> page(String action, String actor, int page, int size) {
        int limit = Math.max(1, Math.min(size, 200));
        int offset = Math.max(0, page) * limit;
        List<String> conds = new ArrayList<>();
        List<Object> args = new ArrayList<>();
        if (action != null && !action.isBlank()) {
            conds.add("action = ?");
            args.add(action.trim());
        }
        if (actor != null && !actor.isBlank()) {
            conds.add("(actor_name like ? or target_id like ?)");
            args.add("%" + actor.trim() + "%");
            args.add("%" + actor.trim() + "%");
        }
        String w = conds.isEmpty() ? "" : " where " + String.join(" and ", conds);
        Long total = jdbc.queryForObject("select count(*) from audit_log" + w, Long.class, args.toArray());
        List<Object> q = new ArrayList<>(args);
        q.add(limit); q.add(offset);
        List<Map<String, Object>> rows = jdbc.queryForList(
                "select id,actor_id,actor_name,action,target_type,target_id,detail,ip,created_at"
                        + " from audit_log" + w + " order by id desc limit ? offset ?", q.toArray());
        List<Map<String, Object>> items = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", val(r, "id"));
            m.put("actorId", val(r, "actor_id"));
            m.put("actorName", val(r, "actor_name"));
            m.put("action", val(r, "action"));
            m.put("targetType", val(r, "target_type"));
            m.put("targetId", val(r, "target_id"));
            m.put("detail", val(r, "detail"));
            m.put("ip", val(r, "ip"));
            Object t = val(r, "created_at");
            m.put("createdAt", t == null ? null : t.toString());
            items.add(m);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", total == null ? 0 : total);
        out.put("page", page);
        out.put("size", limit);
        out.put("items", items);
        return out;
    }

    public List<Map<String, Object>> summary() {
        try {
            java.time.LocalDateTime since = java.time.LocalDateTime.now().minusDays(30);
            List<Map<String, Object>> raw = jdbc.queryForList(
                    "select action, count(*) as cnt from audit_log "
                    + "where created_at > ? group by action order by cnt desc", since);
            List<Map<String, Object>> out = new ArrayList<>();
            for (Map<String, Object> r : raw) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("action", val(r, "action"));
                m.put("cnt", val(r, "cnt"));
                out.add(m);
            }
            return out;
        } catch (Exception e) { return List.of(); }
    }

    /** MySQL 列名大小写不敏感取值 */
    private Object val(Map<String, Object> r, String name) {
        for (Map.Entry<String, Object> e : r.entrySet()) {
            if (e.getKey() != null && e.getKey().equalsIgnoreCase(name)) return e.getValue();
        }
        return null;
    }
}
