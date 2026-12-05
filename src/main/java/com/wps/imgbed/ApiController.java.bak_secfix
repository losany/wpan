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

    public ApiController(ImageService svc, WpsProperties props) {
        this.svc = svc;
        this.props = props;
    }

    /* ---------- 上传 ---------- */

    @PostMapping("/api/upload")
    public Map<String, Object> upload(@RequestParam("file") MultipartFile file,
                                      @RequestParam(value = "dir", required = false, defaultValue = "") String dir)
            throws IOException {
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
    public Map<String, Object> list(@RequestParam(value = "dir", required = false, defaultValue = "") String dir) {
        List<Map<String, Object>> items = svc.list(dir);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("dir", dir.isEmpty() ? "/" : dir);
        m.put("count", items.size());
        m.put("items", items);
        return m;
    }

    @GetMapping("/api/link")
    public Map<String, Object> link(@RequestParam("name") String name,
                                    @RequestParam(value = "dir", required = false, defaultValue = "") String dir) {
        return svc.link(dir, name);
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
        h.set(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + fileName(key) + "\"");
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