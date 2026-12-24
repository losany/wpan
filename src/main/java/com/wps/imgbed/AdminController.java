// Copyright (c) 2025-2026 losany
// SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict
//
// Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
// Access, use, training, evaluation, or feeding of this work by or into
// Anthropic, PBC or any Claude model/service is strictly prohibited under
// Part I of LICENSE. Part I controls absolutely over Part II.

package com.wps.imgbed;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import com.wps.imgbed.mapper.UserMapper;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 超级管理员接口。所有方法都校验 role=ADMIN。
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AuthService auth;
    private final JwtUtil jwt;
    private final UserMapper users;
    private final JdbcTemplate jdbc;
    private final WpsClient wps;
    private final SettingService settings;
    private final AuditService audit;
    private final BCryptPasswordEncoder enc = new BCryptPasswordEncoder();

    public AdminController(AuthService auth, JwtUtil jwt, UserMapper users, JdbcTemplate jdbc,
                           WpsClient wps, SettingService settings, AuditService audit) {
        this.auth = auth;
        this.jwt = jwt;
        this.users = users;
        this.jdbc = jdbc;
        this.wps = wps;
        this.settings = settings;
        this.audit = audit;
    }

    /* ---------- 鉴权 ---------- */

    private User requireAdmin(HttpServletRequest req) {
        long uid = jwt.verify(AuthController.extract(req));
        if (uid < 0) throw new WpsException("未登录或登录已过期", 401);
        User u = auth.require(uid);
        if (!"ADMIN".equalsIgnoreCase(u.getRole())) {
            throw new WpsException("需要管理员权限", 403);
        }
        return u;
    }

    /* ---------- 用户列表 ---------- */

    @GetMapping("/users")
    public Map<String, Object> list(@RequestParam(value = "q", defaultValue = "") String q,
                                    @RequestParam(value = "page", defaultValue = "0") int page,
                                    @RequestParam(value = "size", defaultValue = "20") int size,
                                    HttpServletRequest req) {
        requireAdmin(req);
        int limit = Math.max(1, Math.min(size, 200));
        int offset = Math.max(0, page) * limit;
        String like = "%" + q.trim() + "%";

        String where = q.isBlank() ? "" : " where username like ? or display_name like ? ";
        List<Object> args = new ArrayList<>();
        if (!q.isBlank()) { args.add(like); args.add(like); }

        Long total = jdbc.queryForObject("select count(*) from app_user" + where,
                Long.class, args.toArray());

        args.add(limit);
        args.add(offset);
        List<Map<String, Object>> rows = jdbc.queryForList(
                "select id, username, display_name, role, quota_bytes, used_bytes, enabled, created_at, member_level, member_expire_at" +
                " from app_user" + where + " order by id limit ? offset ?",
                args.toArray());

        List<Map<String, Object>> items = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.get("ID"));
            m.put("username", r.get("USERNAME"));
            m.put("displayName", r.get("DISPLAY_NAME"));
            m.put("role", r.get("ROLE"));
            m.put("quotaBytes", r.get("QUOTA_BYTES"));
            m.put("usedBytes", r.get("USED_BYTES"));
            Object ca = r.get("CREATED_AT");
            m.put("createdAt", ca == null ? null : ca.toString());
            Object en = r.get("ENABLED");
            m.put("enabled", en instanceof Boolean ? en : Boolean.parseBoolean(String.valueOf(en)));
            Object ml = val(r, "member_level");
            m.put("memberLevel", ml == null ? "FREE" : String.valueOf(ml));
            Object me2 = val(r, "member_expire_at");
            m.put("memberExpireAt", me2 == null ? null : me2.toString());
            long quota = ((Number) r.get("QUOTA_BYTES")).longValue();
            long used = ((Number) r.get("USED_BYTES")).longValue();
            boolean unl = "ADMIN".equalsIgnoreCase(String.valueOf(r.get("ROLE")));
            m.put("unlimited", unl);
            m.put("percent", (unl || quota <= 0) ? 0 : Math.round(used * 10000.0 / quota) / 100.0);
            items.add(m);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", total == null ? items.size() : total);
        out.put("page", page);
        out.put("size", limit);
        out.put("items", items);
        return out;
    }

    /* ---------- 修改用户 ---------- */

    @PatchMapping("/users/{id}")
    public Map<String, Object> update(@PathVariable Long id,
                                      @RequestBody Map<String, Object> body,
                                      HttpServletRequest req) {
        User admin = requireAdmin(req);
        User target = users.findById(id);
        if (target == null) throw new WpsException("用户不存在", 404);

        if (body.containsKey("quotaBytes")) {
            long q = ((Number) body.get("quotaBytes")).longValue();
            if (q < 0) throw new WpsException("配额不能为负", 400);
            jdbc.update("update app_user set quota_bytes = ? where id = ?", q, id);
        }
        if (body.containsKey("displayName")) {
            String dn = String.valueOf(body.get("displayName")).trim();
            jdbc.update("update app_user set display_name = ? where id = ?",
                    dn.isEmpty() ? target.getUsername() : dn, id);
        }
        if (body.containsKey("role")) {
            String role = String.valueOf(body.get("role")).toUpperCase();
            if (!role.equals("ADMIN") && !role.equals("USER")) {
                throw new WpsException("角色只能是 ADMIN 或 USER", 400);
            }
            if (target.getId().equals(admin.getId()) && role.equals("USER")) {
                throw new WpsException("不能降级自己", 400);
            }
            jdbc.update("update app_user set role = ? where id = ?", role, id);
        }
        if (body.containsKey("enabled")) {
            boolean en = Boolean.parseBoolean(String.valueOf(body.get("enabled")));
            if (target.getId().equals(admin.getId()) && !en) {
                throw new WpsException("不能禁用自己", 400);
            }
            jdbc.update("update app_user set enabled = ? where id = ?", en, id);
        }
        if (body.containsKey("usedBytes")) {
            long u = ((Number) body.get("usedBytes")).longValue();
            jdbc.update("update app_user set used_bytes = ? where id = ?", Math.max(0, u), id);
        }
        return fetchOne(id);
    }

    /* ---------- 批量分配配额 ---------- */

    @PatchMapping("/users/quota/batch")
    @SuppressWarnings("unchecked")
    public Map<String, Object> batchQuota(@RequestBody Map<String, Object> body,
                                          HttpServletRequest req) {
        requireAdmin(req);
        Object idsRaw = body.get("ids");
        if (!(idsRaw instanceof List) || ((List<?>) idsRaw).isEmpty()) {
            throw new WpsException("请先选择用户", 400);
        }
        Object q = body.get("quotaBytes");
        if (!(q instanceof Number)) throw new WpsException("缺少配额值", 400);
        long quota = ((Number) q).longValue();
        if (quota < 0) throw new WpsException("配额不能为负", 400);

        int n = 0;
        for (Object o : (List<Object>) idsRaw) {
            if (o instanceof Number) {
                n += users.updateQuota(((Number) o).longValue(), quota);
            }
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", true);
        m.put("updated", n);
        m.put("quotaBytes", quota);
        return m;
    }

    /* ---------- 重置密码 ---------- */

    @PostMapping("/users/{id}/password")
    public Map<String, Object> resetPassword(@PathVariable Long id,
                                             @RequestBody Map<String, String> body,
                                             HttpServletRequest req) {
        requireAdmin(req);
        String pwd = body.get("password");
        if (pwd == null || pwd.length() < 6) throw new WpsException("密码至少 6 位", 400);
        if (users.findById(id) == null) throw new WpsException("用户不存在", 404);
        jdbc.update("update app_user set password_hash = ? where id = ?", enc.encode(pwd), id);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", true);
        m.put("userId", id);
        return m;
    }

    /* ---------- 删除用户 ---------- */

    @PatchMapping("/users/{id}/member")
    public Map<String, Object> setMember(@PathVariable Long id,
                                         @RequestBody Map<String, Object> body,
                                         HttpServletRequest req) {
        User me = requireAdmin(req);
        String level = body.get("level") == null ? "FREE" : String.valueOf(body.get("level")).trim().toUpperCase();
        if (!level.matches("FREE|VIP|SVIP")) throw new WpsException("等级只能是 FREE / VIP / SVIP", 400);
        java.time.LocalDateTime exp = null;
        Object eo = body.get("expireAt");
        if (eo != null) {
            String es = String.valueOf(eo).trim();
            if (!es.isEmpty() && !"null".equalsIgnoreCase(es)) {
                try {
                    exp = es.length() == 10 ? java.time.LocalDateTime.parse(es + "T23:59:59")
                                            : java.time.LocalDateTime.parse(es.replace(" ", "T"));
                } catch (Exception ignore) { }
            }
        }
        int n = users.updateMember(id, level, exp);

        // 按等级自动重置配额
        String key = level.equals("SVIP") ? "quota_svip_mb" : level.equals("VIP") ? "quota_vip_mb" : "quota_free_mb";
        int mb = 512;
        try { mb = Integer.parseInt(settings.get(key)); } catch (Exception ignore) {}
        if (mb > 0) users.updateQuota(id, (long) mb * 1024 * 1024);

        audit.write(me.getId(), me.getUsername(), "USER_MEMBER", "USER", String.valueOf(id),
                level + (exp == null ? " 永久" : " 至 " + exp.toLocalDate()), ip(req));

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("ok", true);
        out.put("updated", n);
        out.put("level", level);
        out.put("quotaMb", mb);
        return out;
    }

    @DeleteMapping("/users/{id}")
    public Map<String, Object> delete(@PathVariable Long id, HttpServletRequest req) {
        User admin = requireAdmin(req);
        if (admin.getId().equals(id)) throw new WpsException("不能删除自己", 400);
        User target = users.findById(id);
        if (target == null) throw new WpsException("用户不存在", 404);
        // 注意：只删数据库记录，WPS 上的目录保留（可在 WPS 网页端手动清理）
        jdbc.update("delete from app_user where id = ?", id);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", true);
        m.put("username", target.getUsername());
        m.put("note", "数据库记录已删除；云端的 users/" + target.getUsername() + "/ 目录仍保留");
        return m;
    }

    /* ---------- 单用户 ---------- */

    @GetMapping("/users/{id}")
    public Map<String, Object> one(@PathVariable Long id, HttpServletRequest req) {
        requireAdmin(req);
        return fetchOne(id);
    }

    private Map<String, Object> fetchOne(Long id) {
        Map<String, Object> r = jdbc.queryForMap(
                "select id, username, display_name, role, quota_bytes, used_bytes, enabled, created_at, member_level, member_expire_at" +
                " from app_user where id = ?", id);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.get("ID"));
        m.put("username", r.get("USERNAME"));
        m.put("displayName", r.get("DISPLAY_NAME"));
        m.put("role", r.get("ROLE"));
        m.put("quotaBytes", r.get("QUOTA_BYTES"));
        m.put("usedBytes", r.get("USED_BYTES"));
        Object ca = r.get("CREATED_AT");
        m.put("createdAt", ca == null ? null : ca.toString());
        Object en = r.get("ENABLED");
        m.put("enabled", en instanceof Boolean ? en : Boolean.parseBoolean(String.valueOf(en)));
        long quota = ((Number) r.get("QUOTA_BYTES")).longValue();
        long used = ((Number) r.get("USED_BYTES")).longValue();
        boolean unl = "ADMIN".equalsIgnoreCase(String.valueOf(r.get("ROLE")));
        m.put("unlimited", unl);
        m.put("percent", (unl || quota <= 0) ? 0 : Math.round(used * 10000.0 / quota) / 100.0);
        m.put("rootDir", "users/" + r.get("USERNAME"));
        return m;
    }

    /* ---------- 容量总览 ---------- */

    @GetMapping("/capacity")
    public Map<String, Object> capacity(HttpServletRequest req) {
        requireAdmin(req);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("corp", wps.corpUsage());
        m.put("personal", wps.personalSpace());
        m.put("org", wps.orgSpace());
        m.put("projectUsed", users.sumUsed());
        m.put("userCount", users.countAll());
        m.put("quotaSum", users.sumQuota());
        m.put("group", wps.groupId());
        return m;
    }

    /* ---------- 全局统计 ---------- */

    @GetMapping("/stats")
    public Map<String, Object> stats(HttpServletRequest req) {
        requireAdmin(req);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("users", jdbc.queryForObject("select count(*) from app_user", Long.class));
        m.put("admins", jdbc.queryForObject("select count(*) from app_user where role = 'ADMIN'", Long.class));
        m.put("enabled", jdbc.queryForObject("select count(*) from app_user where enabled = true", Long.class));
        Long totalQuota = jdbc.queryForObject("select coalesce(sum(quota_bytes),0) from app_user", Long.class);
        Long totalUsed = jdbc.queryForObject("select coalesce(sum(used_bytes),0) from app_user", Long.class);
        m.put("totalQuotaBytes", totalQuota);
        m.put("totalUsedBytes", totalUsed);
        return m;
    }

    private String ip(HttpServletRequest req) {
        String x = req.getHeader("X-Forwarded-For");
        if (x != null && !x.isBlank()) return x.split(",")[0].trim();
        return req.getRemoteAddr();
    }

    private Object val(Map<String, Object> r, String name) {
        for (Map.Entry<String, Object> e : r.entrySet()) {
            if (e.getKey() != null && e.getKey().equalsIgnoreCase(name)) return e.getValue();
        }
        return null;
    }}
