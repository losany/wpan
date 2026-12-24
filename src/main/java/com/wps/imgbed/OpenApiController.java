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
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.*;

/** 开放平台：API Key 管理 + 开放接口 */
@RestController
public class OpenApiController {

    private final ApiKeyService keys;
    private final AuthService auth;
    private final JwtUtil jwt;
    private final UserMapper users;
    private final ImageService svc;
    private final WpsClient wps;
    private final AuditService audit;
    private final SettingService settings;
    private final FileIndexService index;

    public OpenApiController(ApiKeyService keys, AuthService auth, JwtUtil jwt,
                             UserMapper users, ImageService svc, WpsClient wps,
                             AuditService audit, SettingService settings,
                             FileIndexService index) {
        this.keys = keys;
        this.auth = auth;
        this.jwt = jwt;
        this.users = users;
        this.svc = svc;
        this.wps = wps;
        this.audit = audit;
        this.settings = settings;
        this.index = index;
    }

    /* ---------- 鉴权 ---------- */

    private User byJwt(HttpServletRequest req) {
        String h = req.getHeader("Authorization");
        String token = (h != null && h.startsWith("Bearer ")) ? h.substring(7).trim() : "";
        long uid = jwt.verify(token);
        if (uid < 0) throw new WpsException("未登录", 401);
        User u = users.findById(uid);
        if (u == null) throw new WpsException("用户不存在", 401);
        return u;
    }

    /** 从 X-API-Key 或 Authorization: Bearer sk_xxx 取 Key */
    private String extractKey(HttpServletRequest req) {
        String k = req.getHeader("X-API-Key");
        if (k != null && !k.isBlank()) return k.trim();
        String h = req.getHeader("Authorization");
        if (h != null && h.startsWith("Bearer ")) {
            String t = h.substring(7).trim();
            if (t.startsWith("sk_")) return t;
        }
        return null;
    }

    private User byKey(HttpServletRequest req) {
        Map<String, Object> d = keys.verifyDetail(extractKey(req));
        if (d == null) throw new WpsException("API Key 无效或已禁用", 401);
        long uid = ((Number) d.get("userId")).longValue();
        long kid = ((Number) d.get("keyId")).longValue();
        User u = users.findById(uid);
        if (u == null) throw new WpsException("Key 对应的用户不存在", 401);
        if (!u.isEnabled()) throw new WpsException("账号已禁用", 403);
        keys.logCall(kid, uid, req.getMethod(), req.getRequestURI(), 200, 0, ip(req));
        return u;
    }

    private String ip(HttpServletRequest req) {
        String x = req.getHeader("X-Forwarded-For");
        if (x != null && !x.isBlank()) return x.split(",")[0].trim();
        return req.getRemoteAddr();
    }

    private boolean isAdmin(User u) { return "ADMIN".equalsIgnoreCase(u.getRole()); }

    /* ================= Key 管理 ================= */

    @GetMapping("/api/apikeys")
    public Map<String, Object> list(HttpServletRequest req) {
        User me = byJwt(req);
        List<Map<String, Object>> items = keys.list(isAdmin(me) ? null : me.getId());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("count", items.size());
        out.put("items", items);
        return out;
    }

    @PostMapping("/api/apikeys")
    public Map<String, Object> create(@RequestBody Map<String, Object> body, HttpServletRequest req) {
        User me = byJwt(req);
        // 普通用户建 Key 受管理员开关控制；管理员自己不受限
        if (!isAdmin(me) && !settings.getBool("allow_user_apikey", true)) {
            throw new WpsException("管理员没有开放 API Key 权限，请联系管理员", 403);
        }
        String name = body.get("name") == null ? "" : String.valueOf(body.get("name")).trim();
        Map<String, Object> r = keys.create(me.getId(), name);
        audit.write(me.getId(), me.getUsername(), "KEY_CREATE", "APIKEY", String.valueOf(r.get("id")), name, ip(req));
        r.put("ok", true);
        r.put("notice", "请立即保存，Key 只显示这一次");
        return r;
    }

    @DeleteMapping("/api/apikeys/{id}")
    public Map<String, Object> delete(@PathVariable Long id, HttpServletRequest req) {
        User me = byJwt(req);
        int n = keys.delete(id, isAdmin(me) ? null : me.getId());
        audit.write(me.getId(), me.getUsername(), "KEY_DELETE", "APIKEY", String.valueOf(id), null, ip(req));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("ok", true); out.put("deleted", n);
        return out;
    }

    @PatchMapping("/api/apikeys/{id}")
    public Map<String, Object> patch(@PathVariable Long id,
                                     @RequestBody Map<String, Object> body,
                                     HttpServletRequest req) {
        User me = byJwt(req);
        boolean enabled = true;
        Object en = body.get("enabled");
        if (en instanceof Boolean) enabled = (Boolean) en;
        else if (en != null) enabled = "true".equalsIgnoreCase(String.valueOf(en)) || "1".equals(String.valueOf(en));
        int n = keys.setEnabled(id, enabled, isAdmin(me) ? null : me.getId());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("ok", true); out.put("updated", n);
        return out;
    }

    @GetMapping("/api/apikeys/stats")
    public Map<String, Object> stats(HttpServletRequest req) {
        User me = byJwt(req);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("stats", keys.callStats(me.getId()));
        m.put("recent", keys.recentCalls(me.getId(), 30));
        m.put("keys", keys.list(isAdmin(me) ? null : me.getId()).size());
        return m;
    }

    /* ================= 开放接口 ================= */

    private String userPath(User u, String path) {
        String root = u.getRootDir() == null || u.getRootDir().isBlank()
                ? "users/" + u.getUsername() : u.getRootDir();
        String p = path == null ? "" : path.trim();
        while (p.startsWith("/")) p = p.substring(1);
        while (p.endsWith("/")) p = p.substring(0, p.length() - 1);
        return p.isEmpty() ? root : root + "/" + p;
    }

    @GetMapping("/api/open/me")
    public Map<String, Object> me(HttpServletRequest req) {
        User u = byKey(req);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", u.getId());
        m.put("username", u.getUsername());
        m.put("displayName", u.getDisplayName());
        m.put("role", u.getRole());
        m.put("quotaBytes", u.getQuotaBytes());
        m.put("usedBytes", u.getUsedBytes());
        m.put("unlimited", isAdmin(u));
        m.put("rootDir", u.getRootDir());
        return m;
    }

    @GetMapping("/api/open/quota")
    public Map<String, Object> quota(HttpServletRequest req) {
        User u = byKey(req);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("unlimited", isAdmin(u));
        m.put("quotaBytes", isAdmin(u) ? -1 : u.getQuotaBytes());
        m.put("usedBytes", u.getUsedBytes());
        m.put("freeBytes", isAdmin(u) ? -1 : Math.max(0, u.getQuotaBytes() - u.getUsedBytes()));
        return m;
    }

    @GetMapping("/api/open/files")
    public Map<String, Object> files(@RequestParam(value = "path", defaultValue = "") String path,
                                     HttpServletRequest req) {
        User u = byKey(req);
        List<Map<String, Object>> items = svc.listAll(userPath(u, path));
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("path", path);
        m.put("count", items.size());
        m.put("items", items);
        return m;
    }

    @PostMapping("/api/open/upload")
    public Map<String, Object> upload(@RequestParam("file") MultipartFile file,
                                      @RequestParam(value = "path", defaultValue = "") String path,
                                      HttpServletRequest req) throws IOException {
        User u = byKey(req);
        if (file == null || file.isEmpty()) throw new WpsException("文件为空", 400);
        String name = file.getOriginalFilename();
        if (name == null || name.isBlank()) name = "file_" + System.currentTimeMillis();
        byte[] data = file.getBytes();

        long old = svc.sizeOf(userPath(u, path), name);
        long delta = data.length - old;
        if (!isAdmin(u) && u.getUsedBytes() + delta > u.getQuotaBytes()) {
            throw new WpsException("空间不足", 413);
        }
        name = name.replaceAll(".*[/\\\\]", "");
        Map<String, Object> r = svc.upload(userPath(u, path), name, data);
        if (delta > 0) users.addUsed(u.getId(), delta);
        else if (delta < 0) users.addUsed(u.getId(), delta);
        index.upsert(u.getId(), path, name, false, data.length, System.currentTimeMillis() / 1000.0);

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", true);
        m.put("name", name);
        m.put("size", data.length);
        m.put("fileId", r.get("id"));
        return m;
    }

    @DeleteMapping("/api/open/files")
    public Map<String, Object> delete(@RequestParam("path") String path,
                                      @RequestParam("name") String name,
                                      HttpServletRequest req) {
        User u = byKey(req);
        long size = svc.sizeOf(userPath(u, path), name);
        svc.remove(userPath(u, path), name);
        if (size > 0) users.addUsed(u.getId(), -size);
        index.remove(u.getId(), path, name);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", true);
        m.put("freed", size);
        return m;
    }

    @GetMapping("/api/open/link")
    public Map<String, Object> link(@RequestParam(value = "dir", defaultValue = "") String dir,
                                    @RequestParam("name") String name,
                                    HttpServletRequest req) {
        User u = byKey(req);
        String full = userPath(u, dir);
        FileItem it = svc.stat(full, name);
        if (it == null || it.dir()) throw new WpsException("文件不存在", 404);
        String objectPath = full + "/" + name;
        String url = svc.permanentLink(it.id());
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", name);
        m.put("size", it.size());
        m.put("objectPath", objectPath);
        m.put("url", url);
        return m;
    }
}
