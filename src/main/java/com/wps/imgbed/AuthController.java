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

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService auth;
    private final JwtUtil jwt;
    private final EmailService emails;
    private final SettingService settings;

    public AuthController(AuthService auth, JwtUtil jwt, EmailService emails, SettingService settings) {
        this.auth = auth;
        this.jwt = jwt;
        this.emails = emails;
        this.settings = settings;
    }

    @PostMapping("/login")
    public Map<String, Object> login(@RequestBody Map<String, String> body) {
        return auth.login(body.get("username"), body.get("password"));
    }

    /** 注册限速：同一 IP 5 分钟内最多 10 次，挡批量刷号 */
    private static final java.util.concurrent.ConcurrentHashMap<String, java.util.ArrayDeque<Long>> REG_HITS
            = new java.util.concurrent.ConcurrentHashMap<>();
    private static final int REG_LIMIT = 10;
    private static final long REG_WINDOW_MS = 5 * 60_000L;

    private void rateLimitRegister(HttpServletRequest req) {
        String ip = req.getRemoteAddr();
        long now = System.currentTimeMillis();
        java.util.ArrayDeque<Long> dq = REG_HITS.computeIfAbsent(ip, k -> new java.util.ArrayDeque<>());
        synchronized (dq) {
            while (!dq.isEmpty() && now - dq.peekFirst() > REG_WINDOW_MS) dq.pollFirst();
            if (dq.size() >= REG_LIMIT) throw new WpsException("注册过于频繁，请稍后再试", 429);
            dq.addLast(now);
        }
        if (REG_HITS.size() > 20000) REG_HITS.clear();
    }

    @PostMapping("/register")
    public Map<String, Object> register(@RequestBody Map<String, String> body, HttpServletRequest req) {
        rateLimitRegister(req);
        return auth.register(body.get("username"), body.get("password"), body.get("displayName"),
                body.get("email"), body.get("code"));
    }

    /** 注册前先要验证码 */
    @PostMapping("/send-code")
    public Map<String, Object> sendCode(@RequestBody Map<String, String> body) {
        if (!settings.getBool("allow_register", true)) {
            throw new WpsException("管理员已关闭注册", 403);
        }
        return emails.send(body.get("email"), "register");
    }

    /** 前端据此决定要不要显示邮箱验证码那几行 */
    @GetMapping("/register-config")
    public Map<String, Object> registerConfig() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("requireEmail", emails.enabled());
        m.put("allowRegister", settings.getBool("allow_register", true));
        return m;
    }

    @PostMapping("/password")
    public Map<String, Object> changePassword(@RequestBody Map<String, String> body, HttpServletRequest req) {
        long uid = jwt.verify(extract(req));
        if (uid < 0) throw new WpsException("未登录", 401);
        return auth.changePassword(uid, body.get("oldPassword"), body.get("newPassword"));
    }

    @GetMapping("/me")
    public Map<String, Object> me(HttpServletRequest req) {
        long uid = jwt.verify(extract(req));
        if (uid < 0) throw new WpsException("未登录", 401);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("user", auth.view(auth.require(uid)));
        return m;
    }

    static String extract(HttpServletRequest req) {
        String h = req.getHeader("Authorization");
        if (h != null && h.startsWith("Bearer ")) return h.substring(7);
        String q = req.getParameter("token");
        return q;
    }
}