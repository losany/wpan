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
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;

/** 公告：管理员发布，用户在文件页看到横幅 */
@RestController
public class AnnouncementController {

    private static final Logger log = LoggerFactory.getLogger(AnnouncementController.class);

    private final JdbcTemplate jdbc;
    private final AuthService auth;
    private final JwtUtil jwt;
    private final UserMapper users;
    private final AuditService audit;

    public AnnouncementController(JdbcTemplate jdbc, AuthService auth, JwtUtil jwt,
                                  UserMapper users, AuditService audit) {
        this.jdbc = jdbc;
        this.auth = auth;
        this.jwt = jwt;
        this.users = users;
        this.audit = audit;
        init();
    }

    private void init() {
        try {
            jdbc.execute("create table if not exists announcement ("
                    + "id bigint auto_increment primary key, "
                    + "title varchar(128) not null, "
                    + "content varchar(2000) not null, "
                    + "level varchar(16) not null default \u0027info\u0027, "
                    + "pinned boolean not null default false, "
                    + "enabled boolean not null default true, "
                    + "created_by varchar(64), "
                    + "created_at timestamp not null, "
                    + "expire_at timestamp null)");
        } catch (Exception e) { log.warn("建表失败: {}", e.getMessage()); }
    }

    /* ---------- 鉴权 ---------- */

    private User current(HttpServletRequest req) {
        String h = req.getHeader("Authorization");
        String token = (h != null && h.startsWith("Bearer ")) ? h.substring(7).trim() : "";
        long uid = jwt.verify(token);
        if (uid < 0) throw new WpsException("未登录", 401);
        User u = users.findById(uid);
        if (u == null) throw new WpsException("用户不存在", 401);
        return u;
    }

    private User requireAdmin(HttpServletRequest req) {
        User u = current(req);
        if (!"ADMIN".equalsIgnoreCase(u.getRole())) throw new WpsException("需要管理员权限", 403);
        return u;
    }

    private String ip(HttpServletRequest req) {
        String x = req.getHeader("X-Forwarded-For");
        if (x != null && !x.isBlank()) return x.split(",")[0].trim();
        return req.getRemoteAddr();
    }

    /* ---------- 行映射 ---------- */

    private Object val(Map<String, Object> r, String name) {
        for (Map.Entry<String, Object> e : r.entrySet()) {
            if (e.getKey() != null && e.getKey().equalsIgnoreCase(name)) return e.getValue();
        }
        return null;
    }

    private Map<String, Object> toMap(Map<String, Object> r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", val(r, "id"));
        m.put("title", val(r, "title"));
        m.put("content", val(r, "content"));
        m.put("level", val(r, "level"));
        Object pin = val(r, "pinned");
        m.put("pinned", pin instanceof Boolean ? pin : Boolean.parseBoolean(String.valueOf(pin)));
        Object en = val(r, "enabled");
        m.put("enabled", en instanceof Boolean ? en : Boolean.parseBoolean(String.valueOf(en)));
        m.put("createdBy", val(r, "created_by"));
        Object ca = val(r, "created_at");
        m.put("createdAt", ca == null ? null : ca.toString());
        Object ex = val(r, "expire_at");
        m.put("expireAt", ex == null ? null : ex.toString());
        return m;
    }

    /* ---------- 用户端：只读已启用的 ---------- */

    @GetMapping("/api/announcements")
    public Map<String, Object> publicList(HttpServletRequest req) {
        current(req);
        LocalDateTime now = LocalDateTime.now();
        List<Map<String, Object>> rows = jdbc.queryForList(
                "select * from announcement where enabled = true "
                        + "and (expire_at is null or expire_at > ?) "
                        + "order by pinned desc, id desc", now);
        List<Map<String, Object>> items = new ArrayList<>();
        for (Map<String, Object> r : rows) items.add(toMap(r));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("count", items.size());
        out.put("items", items);
        return out;
    }

    /* ---------- 管理端 ---------- */

    @GetMapping("/api/admin/announcements")
    public Map<String, Object> adminList(HttpServletRequest req) {
        requireAdmin(req);
        List<Map<String, Object>> rows = jdbc.queryForList(
                "select * from announcement order by pinned desc, id desc");
        List<Map<String, Object>> items = new ArrayList<>();
        for (Map<String, Object> r : rows) items.add(toMap(r));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("count", items.size());
        out.put("items", items);
        return out;
    }

    @PostMapping("/api/admin/announcements")
    public Map<String, Object> create(@RequestBody Map<String, Object> body, HttpServletRequest req) {
        User me = requireAdmin(req);
        String title = str(body.get("title"));
        String content = str(body.get("content"));
        if (title.isBlank()) throw new WpsException("标题不能为空", 400);
        if (content.isBlank()) throw new WpsException("内容不能为空", 400);
        String level = str(body.get("level"));
        if (level.isBlank()) level = "info";
        boolean pinned = boolOf(body.get("pinned"));
        boolean enabled = body.containsKey("enabled") ? boolOf(body.get("enabled")) : true;
        LocalDateTime expire = parseTime(body.get("expireAt"));

        jdbc.update("insert into announcement(title, content, level, pinned, enabled, created_by, created_at, expire_at) "
                + "values(?,?,?,?,?,?,?,?)",
                title, content, level, pinned, enabled, me.getUsername(), LocalDateTime.now(), expire);

        audit.write(me.getId(), me.getUsername(), "ANN_CREATE", "ANNOUNCEMENT", null, title, ip(req));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("ok", true);
        out.put("id", jdbc.queryForObject("select max(id) from announcement", Long.class));
        return out;
    }

    @PatchMapping("/api/admin/announcements/{id}")
    public Map<String, Object> update(@PathVariable Long id,
                                      @RequestBody Map<String, Object> body,
                                      HttpServletRequest req) {
        User me = requireAdmin(req);
        List<Map<String, Object>> rows = jdbc.queryForList("select * from announcement where id = ?", id);
        if (rows.isEmpty()) throw new WpsException("公告不存在", 404);

        List<String> sets = new ArrayList<>();
        List<Object> args = new ArrayList<>();
        if (body.containsKey("title")) { sets.add("title = ?"); args.add(str(body.get("title"))); }
        if (body.containsKey("content")) { sets.add("content = ?"); args.add(str(body.get("content"))); }
        if (body.containsKey("level")) { sets.add("level = ?"); args.add(str(body.get("level"))); }
        if (body.containsKey("pinned")) { sets.add("pinned = ?"); args.add(boolOf(body.get("pinned"))); }
        if (body.containsKey("enabled")) { sets.add("enabled = ?"); args.add(boolOf(body.get("enabled"))); }
        if (body.containsKey("expireAt")) { sets.add("expire_at = ?"); args.add(parseTime(body.get("expireAt"))); }
        if (sets.isEmpty()) throw new WpsException("没有要修改的字段", 400);

        args.add(id);
        jdbc.update("update announcement set " + String.join(", ", sets) + " where id = ?", args.toArray());
        audit.write(me.getId(), me.getUsername(), "ANN_UPDATE", "ANNOUNCEMENT", String.valueOf(id), null, ip(req));

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("ok", true);
        out.put("id", id);
        return out;
    }

    @DeleteMapping("/api/admin/announcements/{id}")
    public Map<String, Object> delete(@PathVariable Long id, HttpServletRequest req) {
        User me = requireAdmin(req);
        int n = jdbc.update("delete from announcement where id = ?", id);
        audit.write(me.getId(), me.getUsername(), "ANN_DELETE", "ANNOUNCEMENT", String.valueOf(id), null, ip(req));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("ok", true);
        out.put("deleted", n);
        return out;
    }

    /* ---------- 工具 ---------- */

    private String str(Object o) { return o == null ? "" : String.valueOf(o).trim(); }

    private boolean boolOf(Object o) {
        if (o instanceof Boolean) return (Boolean) o;
        if (o == null) return false;
        String s = String.valueOf(o).trim();
        return "true".equalsIgnoreCase(s) || "1".equals(s);
    }

    private LocalDateTime parseTime(Object o) {
        if (o == null) return null;
        String s = String.valueOf(o).trim();
        if (s.isEmpty() || "null".equalsIgnoreCase(s)) return null;
        try {
            if (s.length() == 10) return LocalDateTime.parse(s + "T23:59:59");
            return LocalDateTime.parse(s.replace(" ", "T"));
        } catch (Exception e) {
            return null;
        }
    }
}
