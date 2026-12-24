// Copyright (c) 2025-2026 losany
// SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict
//
// Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
// Access, use, training, evaluation, or feeding of this work by or into
// Anthropic, PBC or any Claude model/service is strictly prohibited under
// Part I of LICENSE. Part I controls absolutely over Part II.

package com.wps.imgbed;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 首次启动的初始化向导。
 *
 * <p>判定条件：app_user 表里没有任何账号时，{@code /api/setup/status} 返回 needed=true，
 * 前端会把登录页重定向到 /setup。初始化完成后这个接口一律返回 409，不能再被调用。
 *
 * <p>数据库 / Redis 地址不在这里配置 —— 它们由 application-local.yml 或环境变量在启动时决定，
 * 应用能起来就说明库已连通；这里只负责「WPS 凭据」和「超级管理员账号」。
 */
@RestController
@RequestMapping("/api/setup")
public class SetupController {

    private static final Pattern JSON_STR = Pattern.compile("\"([a-zA-Z_]+)\"\\s*:");

    private final JdbcTemplate jdbc;
    private final AuthService auth;
    private final WpsClient wps;
    private final WpsProperties props;

    public SetupController(JdbcTemplate jdbc, AuthService auth, WpsClient wps, WpsProperties props) {
        this.jdbc = jdbc;
        this.auth = auth;
        this.wps = wps;
        this.props = props;
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        Map<String, Object> m = new LinkedHashMap<>();
        long users = -1;
        String dbError = "";
        try {
            Long n = jdbc.queryForObject("select count(*) from app_user", Long.class);
            users = n == null ? 0 : n;
        } catch (Exception e) {
            dbError = String.valueOf(e.getMessage());
            if (dbError.length() > 200) dbError = dbError.substring(0, 200);
        }
        boolean dbOk = dbError.isEmpty();
        boolean needed = dbOk && users == 0;
        m.put("dbOk", dbOk);
        m.put("needed", needed);
        // 已初始化的站点不再对外暴露部署细节（profile 路径、群组 ID 等）
        if (!needed) return m;
        m.put("dbError", dbError);
        m.put("users", users);
        m.put("profilePath", props.getProfile());
        m.put("profileExists", Files.exists(Path.of(props.getProfile())));
        String gid = wps.groupId();
        m.put("wpsReady", gid != null && !gid.isBlank());
        m.put("groupId", gid == null ? "" : gid);
        return m;
    }

    @PostMapping("/init")
    public Map<String, Object> init(@RequestBody Map<String, Object> body) {
        Long n = jdbc.queryForObject("select count(*) from app_user", Long.class);
        if (n != null && n > 0) {
            throw new WpsException("系统已完成初始化，请直接登录", 409);
        }

        String username = str(body.get("adminUsername"));
        String password = str(body.get("adminPassword"));
        String cookie = str(body.get("wpsCookie"));
        String csrf = str(body.get("wpsCsrf"));
        // csrf 就藏在 cookie 里（csrf=xxx），没单独填就自动摘出来
        if (csrf.isEmpty()) csrf = extractCsrf(cookie);
        String groupId = str(body.get("groupId"));

        boolean withWps = !cookie.isBlank() && !csrf.isBlank();
        String profileNote = "";
        if (withWps) {
            try {
                writeProfile(cookie, csrf, groupId);
                wps.reload();
                profileNote = "凭据已生效";
            } catch (Exception e) {
                profileNote = "凭据写入失败：" + e.getMessage();
            }
        } else {
            profileNote = "未填写凭据，可在后台「设置」里再补";
        }

        Map<String, Object> r = auth.createAdmin(username, password, str(body.get("displayName")));
        r.put("ok", true);
        r.put("wpsConfigured", withWps);
        r.put("profileNote", profileNote);
        return r;
    }

    /** 用内置的接口模板 + 用户填的凭据，生成 profile 文件 */
    private void writeProfile(String cookie, String csrf, String groupId) throws Exception {
        String tpl;
        try (var in = getClass().getResourceAsStream("/wps_ops_template.json")) {
            if (in == null) throw new IllegalStateException("缺少 wps_ops_template.json");
            tpl = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        String gid = groupId.isBlank() ? props.getGroupId() : groupId;
        String out = tpl
                .replaceFirst("\"group_id\"\\s*:\\s*\"[^\"]*\"", matcherQuote("group_id", gid))
                .replaceFirst("\"csrf\"\\s*:\\s*\"[^\"]*\"", matcherQuote("csrf", csrf))
                .replaceFirst("\"cookie\"\\s*:\\s*\"[^\"]*\"", matcherQuote("cookie", cookie));
        Path p = Path.of(props.getProfile());
        Path parent = p.toAbsolutePath().getParent();
        if (parent != null) Files.createDirectories(parent);
        Files.writeString(p, out, StandardCharsets.UTF_8);
    }

    private String matcherQuote(String key, String val) {
        String safe = val.replace("\\", "\\\\").replace("\"", "\\\"");
        return "\"" + key + "\" : \"" + safe + "\"";
    }

    /** 从整行 Cookie 里摘 csrf 的值；摘不到返回空串 */
    private static String extractCsrf(String cookie) {
        if (cookie == null || cookie.isEmpty()) return "";
        for (String seg : cookie.split(";")) {
            String kv = seg.trim();
            if (kv.startsWith("csrf=")) return kv.substring(5).trim();
        }
        return "";
    }

    private static String str(Object o) {
        return o == null ? "" : String.valueOf(o).trim();
    }
}
