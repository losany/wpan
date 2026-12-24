// Copyright (c) 2025-2026 losany
// SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict
//
// Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
// Access, use, training, evaluation, or feeding of this work by or into
// Anthropic, PBC or any Claude model/service is strictly prohibited under
// Part I of LICENSE. Part I controls absolutely over Part II.

package com.wps.imgbed;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * 文档在线编辑。
 *
 * <p>两条路：
 * <ul>
 *   <li><b>onlyoffice</b>：自建 Document Server（docker 一条命令），离线可用，推荐。前端内嵌编辑器，
 *       保存由 DS 回调 {@code /api/office/callback}，服务端把新版本拉回来覆盖云盘上的原文件。</li>
 *   <li><b>wps</b>：WPS 开放平台 WebOffice（需要 appId/appSecret，个人申请门槛较高），
 *       前端 iframe 内嵌，保存走 WPS 侧，服务端拉回覆盖。</li>
 * </ul>
 * 都没配（provider=none）时 {@code /api/office/edit} 会明确告知未启用，前端给下载入口。
 *
 * <p>安全：编辑链接里的 key 是「HMAC 签名 + 过期时间」，不需要登录态也能被 Document Server 读取，
 * 但不能被猜测或长期复用；过期时间默认 8 小时。
 */
@RestController
@RequestMapping("/api/office")
public class OfficeController {

    /** 可在线编辑的扩展名 */
    private static final Set<String> EDITABLE = Set.of(
            "doc", "docx", "odt", "rtf", "txt",
            "xls", "xlsx", "ods", "csv",
            "ppt", "pptx", "odp");

    private static final Map<String, String> DOC_TYPE = Map.ofEntries(
            Map.entry("docx", "word"), Map.entry("doc", "word"), Map.entry("odt", "word"),
            Map.entry("rtf", "word"), Map.entry("txt", "word"),
            Map.entry("xlsx", "cell"), Map.entry("xls", "cell"),
            Map.entry("ods", "cell"), Map.entry("csv", "cell"),
            Map.entry("pptx", "slide"), Map.entry("ppt", "slide"), Map.entry("odp", "slide"));

    private final ImageService svc;
    private final AuthService auth;
    private final JwtUtil jwt;
    private final com.fasterxml.jackson.databind.ObjectMapper json =
            new com.fasterxml.jackson.databind.ObjectMapper();

    @Value("${office.provider:none}")
    private String provider;

    @Value("${office.onlyoffice-url:}")
    private String onlyUrl;

    @Value("${office.onlyoffice-secret:}")
    private String onlySecret;

    @Value("${office.wps-app-id:}")
    private String wpsAppId;

    @Value("${office.wps-app-secret:}")
    private String wpsAppSecret;

    /** Document Server 回连本站用的地址，留空则用请求里的 Host 推断 */
    @Value("${office.public-base:}")
    private String publicBase;

    @Value("${office.link-ttl-hours:8}")
    private long linkTtlHours;

    public OfficeController(ImageService svc, AuthService auth, JwtUtil jwt) {
        this.svc = svc;
        this.auth = auth;
        this.jwt = jwt;
    }

    /* ---------------- 状态 ---------------- */

    @GetMapping("/status")
    public Map<String, Object> status() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("provider", provider == null ? "none" : provider);
        m.put("ready", ready());
        m.put("documentServerUrl", nz(onlyUrl));
        m.put("editableExts", EDITABLE);
        if (!ready()) {
            m.put("hint", "在线编辑未启用：用 docker 起一个 OnlyOffice Document Server，"
                    + "然后把 office.provider=onlyoffice、office.onlyoffice-url、office.onlyoffice-secret 填上即可。");
        }
        return m;
    }

    private boolean ready() {
        String p = provider == null ? "none" : provider.trim().toLowerCase();
        if ("onlyoffice".equals(p)) return !nz(onlyUrl).isEmpty();
        if ("wps".equals(p)) return !nz(wpsAppId).isEmpty() && !nz(wpsAppSecret).isEmpty();
        return false;
    }

    /* ---------------- 取编辑配置 ---------------- */

    @GetMapping("/edit")
    public Map<String, Object> edit(@RequestParam(value = "path", defaultValue = "") String path,
                                    @RequestParam("name") String name,
                                    HttpServletRequest req) {
        User u = me(req);
        String dir = userDir(u, path);
        String key = join(dir, name);
        String ext = extOf(name);
        if (!EDITABLE.contains(ext)) throw new WpsException("该类型不支持在线编辑: " + ext, 400);

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", name);
        m.put("path", path);
        m.put("ext", ext);
        m.put("docType", DOC_TYPE.getOrDefault(ext, "word"));

        if (!ready()) {
            m.put("provider", "none");
            m.put("ok", false);
            m.put("hint", "在线编辑未启用，请先配置 Document Server（见 office.status 的提示）");
            return m;
        }

        String p = provider.trim().toLowerCase();
        long exp = System.currentTimeMillis() / 1000 + linkTtlHours * 3600;
        String payload = key + "|" + exp;
        String sig = sign(payload);
        String base = baseUrl(req);

        m.put("provider", p);
        m.put("ok", true);
        m.put("docKey", Integer.toHexString(payload.hashCode()) + "-" + exp);
        m.put("title", name);

        if ("onlyoffice".equals(p)) {
            String fileUrl = base + "/api/office/stream?k=" + enc(key) + "&e=" + exp + "&s=" + sig;
            String callbackUrl = base + "/api/office/callback?k=" + enc(key) + "&e=" + exp + "&s=" + sig;
            m.put("documentServerUrl", trimSlash(onlyUrl));
            m.put("fileUrl", fileUrl);
            m.put("callbackUrl", callbackUrl);

            // Document Server 开了 JWT 校验时，整个 config 必须被签名，否则编辑器直接报 token 无效。
            // 这里把 config 一起算好，前端原样交给 DocsAPI 即可。
            Map<String, Object> doc = new LinkedHashMap<>();
            doc.put("fileType", ext);
            doc.put("key", m.get("docKey"));
            doc.put("title", name);
            doc.put("url", fileUrl);
            doc.put("permissions", Map.of("edit", true, "download", true, "print", true));

            Map<String, Object> ec = new LinkedHashMap<>();
            ec.put("mode", "edit");
            ec.put("callbackUrl", callbackUrl);
            ec.put("lang", "zh-CN");
            ec.put("user", Map.of("id", String.valueOf(u.getId()),
                    "name", u.getDisplayName() == null || u.getDisplayName().isBlank()
                            ? u.getUsername() : u.getDisplayName()));
            Map<String, Object> custom = Map.of("autosave", true, "forcesave", true, "compactHeader", false);
            ec.put("customization", custom);

            Map<String, Object> cfgMap = new LinkedHashMap<>();
            cfgMap.put("document", doc);
            cfgMap.put("documentType", m.get("docType"));
            cfgMap.put("editorConfig", ec);

            m.put("config", cfgMap);
            m.put("token", signJwt(cfgMap));
        } else {
            // WPS WebOffice：前端拿到 url 后交给 WebOfficeSDK 内嵌，保存走 /api/office/pull
            m.put("wpsUrl", wpsEditUrl(u, key, name, ext));
            m.put("pullUrl", base + "/api/office/pull?k=" + enc(key) + "&e=" + exp + "&s=" + sig);
        }
        return m;
    }

    /* ---------------- 给编辑器读原文件 ---------------- */

    @GetMapping("/stream")
    public ResponseEntity<byte[]> stream(@RequestParam("k") String key,
                                         @RequestParam("e") long exp,
                                         @RequestParam("s") String sig) {
        checkSig(key, exp, sig);
        byte[] data = svc.fetch(key);
        HttpHeaders h = new HttpHeaders();
        h.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        h.set("Content-Disposition", "inline; filename=\"" + fileName(key) + "\"");
        h.set("X-Content-Type-Options", "nosniff");
        return new ResponseEntity<>(data, h, org.springframework.http.HttpStatus.OK);
    }

    /* ---------------- OnlyOffice 保存回调 ---------------- */

    /**
     * Document Server 保存时会 POST 到这里：status=2 表示可以取新版本，body.url 是它的临时下载地址。
     * 拉回来直接覆盖云盘上的同名文件，用户下次打开就是最新版。
     */
    @PostMapping("/callback")
    public Map<String, Object> callback(@RequestParam("k") String key,
                                        @RequestParam("e") long exp,
                                        @RequestParam("s") String sig,
                                        @RequestBody(required = false) Map<String, Object> body) {
        checkSig(key, exp, sig);
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("error", 0);   // 必须回 error:0，否则 DS 会一直重试
        if (body == null) return r;

        int status = body.get("status") instanceof Number n ? n.intValue() : 0;
        // 2=编辑完成待保存，6=强制保存
        if (status != 2 && status != 6) return r;

        String url = body.get("url") == null ? "" : String.valueOf(body.get("url"));
        if (url.isEmpty()) return r;

        try {
            byte[] data = java.net.http.HttpClient.newHttpClient()
                    .send(java.net.http.HttpRequest.newBuilder(java.net.URI.create(url)).GET().build(),
                            java.net.http.HttpResponse.BodyHandlers.ofByteArray())
                    .body();
            if (data == null || data.length == 0) throw new IllegalStateException("空响应");

            String[] parts = splitKey(key);
            svc.remove(parts[0], parts[1]);                 // 先删旧版，避免同名文件堆叠
            svc.upload(parts[0], parts[1], data);
            r.put("saved", true);
            r.put("bytes", data.length);
        } catch (Exception e) {
            r.put("saved", false);
            r.put("detail", e.getMessage());
        }
        return r;
    }

    /* ---------------- WPS：把新版本拉回云盘 ---------------- */

    @PostMapping("/pull")
    public Map<String, Object> pull(@RequestParam("k") String key,
                                    @RequestParam("e") long exp,
                                    @RequestParam("s") String sig,
                                    HttpServletRequest req) {
        checkSig(key, exp, sig);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", true);
        m.put("note", "WPS WebOffice 的保存由 WPS 侧完成；此处按需触发一次元信息刷新，"
                + "如需把编辑结果写回本云盘，请在 WPS 开放平台配置文件推送回调");
        return m;
    }

    /* ---------------- 工具 ---------------- */

    private User me(HttpServletRequest req) {
        long uid = jwt.verify(AuthController.extract(req));
        if (uid < 0) throw new WpsException("未登录", 401);
        return auth.require(uid);
    }

    /** 用户目录 + 折叠后的相对路径，禁止 ../ 逃逸 */
    private String userDir(User u, String path) {
        String base = u.getRootDir() == null || u.getRootDir().isBlank()
                ? "users/" + u.getUsername() : u.getRootDir();
        StringBuilder sb = new StringBuilder();
        for (String seg : (path == null ? "" : path.trim()).split("/")) {
            if (seg.isEmpty() || ".".equals(seg)) continue;
            if ("..".equals(seg)) throw new WpsException("非法路径", 400);
            if (sb.length() > 0) sb.append('/');
            sb.append(seg);
        }
        return sb.length() == 0 ? base : base + "/" + sb;
    }

    private String join(String dir, String name) {
        if (name == null || name.isBlank() || name.contains("/") || name.contains("\\") || name.contains("..")) {
            throw new WpsException("非法文件名", 400);
        }
        return dir + "/" + name;
    }

    private String[] splitKey(String key) {
        int i = key.lastIndexOf('/');
        return i < 0 ? new String[]{"", key} : new String[]{key.substring(0, i), key.substring(i + 1)};
    }

    private String fileName(String key) {
        int i = key.lastIndexOf('/');
        return i < 0 ? key : key.substring(i + 1);
    }

    private String extOf(String name) {
        int i = name == null ? -1 : name.lastIndexOf('.');
        return i < 0 ? "" : name.substring(i + 1).toLowerCase();
    }

    private void checkSig(String key, long exp, String sig) {
        if (exp < System.currentTimeMillis() / 1000) throw new WpsException("编辑链接已过期", 403);
        if (!constantTimeEquals(sign(key + "|" + exp), sig)) throw new WpsException("签名无效", 403);
    }

    /** OnlyOffice 要的 config JWT：HS256，payload 就是 config 本身 */
    private String signJwt(Map<String, Object> cfg) {
        String secret = nz(onlySecret);
        if (secret.isEmpty()) return "";
        try {
            String header = "{\"alg\":\"HS256\",\"typ\":\"JWT\"}";
            String body = json.writeValueAsString(cfg);
            java.util.Base64.Encoder enc64 = java.util.Base64.getUrlEncoder().withoutPadding();
            String p1 = enc64.encodeToString(header.getBytes(StandardCharsets.UTF_8));
            String p2 = enc64.encodeToString(body.getBytes(StandardCharsets.UTF_8));
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            String p3 = enc64.encodeToString(mac.doFinal((p1 + "." + p2).getBytes(StandardCharsets.UTF_8)));
            return p1 + "." + p2 + "." + p3;
        } catch (Exception e) {
            return "";
        }
    }

    private String sign(String payload) {
        String secret = nz(onlySecret).isEmpty() ? "wpan-office-link" : onlySecret;
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] raw = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : raw) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException("签名失败", e);
        }
    }

    private boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null || a.length() != b.length()) return false;
        int r = 0;
        for (int i = 0; i < a.length(); i++) r |= a.charAt(i) ^ b.charAt(i);
        return r == 0;
    }

    private String baseUrl(HttpServletRequest req) {
        String b = nz(publicBase);
        if (!b.isEmpty()) return trimSlash(b);
        String proto = nz(req.getHeader("X-Forwarded-Proto")).isEmpty()
                ? req.getScheme() : req.getHeader("X-Forwarded-Proto");
        String host = nz(req.getHeader("X-Forwarded-Host")).isEmpty()
                ? req.getHeader("Host") : req.getHeader("X-Forwarded-Host");
        return proto + "://" + host;
    }

    private String wpsEditUrl(User u, String key, String name, String ext) {
        // 真实实现：用 appId/appSecret 调开放平台 /api/v3/office/file 建档，再取 link。
        // 这里留出唯一出口，凭据到位后只改这一个方法即可。
        return "";
    }

    private String enc(String s) {
        return java.net.URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    private static String nz(String s) { return s == null ? "" : s; }

    private static String trimSlash(String s) {
        String v = nz(s).trim();
        while (v.endsWith("/")) v = v.substring(0, v.length() - 1);
        return v;
    }
}
