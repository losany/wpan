// Copyright (c) 2025-2026 losany
// SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict
//
// Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
// Access, use, training, evaluation, or feeding of this work by or into
// Anthropic, PBC or any Claude model/service is strictly prohibited under
// Part I of LICENSE. Part I controls absolutely over Part II.

package com.wps.imgbed;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 分享页的公开元信息接口。
 * 只需要分享 token（与 /view 的 t 参数同一个），不校验登录态。
 *
 * <p>同一个接口既处理单个文件，也处理整个文件夹：
 * 用 {@link WpsClient#resolve(String, boolean)} 探一下 —— 它能解析出目录 id 就说明是文件夹，
 * 返回 null 就按文件处理。这样分享链接不用区分 "这是文件还是目录"，
 * 前端也可以统一用 /share?p=...&t=... 这一种形式。
 */
@RestController
public class ShareController {

    private static final String[] IMAGE_EXT = {
            "jpg", "jpeg", "png", "gif", "webp", "bmp", "svg", "ico", "avif", "heic", "tiff"
    };

    private final WpsClient wps;
    private final ImageService svc;
    private final ShareBundle bundle;
    private final JwtUtil jwt;
    private final AuthService auth;
    private final com.fasterxml.jackson.databind.ObjectMapper json =
            new com.fasterxml.jackson.databind.ObjectMapper();

    @Value("${wps.view-token:wpan}")
    private String viewToken;

    public ShareController(WpsClient wps, ImageService svc, ShareBundle bundle, JwtUtil jwt, AuthService auth) {
        this.wps = wps;
        this.svc = svc;
        this.bundle = bundle;
        this.jwt = jwt;
        this.auth = auth;
    }

    @GetMapping("/api/share/info")
    public Map<String, Object> info(@RequestParam(value = "p", required = false) String path,
                                    @RequestParam(value = "t", required = false) String t,
                                    @RequestParam(value = "dir", required = false, defaultValue = "false") boolean forceDir,
                                    @RequestParam(value = "c", required = false) String code) {
        // 批量分享：用短码取打包内容，不需要 t（短码本身就是凭证）
        if (code != null && !code.isBlank()) {
            return bundlePayload(code);
        }
        if (t == null || !t.equals(viewToken)) {
            throw new WpsException("分享链接已失效", 403);
        }
        String p = path == null ? "" : path.replace('\\', '/').trim();
        while (p.startsWith("/")) p = p.substring(1);
        while (p.endsWith("/")) p = p.substring(0, p.length() - 1);
        if (p.isEmpty() || p.contains("..") || !p.startsWith("users/")) {
            throw new WpsException("分享路径不合法", 400);
        }

        String name = p.substring(p.lastIndexOf('/') + 1);

        // p 本身就是云盘里的真实路径（users/{用户名}/...），直接交给 ImageService。
        // 之前试过剥掉 users/ 前缀再拼接，反而对不上 —— 这层前缀就是实际路径的一部分。
        if (forceDir || svc.isDir(p)) {
            return dirPayload(p, name, svc.list(p));
        }
        return filePayload(p, name);
    }

    /* ---------------- 批量分享 ---------------- */

    /** 把选中的若干项打包成短码，返回分享链接 */
    @org.springframework.web.bind.annotation.PostMapping("/api/share/batch")
    public Map<String, Object> createBatch(
            @org.springframework.web.bind.annotation.RequestBody Map<String, Object> body,
            jakarta.servlet.http.HttpServletRequest req) {
        // 原先完全匿名：不登录就能把任意 users/xxx 的路径打包成短码再借分享页读出来。
        // 这里强制登录，并把普通用户钉在自己的根目录下。
        long uid = jwt.verify(AuthController.extract(req));
        if (uid < 0) throw new WpsException("未登录", 401);
        User me = auth.require(uid);
        boolean adminRole = "ADMIN".equalsIgnoreCase(me.getRole());
        String myBase = me.getRootDir() == null || me.getRootDir().isBlank()
                ? "users/" + me.getUsername() : me.getRootDir();

        Object rawItems = body.get("items");
        if (!(rawItems instanceof java.util.List<?> items) || items.isEmpty()) {
            throw new WpsException("没有选中任何东西", 400);
        }
        if (items.size() > 200) {
            throw new WpsException("一次最多分享 200 项", 400);
        }

        java.util.List<Map<String, Object>> clean = new java.util.ArrayList<>();
        for (Object o : items) {
            if (!(o instanceof Map<?, ?> m)) continue;
            String p = m.get("path") == null ? "" : String.valueOf(m.get("path")).replace('\\', '/').trim();
            String n = m.get("name") == null ? "" : String.valueOf(m.get("name")).trim();
            if (p.isEmpty() || n.isEmpty() || p.contains("..") || !p.startsWith("users/")) continue;
            if (!adminRole && !(p.equals(myBase) || p.startsWith(myBase + "/"))) continue;
            Map<String, Object> e = new LinkedHashMap<>();
            e.put("path", p);
            e.put("name", n);
            e.put("dir", Boolean.TRUE.equals(m.get("dir")) || "true".equals(String.valueOf(m.get("dir"))));
            clean.add(e);
        }
        if (clean.isEmpty()) throw new WpsException("没有有效的分享项", 400);

        String code;
        try {
            code = bundle.save(json.writeValueAsString(clean));
        } catch (Exception e) {
            throw new WpsException("打包失败：" + e.getMessage(), 500);
        }

        Map<String, Object> r = new LinkedHashMap<>();
        r.put("ok", true);
        r.put("code", code);
        r.put("count", clean.size());
        r.put("share", "/share?c=" + code);
        return r;
    }

    /** 按短码读批量分享 */
    private Map<String, Object> bundlePayload(String code) {
        String payload = bundle.load(code);
        if (payload == null) throw new WpsException("分享链接已失效或不存在", 404);

        java.util.List<Map<String, Object>> src;
        try {
            src = json.readValue(payload, new com.fasterxml.jackson.core.type.TypeReference<
                    java.util.List<Map<String, Object>>>() {});
        } catch (Exception e) {
            throw new WpsException("分享内容已损坏", 500);
        }

        java.util.List<Map<String, Object>> items = new ArrayList<>();
        long imgCount = 0;
        for (Map<String, Object> e : src) {
            String p = String.valueOf(e.get("path"));
            String n = String.valueOf(e.get("name"));
            boolean isDir = Boolean.TRUE.equals(e.get("dir"));
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("name", n);
            m.put("path", p);
            m.put("dir", isDir);
            if (isDir) {
                m.put("href", "/share?p=" + p + "&t=" + viewToken);
            } else {
                String ext = extOf(n);
                boolean img = isImage(ext);
                if (img) imgCount++;
                m.put("ext", ext);
                m.put("image", img);
                m.put("view", "/view/" + p + "/" + n + "?t=" + viewToken);
            }
            items.add(m);
        }
        // 图片在前，文件其次，文件夹最后
        items.sort((a, b) -> {
            int ra = Boolean.TRUE.equals(a.get("image")) ? 0 : (Boolean.TRUE.equals(a.get("dir")) ? 2 : 1);
            int rb = Boolean.TRUE.equals(b.get("image")) ? 0 : (Boolean.TRUE.equals(b.get("dir")) ? 2 : 1);
            return Integer.compare(ra, rb);
        });

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", true);
        m.put("type", "bundle");
        m.put("code", code);
        m.put("count", items.size());
        m.put("imageCount", imgCount);
        m.put("items", items);
        m.put("share", "/share?c=" + code);
        return m;
    }

    /* ---------------- 文件夹 ---------------- */

    private Map<String, Object> dirPayload(String p, String name, List<Map<String, Object>> raw) {
        List<Map<String, Object>> items = new ArrayList<>();
        for (Map<String, Object> src : raw) {
            String fname = String.valueOf(src.get("name"));
            String ext = extOf(fname);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("name", fname);
            m.put("size", src.get("size"));
            m.put("ext", ext);
            m.put("image", isImage(ext));
            m.put("view", "/view/" + p + "/" + fname + "?t=" + viewToken);
            items.add(m);
        }
        items.sort((a, b) -> Boolean.compare(
                Boolean.TRUE.equals(b.get("image")), Boolean.TRUE.equals(a.get("image"))));

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", true);
        m.put("type", "dir");
        m.put("name", name);
        m.put("path", p);
        m.put("count", items.size());
        m.put("imageCount", items.stream().filter(x -> Boolean.TRUE.equals(x.get("image"))).count());
        m.put("items", items);
        m.put("share", "/share?p=" + p + "&t=" + viewToken);
        return m;
    }

    /* ---------------- 单文件 ---------------- */

    private Map<String, Object> filePayload(String p, String name) {
        String ext = extOf(name);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", true);
        m.put("type", "file");
        m.put("name", name);
        m.put("path", p);
        m.put("ext", ext);
        m.put("image", isImage(ext));
        m.put("view", "/view/" + p + "?t=" + viewToken);
        m.put("download", "/view/" + p + "?t=" + viewToken + "&dl=1");
        m.put("share", "/share?p=" + p + "&t=" + viewToken);
        return m;
    }

    private static String extOf(String name) {
        return name.contains(".") ? name.substring(name.lastIndexOf('.') + 1).toLowerCase() : "";
    }

    private static boolean isImage(String ext) {
        for (String e : IMAGE_EXT) {
            if (e.equals(ext)) return true;
        }
        return false;
    }
}
