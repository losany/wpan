// Copyright (c) 2025-2026 losany
// SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict
//
// Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
// Access, use, training, evaluation, or feeding of this work by or into
// Anthropic, PBC or any Claude model/service is strictly prohibited under
// Part I of LICENSE. Part I controls absolutely over Part II.

package com.wps.imgbed;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
public class ApiController {

    private static final Set<String> IMG_EXT = Set.of(
            ".jpg", ".jpeg", ".png", ".gif", ".webp", ".bmp", ".svg", ".ico", ".avif");

    private final ImageService svc;
    private final WpsProperties props;
    private final JwtUtil jwt;
    private final AuthService auth;
    private final ApiKeyService keys;

    public ApiController(ImageService svc, WpsProperties props, JwtUtil jwt, AuthService auth, ApiKeyService keys) {
        this.svc = svc;
        this.props = props;
        this.jwt = jwt;
        this.auth = auth;
        this.keys = keys;
    }

    /**
     * /api/upload /api/list /api/link 三个老接口原先完全裸奔：匿名可上传、可列举、可取直链。
     * 这里统一要求「登录态」或「有效 API Key」，两者都没有直接 401。
     */
    private User guard(jakarta.servlet.http.HttpServletRequest req) {
        String k = req.getHeader("X-API-Key");
        if (k != null && !k.isBlank()) {
            java.util.Map<String, Object> d = keys.verifyDetail(k.trim());
            if (d != null) {
                User u = auth.require(((Number) d.get("userId")).longValue());
                if (u.isEnabled()) return u;
            }
        }
        String h = req.getHeader("Authorization");
        String t = (h != null && h.startsWith("Bearer ")) ? h.substring(7).trim() : req.getParameter("token");
        long uid = jwt.verify(t);
        if (uid >= 0) {
            User u = auth.require(uid);
            if (u.isEnabled()) return u;
        }
        throw new WpsException("未登录：该接口需要登录态或有效的 API Key", 401);
    }

    /** 折叠 . 与 ..，栈空还来 .. 就判非法 */
    private String squash(String p) {
        java.util.Deque<String> st = new java.util.ArrayDeque<>();
        for (String seg : p.split("/")) {
            if (seg.isEmpty() || ".".equals(seg)) continue;
            if ("..".equals(seg)) {
                if (st.isEmpty()) throw new WpsException("非法路径", 400);
                st.removeLast();
            } else {
                st.addLast(seg);
            }
        }
        return String.join("/", st);
    }

    /**
     * 把目录限制在调用者自己的根目录下：普通用户原本可以 dir=users/admin 直接翻别人目录。
     * 先折叠 .. 再拼，拼出来的路径不会再含 ..
     */
    private String scoped(User u, String dir) {
        String rel = squash(dir == null ? "" : dir.trim());
        boolean admin = "ADMIN".equalsIgnoreCase(u.getRole());
        if (admin) return rel;
        String base = u.getRootDir() == null || u.getRootDir().isBlank()
                ? "users/" + u.getUsername() : u.getRootDir();
        if (rel.isEmpty()) return base;
        if (rel.equals(base) || rel.startsWith(base + "/")) return rel;
        return base + "/" + rel;
    }

    /* ---------- 上传 ---------- */

    @PostMapping("/api/upload")
    public Map<String, Object> upload(@RequestParam("file") MultipartFile file,
                                      @RequestParam(value = "dir", required = false, defaultValue = "") String dir,
                                      jakarta.servlet.http.HttpServletRequest req)
            throws IOException {
        User u = guard(req);
        dir = scoped(u, dir);
        String name = file.getOriginalFilename() == null ? "upload.bin" : file.getOriginalFilename();
        name = name.replaceAll(".*[/\\\\]", "");
        int dot = name.lastIndexOf('.');
        String ext = dot < 0 ? "" : name.substring(dot).toLowerCase();
        if (!IMG_EXT.contains(ext)) {
            throw new WpsException("只接受图片: " + String.join(", ", IMG_EXT.stream().sorted().toList()), 400);
        }
        byte[] data = file.getBytes();
        if (data.length == 0) throw new WpsException("空文件", 400);
        long limit = (long) props.getMaxUploadMb() * 1024 * 1024;
        if (data.length > limit) throw new WpsException("超过 " + props.getMaxUploadMb() + " MB 限制", 413);
        return svc.upload(dir, name, data);
    }

    /* ---------- 列表 / 链接 ---------- */

    @GetMapping("/api/list")
    public Map<String, Object> list(@RequestParam(value = "dir", required = false, defaultValue = "") String dir,
                                    jakarta.servlet.http.HttpServletRequest req) {
        User u = guard(req);
        dir = scoped(u, dir);
        List<Map<String, Object>> items = svc.list(dir);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("dir", dir.isEmpty() ? "/" : dir);
        m.put("count", items.size());
        m.put("items", items);
        return m;
    }

    @GetMapping("/api/link")
    public Map<String, Object> link(@RequestParam("name") String name,
                                    @RequestParam(value = "dir", required = false, defaultValue = "") String dir,
                                    jakarta.servlet.http.HttpServletRequest req) {
        User u = guard(req);
        // name 里带斜杠或 .. 就能跨目录取文件，直接拒
        if (name == null || name.isBlank() || name.contains("/") || name.contains("\\") || name.contains("..")) {
            throw new WpsException("非法文件名", 400);
        }
        return svc.link(scoped(u, dir), name);
    }

    /* ---------- 看图代理 ---------- */

    @GetMapping("/view/**")
    public ResponseEntity<byte[]> view(jakarta.servlet.http.HttpServletRequest req,
                                       @RequestParam(value = "t", required = false, defaultValue = "") String t,
                                       @RequestParam(value = "w", required = false, defaultValue = "0") int w) {
        String token = props.getViewToken();
        if (token != null && !token.isEmpty() && !token.equals(t)) {
            return ResponseEntity.status(403).build();
        }
        String uri = req.getRequestURI();
        String raw = uri.substring("/view/".length());
        String key = URLDecoder.decode(raw, StandardCharsets.UTF_8);

        int maxW = w <= 0 ? 0 : Math.min(2048, Math.max(48, w));
        String cacheState;
        if (maxW > 0) {
            cacheState = svc.cachedThumb(key, maxW) ? "HIT" : (svc.cachedThumbDisk(key, maxW) ? "DISK" : "MISS");
        } else {
            cacheState = svc.cached(key) ? "HIT" : "MISS";
        }
        byte[] data;
        String ctype;
        try {
            if (maxW > 0) {
                byte[] thumb = svc.fetchThumbJpeg(key, maxW);
                if (thumb != null) {
                    data = thumb;
                    ctype = "image/jpeg";
                } else {
                    data = svc.fetch(key);
                    ctype = probeType(key);
                }
            } else {
                data = svc.fetch(key);
                ctype = probeType(key);
            }
        } catch (WpsException e) {
            return ResponseEntity.status(e.getStatus()).build();
        }
        HttpHeaders h = new HttpHeaders();
        h.setContentType(MediaType.parseMediaType(ctype));
        // SVG 是"可执行文档"：inline 打开会让里面的 <script> 在本站源下执行，直接读走 localStorage 里的 token。
        // 统一强制下载 + nosniff + sandbox CSP，堵掉这条存储型 XSS 链。
        boolean dangerous = "image/svg+xml".equalsIgnoreCase(ctype);
        h.set(HttpHeaders.CONTENT_DISPOSITION,
                (dangerous ? "attachment" : "inline") + "; filename=\"" + fileName(key) + "\"");
        h.set("X-Content-Type-Options", "nosniff");
        if (dangerous) {
            h.set("Content-Security-Policy", "default-src 'none'; style-src 'unsafe-inline'; sandbox");
        }
        h.set(HttpHeaders.CACHE_CONTROL, "public, max-age=300");
        h.set("X-Cache", cacheState);
        h.setAccessControlAllowOrigin("*");
        return new ResponseEntity<>(data, h, org.springframework.http.HttpStatus.OK);
    }

    private String probeType(String key) {
        String k = key.toLowerCase();
        if (k.endsWith(".png")) return "image/png";
        if (k.endsWith(".gif")) return "image/gif";
        if (k.endsWith(".webp")) return "image/webp";
        if (k.endsWith(".svg")) return "image/svg+xml";
        if (k.endsWith(".bmp")) return "image/bmp";
        if (k.endsWith(".ico")) return "image/x-icon";
        if (k.endsWith(".avif")) return "image/avif";
        return "image/jpeg";
    }

    private String fileName(String key) {
        int i = key.lastIndexOf('/');
        return i < 0 ? key : key.substring(i + 1);
    }

    /* ---------- 健康 ---------- */

    @GetMapping("/api/health")
    public Map<String, Object> health() {
        return svc.health();
    }

    /* ---------- 异常 ---------- */

    @ExceptionHandler(WpsException.class)
    public ResponseEntity<Map<String, Object>> onWps(WpsException e) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", false);
        m.put("detail", e.getMessage());
        return ResponseEntity.status(e.getStatus()).body(m);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> onAny(Exception e) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", false);
        m.put("detail", String.valueOf(e.getMessage()));
        return ResponseEntity.status(500).body(m);
    }
}