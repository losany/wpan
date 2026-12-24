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
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.*;

/** 后台扩展：审计 / 设置 / 建号 / 批量 / 导出 / 监控 */
@RestController
@RequestMapping("/api/admin")
public class AdminExtraController {

    private final AuthService auth;
    private final JwtUtil jwt;
    private final UserMapper users;
    private final AuditService audit;
    private final SettingService settings;
    private final WpsClient wps;
    private final ImageService svc;

    public AdminExtraController(AuthService auth, JwtUtil jwt, UserMapper users,
                                AuditService audit, SettingService settings,
                                WpsClient wps, ImageService svc) {
        this.auth = auth; this.jwt = jwt; this.users = users;
        this.audit = audit; this.settings = settings; this.wps = wps; this.svc = svc;
    }

    private User requireAdmin(HttpServletRequest req) {
        String h = req.getHeader("Authorization");
        String token = (h != null && h.startsWith("Bearer ")) ? h.substring(7).trim() : "";
        long uid = jwt.verify(token);
        if (uid < 0) throw new WpsException("未登录", 401);
        User u = users.findById(uid);
        if (u == null) throw new WpsException("用户不存在", 401);
        if (!"ADMIN".equalsIgnoreCase(u.getRole())) throw new WpsException("需要管理员权限", 403);
        return u;
    }

    private String ip(HttpServletRequest req) {
        String x = req.getHeader("X-Forwarded-For");
        if (x != null && !x.isBlank()) return x.split(",")[0].trim();
        return req.getRemoteAddr();
    }

    /* ---------- 审计日志 ---------- */

    @GetMapping("/audit")
    public Map<String, Object> auditList(@RequestParam(value = "action", required = false) String action,
                                         @RequestParam(value = "actor", required = false) String actor,
                                         @RequestParam(value = "page", defaultValue = "0") int page,
                                         @RequestParam(value = "size", defaultValue = "30") int size,
                                         HttpServletRequest req) {
        requireAdmin(req);
        return audit.page(action, actor, page, size);
    }

    @GetMapping("/audit/summary")
    public Map<String, Object> auditSummary(HttpServletRequest req) {
        requireAdmin(req);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("actions", audit.summary());
        return m;
    }

    /* ---------- 系统设置 ---------- */

    @GetMapping("/settings")
    public Map<String, Object> getSettings(HttpServletRequest req) {
        requireAdmin(req);
        return settings.all();
    }

    @PutMapping("/settings")
    public Map<String, Object> saveSettings(@RequestBody Map<String, Object> body, HttpServletRequest req) {
        User me = requireAdmin(req);
        List<String> changed = settings.setAll(body);
        audit.write(me.getId(), me.getUsername(), "SETTINGS", "SYSTEM", null,
                "修改设置: " + String.join(",", changed), ip(req));
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", true);
        m.put("changed", changed);
        m.put("settings", settings.all());
        return m;
    }

    /* ---------- 新建用户 ---------- */

    @PostMapping("/users")
    public Map<String, Object> createUser(@RequestBody Map<String, Object> body, HttpServletRequest req) {
        User me = requireAdmin(req);
        String username = String.valueOf(body.getOrDefault("username", "")).trim();
        String password = String.valueOf(body.getOrDefault("password", ""));
        String displayName = String.valueOf(body.getOrDefault("displayName", ""));
        String role = String.valueOf(body.getOrDefault("role", "USER")).toUpperCase();
        Object qo = body.get("quotaBytes");

        auth.createUser(username, password, displayName);
        User u = users.findByUsername(username);
        if (u == null) throw new WpsException("用户创建失败", 500);

        if ("ADMIN".equals(role)) users.updateRole(u.getId(), "ADMIN");
        if (qo instanceof Number) {
            long q = ((Number) qo).longValue();
            if (q >= 0) users.updateQuota(u.getId(), q);
        }

        audit.write(me.getId(), me.getUsername(), "USER_CREATE", "USER",
                u.getUsername(), "创建用户 role=" + role, ip(req));

        User fresh = users.findById(u.getId());
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", true);
        m.put("user", fresh == null ? Map.of("username", username) : auth.view(fresh));
        return m;
    }

    /* ---------- 批量操作 ---------- */

    @PostMapping("/users/batch/disable")
    public Map<String, Object> batchDisable(@RequestBody Map<String, Object> body, HttpServletRequest req) {
        User me = requireAdmin(req);
        List<?> ids = (List<?>) body.get("ids");
        if (ids == null || ids.isEmpty()) throw new WpsException("请选择用户", 400);
        boolean enabled = Boolean.TRUE.equals(body.get("enabled"));
        int n = 0;
        for (Object o : ids) {
            if (!(o instanceof Number)) continue;
            long id = ((Number) o).longValue();
            if (id == me.getId()) continue;
            n += users.updateEnabled(id, enabled);
        }
        audit.write(me.getId(), me.getUsername(), enabled ? "USER_ENABLE" : "USER_DISABLE",
                "USER", null, "批量 " + n + " 个", ip(req));
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", true); m.put("updated", n);
        return m;
    }

    @PostMapping("/users/batch/delete")
    public Map<String, Object> batchDelete(@RequestBody Map<String, Object> body, HttpServletRequest req) {
        User me = requireAdmin(req);
        List<?> ids = (List<?>) body.get("ids");
        if (ids == null || ids.isEmpty()) throw new WpsException("请选择用户", 400);
        int n = 0;
        StringBuilder names = new StringBuilder();
        for (Object o : ids) {
            if (!(o instanceof Number)) continue;
            long id = ((Number) o).longValue();
            if (id == me.getId()) continue;
            User t = users.findById(id);
            if (t == null) continue;
            if (names.length() > 0) names.append(",");
            names.append(t.getUsername());
            n += users.deleteById(id);
        }
        audit.write(me.getId(), me.getUsername(), "USER_DELETE", "USER", null,
                "批量删除 " + n + " 个: " + names, ip(req));
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", true); m.put("deleted", n);
        return m;
    }

    /* ---------- 导出 CSV ---------- */

    @GetMapping("/export/users.csv")
    public ResponseEntity<byte[]> exportUsers(HttpServletRequest req) {
        requireAdmin(req);
        StringBuilder sb = new StringBuilder();
        sb.append("id,username,displayName,role,enabled,quotaBytes,usedBytes,percent,createdAt\n");
        int total = (int) users.countAll();
        List<User> all = new ArrayList<>();
        int off = 0;
        while (off < total + 100) {
            List<User> batch = users.page(null, 200, off);
            if (batch.isEmpty()) break;
            all.addAll(batch);
            off += 200;
        }
        for (User u : all) {
            long q = u.getQuotaBytes();
            double pct = q <= 0 ? 0 : Math.round(u.getUsedBytes() * 10000.0 / q) / 100.0;
            sb.append(u.getId()).append(",")
              .append(csv(u.getUsername())).append(",")
              .append(csv(u.getDisplayName())).append(",")
              .append(u.getRole()).append(",")
              .append(u.isEnabled() ? 1 : 0).append(",")
              .append(q).append(",")
              .append(u.getUsedBytes()).append(",")
              .append(pct).append(",")
              .append(u.getCreatedAt() == null ? "" : u.getCreatedAt().toString())
              .append("\n");
        }
        byte[] data = ("\uFEFF" + sb).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=users.csv")
                .contentType(MediaType.parseMediaType("text/csv; charset=utf-8"))
                .body(data);
    }

    private String csv(String s) {
        if (s == null) return "";
        if (s.contains(",") || s.contains("\"") || s.contains("\n"))
            return "\"" + s.replace("\"", "\"\"") + "\"";
        return s;
    }

    /* ---------- 实时监控 ---------- */

    @GetMapping("/monitor")
    public Map<String, Object> monitor(HttpServletRequest req) {
        requireAdmin(req);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("health", svc.health());
        m.put("corp", wps.corpUsage());
        m.put("users", users.countAll());
        m.put("enabled", users.countEnabled());
        m.put("usedBytes", users.sumUsed());
        m.put("quotaBytes", users.sumQuota());
        m.put("ts", System.currentTimeMillis());
        Runtime rt = Runtime.getRuntime();
        Map<String, Object> jvm = new LinkedHashMap<>();
        jvm.put("heapUsed", rt.totalMemory() - rt.freeMemory());
        jvm.put("heapTotal", rt.totalMemory());
        jvm.put("heapMax", rt.maxMemory());
        jvm.put("uptimeMs", java.lang.management.ManagementFactory.getRuntimeMXBean().getUptime());
        m.put("jvm", jvm);
        return m;
    }
}
