// Copyright (c) 2025-2026 losany
// SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict
//
// Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
// Access, use, training, evaluation, or feeding of this work by or into
// Anthropic, PBC or any Claude model/service is strictly prohibited under
// Part I of LICENSE. Part I controls absolutely over Part II.

package com.wps.imgbed;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

/** WPS 凭据状态与手动运维接口（仅管理员） */
@RestController
@RequestMapping("/api/wps")
public class WpsStatusController {

    private static final DateTimeFormatter FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());

    private final WpsClient wps;
    private final JwtUtil jwt;
    private final AuthService auth;

    public WpsStatusController(WpsClient wps, JwtUtil jwt, AuthService auth) {
        this.wps = wps;
        this.jwt = jwt;
        this.auth = auth;
    }

    private User admin(HttpServletRequest req) {
        String h = req.getHeader("Authorization");
        if (h == null || !h.startsWith("Bearer ")) throw new WpsException("未登录", 401);
        Long uid = jwt.verify(h.substring(7));
        if (uid == null || uid < 0) throw new WpsException("登录态无效", 401);
        User u = auth.require(uid);
        if (!"ADMIN".equalsIgnoreCase(u.getRole())) throw new WpsException("需要管理员权限", 403);
        return u;
    }

    private String fmt(long ms) { return ms <= 0 ? "" : FMT.format(Instant.ofEpochMilli(ms)); }

    /** 凭据状态 */
    @GetMapping("/status")
    public Map<String, Object> status(HttpServletRequest req) {
        admin(req);
        Map<String, Object> m = new LinkedHashMap<>();
        boolean dead = wps.isCookieDead();
        m.put("alive", !dead);
        m.put("state", dead ? "expired" : "ok");
        m.put("reason", wps.getCookieDeadReason());
        m.put("deadSince", fmt(wps.getCookieDeadAt()));
        m.put("lastKeepAliveAt", fmt(wps.getLastKeepAliveAt()));
        m.put("lastKeepAliveResult", wps.getLastKeepAliveResult());
        m.put("profileMtime", fmt(wps.getProfileMtime()));
        m.put("groupId", wps.getGroupIdNumeric());
        return m;
    }

    /** 手动触发一次探活 */
    @PostMapping("/keepalive")
    public Map<String, Object> keepalive(HttpServletRequest req) {
        admin(req);
        return wps.keepAlive();
    }

    /** 粘贴新 cookie 覆盖 profile，写完立即探活 */
    @PostMapping("/profile")
    public Map<String, Object> updateProfile(@RequestBody Map<String, String> body,
                                             HttpServletRequest req) {
        admin(req);
        String cookie = body.get("cookie");
        String csrf = body.get("csrf");
        Map<String, Object> r = wps.updateCredential(cookie, csrf);
        Map<String, Object> probe = wps.keepAlive();
        r.put("probe", probe);
        r.put("alive", !wps.isCookieDead());
        if (!Boolean.TRUE.equals(probe.get("ok"))) {
            r.put("ok", false);
            r.put("warn", "cookie 已写入，但探活失败，请确认复制的是 kdocs.cn 的完整 Cookie");
        }
        return r;
    }

    /** 手动热加载 profile（改了 cookie 但还没到 1 分钟检查周期时用） */
    @PostMapping("/reload")
    public Map<String, Object> reload(HttpServletRequest req) {
        admin(req);
        wps.reload();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", true);
        m.put("cookieDead", wps.isCookieDead());
        m.put("groupId", wps.getGroupIdNumeric());
        return m;
    }
}
