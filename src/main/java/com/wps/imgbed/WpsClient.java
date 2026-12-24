// Copyright (c) 2025-2026 losany
// SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict
//
// Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
// Access, use, training, evaluation, or feeding of this work by or into
// Anthropic, PBC or any Claude model/service is strictly prohibited under
// Part I of LICENSE. Part I controls absolutely over Part II.

package com.wps.imgbed;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * WPS 云文档私有接口客户端。
 * 协议来自抓包复刻：
 *   上传三步：create_update -> PUT 预授权 URL -> files/file 建档
 *   下载两步：v3 download 取 fileinfo.url -> 无 cookie GET 该 url
 *   列表：v5 + parentid（注意不是 parent_id）
 */
@Component
public class WpsClient {

    private static final Logger log = LoggerFactory.getLogger(WpsClient.class);
    private static final ObjectMapper M = new ObjectMapper();

    private final WpsProperties props;
    private final HttpClient http;

    private String base;
    private String groupId;
    private String cookie;
    private String csrf;
    private Map<String, String> headers = new HashMap<>();
    private Map<String, String> ops = new HashMap<>();

    /** cookie 失效标记（WPS 返回 401/403 时置位） */
    private volatile boolean cookieDead = false;
    private volatile long cookieDeadAt = 0;
    private volatile String cookieDeadReason = "";
    private volatile long profileMtime = 0;
    private volatile long lastKeepAliveAt = 0;
    private volatile String lastKeepAliveResult = "never";

    /** path -> fileId 缓存（不含文件内容） */
    private final Map<String, FileItem> idCache = new ConcurrentHashMap<>();

    /** 按父目录串行化 listDir / findChild，避免大目录被并发重复翻页（2271 个条目 = 46 页） */
    private final Map<String, Object> dirLocks = new ConcurrentHashMap<>();

    /** 父目录最后一次完整 listDir 的时间，for findChild 未命中时避免短时间内反复列目录 */
    private final Map<String, Long> dirListedAt = new ConcurrentHashMap<>();
    private static final long FIND_CHILD_FRESH_MS = 3000L;

    public WpsClient(WpsProperties props) {
        this.props = props;
        this.http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(15))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .version(HttpClient.Version.HTTP_1_1)
                .build();
        reload();
    }

    /* ---------------- profile ---------------- */

    public synchronized void reload() {
        try {
            Path p = Path.of(props.getProfile());
            if (!Files.exists(p)) {
                // 回退到 Python 项目目录下的 profile
                Path alt = Path.of("..", props.getProfile());
                if (Files.exists(alt)) p = alt;
            }
            JsonNode root = M.readTree(Files.readString(p));
            try { this.profileMtime = Files.getLastModifiedTime(p).toMillis(); } catch (Exception ignore) {}
            this.cookieDead = false;
            this.cookieDeadReason = "";
            this.base = root.path("base").asText("https://drive.kdocs.cn");
            this.cookie = root.path("auth").path("cookie").asText("");
            this.csrf = root.path("csrf").asText("");
            this.headers.clear();
            JsonNode h = root.path("auth").path("headers");
            if (h.isObject()) {
                h.fields().forEachRemaining(e -> headers.put(e.getKey(), e.getValue().asText()));
            }
            if (headers.isEmpty()) {
                headers.put("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/158.0.0.0 Safari/537.36");
            }
            this.ops.clear();
            JsonNode o = root.path("ops");
            if (o.isObject()) {
                o.fields().forEachRemaining(e -> {
                    JsonNode v = e.getValue();
                    if (v.isTextual()) ops.put(e.getKey(), v.asText());
                    else if (v.isObject() && v.has("url")) ops.put(e.getKey(), v.get("url").asText());
                });
            }
            // 保留 idCache：profile 重载时文件 id 不会变化，大目录重列一次要几十页
            if (groupId == null || groupId.isBlank()) {
                groupId = props.getGroupId();
            }
            if (groupId == null || groupId.isBlank()) groupId = props.getGroupId();
            log.info("WPS profile loaded: base={} group={} ops={} cookieLen={}",
                    base, groupId, ops.size(), cookie.length());
        } catch (Exception e) {
            throw new WpsException("加载 profile 失败: " + e.getMessage(), 500);
        }
    }

    public String groupId() { return groupId; }
    public void setGroupId(String gid) { this.groupId = gid; }
    public int opCount() { return ops.size(); }

    /* ---------------- HTTP ---------------- */

    private Map<String, String> baseHeaders(boolean withCookie) {
        Map<String, String> h = new HashMap<>(headers);
        if (withCookie && cookie != null && !cookie.isBlank()) {
            h.put("Cookie", cookie);
        }
        return h;
    }

    private HttpResponse<byte[]> send(String method, String url, byte[] body,
                                      Map<String, String> extra, boolean withCookie) {
        try {
            HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(props.getTimeoutSeconds()));
            baseHeaders(withCookie).forEach(b::header);
            if (extra != null) extra.forEach(b::header);
            HttpRequest.BodyPublisher pub = (body == null || body.length == 0)
                    ? HttpRequest.BodyPublishers.noBody()
                    : HttpRequest.BodyPublishers.ofByteArray(body);
            b.method(method, pub);
            HttpResponse<byte[]> resp = http.send(b.build(), HttpResponse.BodyHandlers.ofByteArray());
            int sc = resp.statusCode();
            if (withCookie && (sc == 401 || sc == 403)) {
                this.cookieDead = true;
                this.cookieDeadAt = System.currentTimeMillis();
                this.cookieDeadReason = "云端返回 " + sc + "，凭据已失效";
                log.warn("WPS 鉴权失败: {} {} -> HTTP {}", method, url, sc);
            } else if (withCookie && sc < 400 && cookieDead) {
                this.cookieDead = false;
                this.cookieDeadReason = "";
                log.info("WPS 鉴权已恢复");
            }
            return resp;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new WpsException("请求被中断 " + method + " " + url, 502);
        } catch (IOException e) {
            throw new WpsException("请求失败 " + method + " " + url + " : " + e.getMessage(), 502);
        }
    }

    private String render(String op, String parentId, String fileId, String name) {
        String tpl = ops.get(op);
        if (tpl == null) throw new WpsException("profile 缺少操作: " + op, 500);
        return tpl.replace("{group_id}", groupId)
                  .replace("{parent_id}", parentId == null ? "0" : parentId)
                  .replace("{file_id}", fileId == null ? "" : fileId)
                  .replace("{name}", name == null ? "" : name);
    }

    /* ---------------- 保活 / 自愈 ---------------- */

    public boolean isCookieDead() { return cookieDead; }
    public long getCookieDeadAt() { return cookieDeadAt; }
    public String getCookieDeadReason() { return cookieDeadReason; }
    public long getProfileMtime() { return profileMtime; }
    public long getLastKeepAliveAt() { return lastKeepAliveAt; }
    public String getLastKeepAliveResult() { return lastKeepAliveResult; }
    public long getGroupIdNumeric() {
        try { return Long.parseLong(groupId); } catch (Exception e) { return 0L; }
    }

    /** 探活：调一次轻量接口，WPS 会顺带续期 wps_sid 的 TTL */
    public synchronized Map<String, Object> keepAlive() {
        Map<String, Object> m = new LinkedHashMap<>();
        long t0 = System.currentTimeMillis();
        try {
            HttpResponse<byte[]> r = send("GET", base + "/api/v3/groups", null, null, true);
            lastKeepAliveAt = System.currentTimeMillis();
            if (r.statusCode() < 400) {
                lastKeepAliveResult = "ok";
                m.put("ok", true);
                m.put("http", r.statusCode());
                m.put("ms", lastKeepAliveAt - t0);
                m.put("cookieDead", cookieDead);
            } else {
                lastKeepAliveResult = "http_" + r.statusCode();
                m.put("ok", false);
                m.put("http", r.statusCode());
                m.put("detail", snippet(r.body()));
            }
        } catch (Exception e) {
            lastKeepAliveAt = System.currentTimeMillis();
            lastKeepAliveResult = "error";
            m.put("ok", false);
            m.put("detail", e.getMessage());
        }
        return m;
    }

    /** profile 文件被改过就重载（免重启换 cookie） */
    public synchronized boolean reloadIfChanged() {
        try {
            Path p = Path.of(props.getProfile());
            if (!Files.exists(p)) {
                Path alt = Path.of("..", props.getProfile());
                if (Files.exists(alt)) p = alt; else return false;
            }
            long mt = Files.getLastModifiedTime(p).toMillis();
            if (mt != profileMtime) {
                log.info("检测到 profile 变化，重新加载 cookie (mtime {} -> {})", profileMtime, mt);
                reload();
                return true;
            }
        } catch (Exception e) {
            log.warn("检查 profile 变化失败: {}", e.getMessage());
        }
        return false;
    }

    /** 用新的 cookie 覆盖 profile 文件并立即生效（免重启换凭据） */
    public synchronized Map<String, Object> updateCredential(String newCookie, String newCsrf) {
        Map<String, Object> out = new LinkedHashMap<>();
        String ck = newCookie == null ? "" : newCookie.trim();
        if (ck.isEmpty()) throw new WpsException("cookie 不能为空", 400);
        if (!ck.contains("wps_sid=")) throw new WpsException("cookie 里没有 sid，请从浏览器复制完整的 Cookie 请求头", 400);
        if (ck.length() < 100) throw new WpsException("cookie 长度异常（" + ck.length() + "），请确认复制完整", 400);

        Path p = Path.of(props.getProfile());
        if (!Files.exists(p)) {
            Path alt = Path.of("..", props.getProfile());
            if (Files.exists(alt)) p = alt; else throw new WpsException("找不到 profile 文件", 500);
        }
        try {
            ObjectMapper om = new ObjectMapper();
            ObjectNode root = (ObjectNode) om.readTree(Files.readString(p));

            ObjectNode auth = root.has("auth") && root.get("auth").isObject()
                    ? (ObjectNode) root.get("auth") : root.putObject("auth");
            auth.put("cookie", ck);

            // csrf：优先用传入的，否则从 cookie 里抓 csrf=xxx
            String csrf = newCsrf == null ? "" : newCsrf.trim();
            if (csrf.isEmpty()) {
                for (String seg : ck.split(";")) {
                    String t = seg.trim();
                    if (t.startsWith("csrf=")) { csrf = t.substring(5); break; }
                }
            }
            if (!csrf.isEmpty()) root.put("csrf", csrf);

            String json = om.writerWithDefaultPrettyPrinter().writeValueAsString(root);
            Files.writeString(p, json, StandardCharsets.UTF_8);

            reload();
            out.put("ok", true);
            out.put("cookieLen", ck.length());
            out.put("csrfLen", csrf.length());
            out.put("profile", p.toAbsolutePath().toString());
        } catch (WpsException e) {
            throw e;
        } catch (Exception e) {
            throw new WpsException("写入 profile 失败: " + e.getMessage(), 500);
        }
        return out;
    }

    /* ---------------- 列表 ---------------- */

    public List<FileItem> listDir(String parentId) {
        String pid = parentId == null ? "0" : parentId;
        Object lock = dirLocks.computeIfAbsent(pid, k -> new Object());
        synchronized (lock) {
            return listDir0(pid);
        }
    }

    private List<FileItem> listDir0(String parentId) {
        List<FileItem> out = new ArrayList<>();
        int offset = 0, pageSize = 50;
        String tpl = ops.get("list");
        if (tpl == null) throw new WpsException("profile 缺少 list 操作", 500);
        for (int guard = 0; guard < 2000; guard++) {
            String url = render("list", parentId, null, null)
                    .replace("offset=0", "offset=" + offset)
                    .replace("count=50", "count=" + pageSize);
            HttpResponse<byte[]> r = null;
            WpsException lastErr = null;
            for (int attempt = 0; attempt < 3; attempt++) {
                try {
                    r = send("GET", url, null, null, true);
                    lastErr = null;
                    break;
                } catch (WpsException e) {
                    lastErr = e;
                    if (attempt < 2) {
                        try { Thread.sleep(400L * (attempt + 1)); } catch (InterruptedException ie) {
                            Thread.currentThread().interrupt();
                            throw e;
                        }
                    }
                }
            }
            if (lastErr != null) throw lastErr;
            if (r.statusCode() >= 400) {
                throw new WpsException("list 失败 HTTP " + r.statusCode() + ": "
                        + snippet(r.body()), r.statusCode());
            }
            List<FileItem> page = parseItems(r.body());
            out.addAll(page);
            if (page.size() < pageSize) break;
            offset += pageSize;
        }
        for (FileItem it : out) {
            if (it.id() != null && !it.id().isBlank() && it.name() != null) {
                idCache.put(parentId + "/" + it.name(), it);
            }
        }
        dirListedAt.put(parentId, System.currentTimeMillis());
        return out;
    }

    private List<FileItem> parseItems(byte[] body) {
        List<FileItem> out = new ArrayList<>();
        try {
            JsonNode root = M.readTree(body);
            JsonNode arr = findArray(root, 0);
            if (arr == null) return out;
            for (JsonNode n : arr) {
                String id = pick(n, "id", "fileid", "fid", "file_id");
                String name = pick(n, "fname", "name", "filename");
                long size = 0;
                try { size = Long.parseLong(pick(n, "fsize", "size").isEmpty() ? "0" : pick(n, "fsize", "size")); }
                catch (NumberFormatException ignore) {}
                String ftype = pick(n, "ftype", "type");
                boolean dir = ftype.equalsIgnoreCase("folder") || ftype.equalsIgnoreCase("dir");
                double mt = 0;
                try { mt = Double.parseDouble(pick(n, "mtime", "ctime").isEmpty() ? "0" : pick(n, "mtime", "ctime")); }
                catch (NumberFormatException ignore) {}
                if (!id.isEmpty() && !name.isEmpty()) {
                    out.add(new FileItem(id, name, size, dir, mt));
                }
            }
        } catch (IOException e) {
            throw new WpsException("解析列表失败: " + e.getMessage(), 502);
        }
        return out;
    }

    private JsonNode findArray(JsonNode n, int depth) {
        if (depth > 8 || n == null) return null;
        if (n.isArray()) {
            if (n.size() > 0 && n.get(0).isObject()) return n;
            for (JsonNode x : n) {
                JsonNode r = findArray(x, depth + 1);
                if (r != null) return r;
            }
            return null;
        }
        if (n.isObject()) {
            for (String k : new String[]{"files", "items", "list", "children", "entries", "records", "data"}) {
                JsonNode v = n.get(k);
                if (v != null && (v.isArray() || v.isObject())) {
                    JsonNode r = findArray(v, depth + 1);
                    if (r != null) return r;
                }
            }
            for (JsonNode v : n) {
                if (v.isArray() || v.isObject()) {
                    JsonNode r = findArray(v, depth + 1);
                    if (r != null) return r;
                }
            }
        }
        return null;
    }

    private String pick(JsonNode n, String... keys) {
        for (String k : keys) {
            JsonNode v = n.get(k);
            if (v != null && !v.isNull() && !v.asText().isEmpty()) return v.asText();
        }
        return "";
    }

    /* ---------------- 目录 ---------------- */

    public String mkdir(String parentId, String name) {
        String url = render("mkdir", parentId, null, null);
        ObjectNode p = M.createObjectNode();
        p.put("groupid", Long.parseLong(groupId));
        p.put("parentid", Long.parseLong(parentId));
        p.put("name", name);
        p.put("parsed", true);
        p.put("owner", true);
        p.put("csrfmiddlewaretoken", csrf);
        HttpResponse<byte[]> r = send("POST", url, toBytes(p), jsonHeader(), true);
        if (r.statusCode() >= 400) {
            throw new WpsException("mkdir 失败 HTTP " + r.statusCode() + ": " + snippet(r.body()), r.statusCode());
        }
        String id = extractId(r.body());
        if (id.isEmpty()) throw new WpsException("mkdir 没返回 id: " + snippet(r.body()), 502);
        idCache.put(parentId + "/" + name, new FileItem(id, name, 0, true, 0));
        return id;
    }

    /**
     * 批量移动（同一 group 内）。profile 里 move 接口标注 verified=false，
     * 调用失败由上层回退到「下载→上传→删除」。
     */
    public void batchMove(java.util.List<String> fileIds, String srcParentId, String dstParentId) {
        if (fileIds == null || fileIds.isEmpty()) return;
        String url = render("move", srcParentId, null, null);
        ObjectNode p = M.createObjectNode();
        ArrayNode ids = p.putArray("fileids");
        for (String id : fileIds) ids.add(Long.parseLong(id));
        p.put("groupid", Long.parseLong(groupId));
        p.put("parentid", Long.parseLong(srcParentId));
        p.put("dst_groupid", Long.parseLong(groupId));
        p.put("dst_parentid", Long.parseLong(dstParentId));
        p.put("csrfmiddlewaretoken", csrf);
        HttpResponse<byte[]> r = send("POST", url, toBytes(p), jsonHeader(), true);
        if (r.statusCode() >= 400) {
            throw new WpsException("move 失败 HTTP " + r.statusCode() + ": " + snippet(r.body()), r.statusCode());
        }
    }
    private String extractId(byte[] body) {
        try {
            JsonNode n = M.readTree(body);
            String[] keys = {"id", "fileid", "fid", "file_id"};
            for (String k : keys) {
                JsonNode v = n.get(k);
                if (v != null && !v.isNull() && !v.asText().isEmpty()) return v.asText();
            }
            List<JsonNode> objs = new ArrayList<>();
            collectObjects(n, objs, 0);
            for (JsonNode o : objs) {
                for (String k : keys) {
                    JsonNode v = o.get(k);
                    if (v != null && !v.isNull() && !v.asText().isEmpty()) return v.asText();
                }
            }
        } catch (Exception ignore) {}
        return "";
    }

    private void collectObjects(JsonNode n, List<JsonNode> out, int depth) {
        if (depth > 6 || n == null) return;
        if (n.isObject()) {
            out.add(n);
            n.forEach(v -> collectObjects(v, out, depth + 1));
        } else if (n.isArray()) {
            n.forEach(v -> collectObjects(v, out, depth + 1));
        }
    }

    public FileItem findChild(String parentId, String name) {
        String pid = parentId == null ? "0" : parentId;
        String key = pid + "/" + name;
        FileItem cached = idCache.get(key);
        if (cached != null) return cached;
        Object lock = dirLocks.computeIfAbsent(pid, k -> new Object());
        synchronized (lock) {
            cached = idCache.get(key);
            if (cached != null) return cached;
            Long listedAt = dirListedAt.get(pid);
            if (listedAt != null && System.currentTimeMillis() - listedAt < FIND_CHILD_FRESH_MS) return null;
            for (FileItem it : listDir(pid)) {
                if (it.name().equals(name)) return it;
            }
            return null;
        }
    }

    public String resolve(String path, boolean create) {
        String cur = "0";
        if (path == null || path.isBlank()) return cur;
        for (String seg : path.split("/")) {
            if (seg.isBlank()) continue;
            FileItem c = findChild(cur, seg);
            if (c == null) {
                if (!create) return null;
                synchronized (this) {
                    c = findChild(cur, seg);
                    if (c == null) {
                        cur = mkdir(cur, seg);
                        continue;
                    }
                }
            }
            cur = c.id();
        }
        return cur;
    }

    /* ---------------- 上传 ---------------- */

    public FileItem upload(String parentId, String name, byte[] data) {
        String md5 = md5hex(data);
        String sha1 = sha1hex(data);
        long gid = Long.parseLong(groupId);
        long pid = Long.parseLong(parentId);

        // ---- step 1: create_update
        ObjectNode p1 = M.createObjectNode();
        p1.put("groupid", gid);
        p1.put("parentid", pid);
        p1.putArray("parent_path");
        p1.put("size", data.length);
        p1.put("name", name);
        p1.put("req_by_internal", false);
        p1.put("client_stores", "ks3,ks3sh");
        p1.put("contenttype", "application/octet-stream");
        p1.put("startswithfilename", name);
        p1.put("successactionstatus", 201);
        p1.put("group_id", gid);
        p1.put("parent_id", pid);
        p1.put("file_id", 0);
        p1.put("with_rapid", true);
        p1.putArray("tried_store");
        p1.put("md5", md5);
        p1.put("csrfmiddlewaretoken", csrf);

        HttpResponse<byte[]> r1 = send("PUT", base + "/api/v5/files/upload/create_update",
                toBytes(p1), jsonHeader(), true);
        if (r1.statusCode() >= 400) {
            throw new WpsException("create_update 失败 HTTP " + r1.statusCode() + ": " + snippet(r1.body()), r1.statusCode());
        }
        JsonNode plan;
        try { plan = M.readTree(r1.body()); } catch (IOException e) { throw new WpsException("解析 create_update 失败", 502); }
        String upUrl = plan.path("url").asText("");
        if (upUrl.isEmpty()) throw new WpsException("create_update 没返回上传地址: " + snippet(r1.body()), 502);

        Map<String, String> upHeaders = new HashMap<>();
        JsonNode rh = plan.path("request").path("headers");
        if (rh.isObject()) rh.fields().forEachRemaining(e -> upHeaders.put(e.getKey(), e.getValue().asText()));

        // ---- step 2: PUT 到对象存储
        HttpResponse<byte[]> r2 = send("PUT", upUrl, data, upHeaders, false);
        if (r2.statusCode() >= 400) {
            throw new WpsException("PUT 对象存储失败 HTTP " + r2.statusCode() + ": " + snippet(r2.body()), r2.statusCode());
        }
        String etag = r2.headers().firstValue("ETag").orElse("\"" + md5 + "\"");
        if (!etag.startsWith("\"")) etag = "\"" + etag + "\"";
        String key = r2.headers().firstValue("newfilename").orElse(name);

        // ---- step 3: 建档
        ObjectNode p3 = M.createObjectNode();
        p3.put("key", key);
        p3.put("groupid", gid);
        p3.put("parentid", pid);
        p3.putArray("parent_path");
        p3.put("name", name);
        p3.put("isUpNewVer", false);
        p3.put("etag", etag);
        p3.put("store", plan.path("store").asText("ks3"));
        p3.put("size", data.length);
        p3.put("sha1", sha1);
        p3.putNull("apiErrorInfo");
        p3.put("csrfmiddlewaretoken", csrf);

        HttpResponse<byte[]> r3 = send("POST", base + "/api/v5/files/file", toBytes(p3), jsonHeader(), true);
        if (r3.statusCode() >= 400) {
            throw new WpsException("建档失败 HTTP " + r3.statusCode() + ": " + snippet(r3.body()), r3.statusCode());
        }
        String id = extractId(r3.body());
        if (id.isEmpty()) throw new WpsException("建档没返回 id: " + snippet(r3.body()), 502);
        idCache.put(parentId + "/" + name,
                new FileItem(id, name, data.length, false, System.currentTimeMillis() / 1000.0));
        return new FileItem(id, name, data.length, false, System.currentTimeMillis() / 1000.0);
    }

    /* ---------------- 下载 ---------------- */

    public String downloadUrl(String fileId) {
        String url = render("download_url", null, fileId, null);
        HttpResponse<byte[]> r = send("GET", url, null, null, true);
        if (r.statusCode() >= 400) {
            throw new WpsException("取下载地址失败 HTTP " + r.statusCode() + ": " + snippet(r.body()), r.statusCode());
        }
        try {
            JsonNode n = M.readTree(r.body()).path("fileinfo");
            return n.path("url").asText("");
        } catch (IOException e) {
            return "";
        }
    }

    public byte[] download(String fileId) {
        String url = downloadUrl(fileId);
        if (url.isEmpty()) throw new WpsException("没有下载地址", 502);
        HttpResponse<byte[]> r = send("GET", url, null, null, false);
        if (r.statusCode() >= 400) {
            throw new WpsException("下载失败 HTTP " + r.statusCode(), r.statusCode());
        }
        return r.body();
    }

    public void delete(String fileId) {
        String url = render("delete", null, fileId, null);
        HttpResponse<byte[]> r = send("DELETE", url, null, null, true);
        if (r.statusCode() >= 400) {
            throw new WpsException("删除失败 HTTP " + r.statusCode() + ": " + snippet(r.body()), r.statusCode());
        }
    }

    /* ---------------- 容量 ---------------- */

    private volatile String corpId = null;

    /** 从 /api/v3/groups 拿 corp_id（缓存） */
    public String corpId() {
        if (corpId != null) return corpId;
        try {
            HttpResponse<byte[]> r = send("GET", base + "/api/v3/groups", null, null, true);
            if (r.statusCode() < 400) {
                JsonNode gs = M.readTree(r.body()).path("groups");
                if (gs.isArray() && gs.size() > 0) {
                    String c = gs.get(0).path("corpid").asText("");
                    if (!c.isEmpty() && !"0".equals(c)) { corpId = c; return c; }
                }
            }
        } catch (Exception e) {
            log.warn("拿 corpId 失败: {}", e.getMessage());
        }
        return "";
    }

    /** 学校/企业空间容量（真实总池）：{companyName, serviceName, spaceTotal, spaceUsed, spaceUsedPercent} */
    public java.util.Map<String, Object> orgSpace() {
        java.util.Map<String, Object> m = new java.util.LinkedHashMap<>();
        String cid = corpId();
        if (cid.isEmpty()) { m.put("error", "拿不到 corpid"); return m; }
        try {
            HttpResponse<byte[]> r = send("GET",
                    "https://plussvr.kdocs.cn/compose/v1/u/companies/batch/service-space?comp_ids=" + cid + "&fields=comp_category,store_info",
                    null, null, true);
            if (r.statusCode() < 400) {
                JsonNode info = M.readTree(r.body()).path("info");
                if (info.isArray() && info.size() > 0) {
                    JsonNode c = info.get(0);
                    m.put("category", c.path("comp_category").asText(""));
                    m.put("companyName", c.path("company_name").asText(""));
                    m.put("serviceName", c.path("service_desc").asText(""));
                    m.put("spaceTotal", c.path("space_total").asLong(0));
                    m.put("spaceUsed", c.path("space_used").asLong(0));
                    m.put("spaceUsedPercent", c.path("space_used_percentage").asText(""));
                    m.put("userTotal", c.path("user_total").asLong(0));
                    m.put("userLimit", c.path("user_limit").asLong(0));
                } else {
                    m.put("error", "公司信息为空");
                }
            } else {
                m.put("error", "HTTP " + r.statusCode());
            }
        } catch (Exception e) {
            m.put("error", String.valueOf(e.getMessage()));
        }
        return m;
    }

    /** 企业总量：{quota:-1 表示无限, usage} */
    public java.util.Map<String, Object> corpUsage() {
        java.util.Map<String, Object> m = new java.util.LinkedHashMap<>();
        String cid = corpId();
        if (cid.isEmpty()) { m.put("error", "拿不到 corpid"); return m; }
        try {
            HttpResponse<byte[]> r = send("GET",
                    "https://plussvr.kdocs.cn/spaces/v2/user/spaces/usage/companies/" + cid,
                    null, null, true);
            if (r.statusCode() < 400) {
                JsonNode n = M.readTree(r.body());
                m.put("corpId", cid);
                m.put("quota", n.path("quota").asLong(-1));
                m.put("usage", n.path("usage").asLong(0));
            } else {
                m.put("error", "HTTP " + r.statusCode());
            }
        } catch (Exception e) {
            m.put("error", String.valueOf(e.getMessage()));
        }
        return m;
    }

    /** 个人空间：{name, total, used} */
    public java.util.Map<String, Object> personalSpace() {
        java.util.Map<String, Object> m = new java.util.LinkedHashMap<>();
        try {
            HttpResponse<byte[]> r = send("GET", base + "/api/v3/spaces", null, null, true);
            if (r.statusCode() < 400) {
                JsonNode n = M.readTree(r.body());
                m.put("name", n.path("name").asText(""));
                m.put("total", n.path("total").asLong(0));
                m.put("used", n.path("used").asLong(0));
            } else {
                m.put("error", "HTTP " + r.statusCode());
            }
        } catch (Exception e) {
            m.put("error", String.valueOf(e.getMessage()));
        }
        return m;
    }

    /* ---------------- 工具 ---------------- */

    private Map<String, String> jsonHeader() {
        Map<String, String> h = new HashMap<>();
        h.put("Content-Type", "application/json");
        return h;
    }

    private byte[] toBytes(ObjectNode n) {
        try { return M.writeValueAsBytes(n); } catch (Exception e) { throw new WpsException("序列化失败"); }
    }

    private String snippet(byte[] b) {
        String s = new String(b == null ? new byte[0] : b, java.nio.charset.StandardCharsets.UTF_8);
        return s.length() > 300 ? s.substring(0, 300) : s;
    }

    private String md5hex(byte[] d) {
        try {
            return hex(MessageDigest.getInstance("MD5").digest(d));
        } catch (Exception e) { throw new WpsException("md5 计算失败"); }
    }

    private String sha1hex(byte[] d) {
        try {
            return hex(MessageDigest.getInstance("SHA-1").digest(d));
        } catch (Exception e) { throw new WpsException("sha1 计算失败"); }
    }

    private String hex(byte[] b) {
        StringBuilder sb = new StringBuilder(b.length * 2);
        for (byte x : b) sb.append(String.format("%02x", x));
        return sb.toString();
    }
}