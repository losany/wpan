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
import com.wps.imgbed.mapper.UserMapper;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/files")
public class FileController {

    /** WPS 企业策略会拒绝这些扩展名（下载返回 403），提前拦掉 */
    private static final Set<String> BLOCKED_EXT = Set.of(
            ".bin", ".exe", ".dll", ".so", ".dat", ".iso", ".img",
            ".db", ".sqlite", ".msi", ".jar", ".apk", ".pyc", ".sys", ".drv");

    private final AuthService auth;
    private final AuthController authCtl;
    private final JwtUtil jwt;
    private final ImageService svc;
    private final WpsProperties props;
    private final UserMapper users;
    private final JdbcTemplate jdbc;
    private final WpsClient wps;
    private final FileIndexService index;

    public FileController(AuthService auth, AuthController authCtl, JwtUtil jwt,
                          ImageService svc, WpsProperties props, UserMapper users,
                          JdbcTemplate jdbc, WpsClient wps, FileIndexService index) {
        this.auth = auth;
        this.authCtl = authCtl;
        this.jwt = jwt;
        this.svc = svc;
        this.props = props;
        this.users = users;
        this.jdbc = jdbc;
        this.wps = wps;
        this.index = index;
    }

    /** 直接用 SQL 原子更新已用空间，避免 JPA detached 实体的坑 */
    private long applyUsage(Long uid, long delta) {
        int rows = jdbc.update("update app_user set used_bytes = used_bytes + ? where id = ?", delta, uid);
        Long v = jdbc.queryForObject("select used_bytes from app_user where id = ?", Long.class, uid);
        long cur = v == null ? 0 : v;
        if (cur < 0) {
            jdbc.update("update app_user set used_bytes = 0 where id = ?", uid);
            cur = 0;
        }
        org.slf4j.LoggerFactory.getLogger(FileController.class)
                .info("applyUsage uid={} delta={} rows={} -> used={}", uid, delta, rows, cur);
        return cur;
    }

    private User me(HttpServletRequest req) {
        long uid = jwt.verify(AuthController.extract(req));
        if (uid < 0) throw new WpsException("未登录或登录已过期", 401);
        return auth.require(uid);
    }

    private boolean isAdminRole(User u) {
        return u != null && "ADMIN".equalsIgnoreCase(u.getRole());
    }

    /** 管理员用 asUser 指定要看谁的文件；普通用户只会看到自己 */
    private User ownerOf(User me, String asUser) {
        if (asUser == null || asUser.isBlank() || !isAdminRole(me)) return me;
        User target = users.findByUsername(asUser.trim());
        if (target == null) throw new WpsException("用户不存在: " + asUser, 404);
        return target;
    }

    /** 管理员不受配额限制 */
    private boolean unlimited(User u) { return isAdminRole(u); }

    /** 用户路径 -> WPS 相对路径 */
    private String userPath(User u, String path) {
        String base = u.getRootDir() == null || u.getRootDir().isBlank()
                ? "users/" + u.getUsername() : u.getRootDir();
        String p = path == null ? "" : path.trim();
        // 折叠 .. 并拒绝逃逸：否则 path=../../users/别人 就能读写他人目录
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
        p = String.join("/", st);
        return p.isEmpty() ? base : base + "/" + p;
    }

    /* ---------- 列表 ---------- */

    @GetMapping
    public Map<String, Object> list(@RequestParam(value = "path", defaultValue = "") String path,
                                    @RequestParam(value = "asUser", required = false) String asUser,
                                    HttpServletRequest req) {
        User meUser = me(req);
        User u = ownerOf(meUser, asUser);
        List<Map<String, Object>> items = svc.listAll(userPath(u, path));
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("path", path);
        m.put("owner", u.getUsername());
        m.put("ownerRoot", u.getRootDir());
        m.put("count", items.size());
        m.put("items", items);
        m.put("quota", quotaMap(u, dbUsed(u.getId())));
        return m;
    }

    /* ---------- 单文件链接 ---------- */

    /* ---------- 重命名 ---------- */

    @PostMapping("/rename")
    public Map<String, Object> rename(@RequestBody Map<String, String> body,
                                      HttpServletRequest req) {
        User me = me(req);
        User u = ownerOf(me, body.get("asUser"));
        String path = body.getOrDefault("path", "");
        String name = body.get("name");
        String newName = body.get("newName");
        if (name == null || name.isBlank()) throw new WpsException("缺少 name", 400);
        Map<String, Object> r = svc.rename(userPath(u, path), name, newName);
        index.rename(u.getId(), path, name, newName);
        r.put("path", path);
        return r;
    }

    /* ---------- 移动（支持批量） ---------- */

    @PostMapping("/move")
    @SuppressWarnings("unchecked")
    public Map<String, Object> move(@RequestBody Map<String, Object> body, HttpServletRequest req) {
        User me = me(req);
        User u = ownerOf(me, (String) body.get("asUser"));
        String from = String.valueOf(body.getOrDefault("path", ""));
        String to = String.valueOf(body.getOrDefault("to", ""));
        Object raw = body.get("names");
        java.util.List<String> names = new java.util.ArrayList<>();
        if (raw instanceof java.util.List<?> list) {
            for (Object o : list) if (o != null) names.add(String.valueOf(o));
        } else if (raw instanceof String s && !s.isBlank()) {
            names.add(s);
        }
        Map<String, Object> r = svc.move(userPath(u, from), names, userPath(u, to));
        java.util.Set<String> bad = new java.util.HashSet<>();
        if (r.get("missing") instanceof java.util.Collection<?> c) for (Object o : c) bad.add(String.valueOf(o));
        if (r.get("failed") instanceof java.util.Collection<?> c) for (Object o : c) bad.add(String.valueOf(o));
        for (String n : names) if (!bad.contains(n)) index.move(u.getId(), from, n, to);
        r.put("from", from);
        r.put("to", to);
        return r;
    }
    @GetMapping("/link")
    public Map<String, Object> link(@RequestParam(value = "dir", defaultValue = "") String dir,
                                    @RequestParam("name") String name,
                                    @RequestParam(value = "asUser", required = false) String asUser,
                                    HttpServletRequest req) {
        User u = ownerOf(me(req), asUser);
        String full = userPath(u, dir);
        FileItem it = svc.stat(full, name);
        if (it == null) throw new WpsException("文件不存在", 404);

        // 文件夹：不返回直链（目录没有"直链"），只给分享链接
        if (it.dir()) {
            String key = (full + "/" + name).replaceAll("^/+", "");
            Map<String, Object> dm = new LinkedHashMap<>();
            dm.put("name", name);
            dm.put("dir", true);
            dm.put("objectPath", key);
            dm.put("share", "/share?p=" + key + "&t=" + props.getViewToken());
            return dm;
        }

        String link = svc.permanentLink(it.id());
        String key = full + "/" + name;

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", name);
        m.put("size", it.size());
        m.put("objectPath", full + "/" + name);
        m.put("url", link);
        m.put("view", "/view/" + key + "?t=" + props.getViewToken());
        m.put("share", "/share?p=" + key + "&t=" + props.getViewToken());
        m.put("markdown", "![" + name + "](" + link + ")");
        m.put("html", "<img src=\"" + link + "\" alt=\"" + name + "\" referrerpolicy=\"no-referrer\">");
        return m;
    }

    /* ---------- 上传 ---------- */

    @PostMapping("/upload")
    public Map<String, Object> upload(@RequestParam("file") MultipartFile file,
                                      @RequestParam(value = "path", defaultValue = "") String path,
                                      @RequestParam(value = "asUser", required = false) String asUser,
                                      HttpServletRequest req) throws IOException {
        User u = ownerOf(me(req), asUser);
        String name = file.getOriginalFilename() == null ? "upload.bin" : file.getOriginalFilename();
        name = name.replaceAll(".*[/\\\\]", "");
        int dot = name.lastIndexOf('.');
        String ext = dot < 0 ? "" : name.substring(dot).toLowerCase();
        if (BLOCKED_EXT.contains(ext)) {
            throw new WpsException("不支持该类型（云存储策略限制）: " + ext, 400);
        }
        byte[] data = file.getBytes();
        if (data.length == 0) throw new WpsException("空文件", 400);
        if (data.length > (long) props.getMaxUploadMb() * 1024 * 1024) {
            throw new WpsException("单文件超过 " + props.getMaxUploadMb() + " MB", 413);
        }

        // 配额检查
        long old = svc.sizeOf(userPath(u, path), name);
        long delta = data.length - old;
        if (!unlimited(u) && u.getUsedBytes() + delta > u.getQuotaBytes()) {
            throw new WpsException("空间不足：已用 " + fmt(u.getUsedBytes())
                    + " / 配额 " + fmt(u.getQuotaBytes()), 413);
        }

        Map<String, Object> r = svc.upload(userPath(u, path), name, data);
        long newUsed = applyUsage(u.getId(), delta);
        index.upsert(u.getId(), path, name, false, data.length, System.currentTimeMillis() / 1000.0);
        r.put("quota", quotaMap(u, newUsed));
        return r;
    }

    /* ---------- 新建文件夹 ---------- */

    @PostMapping("/folder")
    public Map<String, Object> folder(@RequestBody Map<String, String> body, HttpServletRequest req) {
        User u = ownerOf(me(req), body.get("asUser"));
        String path = body.getOrDefault("path", "");
        String name = body.get("name");
        if (name == null || name.isBlank()) throw new WpsException("缺少文件夹名", 400);
        if (name.contains("/") || name.contains("\\")) throw new WpsException("名称不能含斜杠", 400);
        svc.mkdir(userPath(u, path), name);
        index.upsert(u.getId(), path, name, true, 0, System.currentTimeMillis() / 1000.0);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", true);
        m.put("name", name);
        return m;
    }

    /* ---------- 删除 ---------- */

    @DeleteMapping
    public Map<String, Object> delete(@RequestParam("path") String path,
                                      @RequestParam("name") String name,
                                      @RequestParam(value = "asUser", required = false) String asUser,
                                      HttpServletRequest req) {
        User u = ownerOf(me(req), asUser);
        long size = svc.sizeOf(userPath(u, path), name);
        svc.remove(userPath(u, path), name);
        long newUsed = applyUsage(u.getId(), -size);
        index.remove(u.getId(), path, name);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", true);
        m.put("freed", size);
        m.put("quota", quotaMap(u, newUsed));
        return m;
    }

    /* ---------- 最近上传（全目录索引，见 FileIndexService） ---------- */

    @GetMapping("/recent")
    public Map<String, Object> recent(@RequestParam(value = "limit", defaultValue = "30") int limit,
                                      @RequestParam(value = "asUser", required = false) String asUser,
                                      HttpServletRequest req) {
        User meUser = me(req);
        User u = ownerOf(meUser, asUser);
        int lim = Math.max(1, Math.min(200, limit));
        if (index.isEmpty(u.getId()) && !index.isRunning(u.getId())) index.startReindex(u);
        List<Map<String, Object>> items = index.recent(u, lim);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("path", "");
        m.put("owner", u.getUsername());
        m.put("ownerRoot", u.getRootDir());
        m.put("count", items.size());
        m.put("items", items);
        m.put("quota", quotaMap(u, dbUsed(u.getId())));
        m.put("stats", index.stats(u));
        m.put("indexing", index.isRunning(u.getId()));
        return m;
    }

    @PostMapping("/reindex")
    public Map<String, Object> reindex(@RequestParam(value = "asUser", required = false) String asUser,
                                       HttpServletRequest req) {
        User meUser = me(req);
        if (!isAdminRole(meUser)) throw new WpsException("仅管理员", 403);
        User u = ownerOf(meUser, asUser);
        boolean started = index.startReindex(u);
        long[] p = index.reindexProgress(u.getId());
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", true);
        m.put("started", started);
        m.put("running", index.isRunning(u.getId()));
        m.put("dirs", p[0]);
        m.put("files", p[1]);
        m.put("queue", p[2]);
        return m;
    }

    /* ---------- 配额 ---------- */

    @GetMapping("/quota")
    public Map<String, Object> quota(HttpServletRequest req) {
        User u = me(req);
        return quotaMap(u, dbUsed(u.getId()));
    }

    private long dbUsed(Long uid) {
        Long v = jdbc.queryForObject("select used_bytes from app_user where id = ?", Long.class, uid);
        return v == null ? 0 : v;
    }

    private Map<String, Object> quotaMap(User u, long used) {
        Map<String, Object> m = new LinkedHashMap<>();
        if (unlimited(u)) {
            m.put("unlimited", true);
            m.put("quotaBytes", -1L);
            m.put("usedBytes", used);
            m.put("freeBytes", -1L);
            m.put("percent", 0);
            return m;
        }
        m.put("unlimited", false);
        long quota = u.getQuotaBytes();
        m.put("quotaBytes", quota);
        m.put("usedBytes", used);
        m.put("freeBytes", Math.max(0, quota - used));
        m.put("percent", quota <= 0 ? 0 : Math.round(used * 10000.0 / quota) / 100.0);
        return m;
    }

    private Map<String, Object> quotaOf(User u) {
        Map<String, Object> m = new LinkedHashMap<>();
        long used = u.getUsedBytes();
        long quota = u.getQuotaBytes();
        m.put("quotaBytes", quota);
        m.put("usedBytes", used);
        m.put("freeBytes", Math.max(0, quota - used));
        m.put("percent", quota <= 0 ? 0 : Math.round(used * 10000.0 / quota) / 100.0);
        return m;
    }

    private String fmt(long b) {
        if (b < 1024) return b + " B";
        if (b < 1024L * 1024) return String.format("%.1f KB", b / 1024.0);
        if (b < 1024L * 1024 * 1024) return String.format("%.1f MB", b / 1048576.0);
        return String.format("%.2f GB", b / 1073741824.0);
    }
}