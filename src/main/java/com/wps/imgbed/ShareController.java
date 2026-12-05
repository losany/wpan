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

    @Value("${wps.view-token:wpan}")
    private String viewToken;

    public ShareController(WpsClient wps, ImageService svc) {
        this.wps = wps;
        this.svc = svc;
    }

    @GetMapping("/api/share/info")
    public Map<String, Object> info(@RequestParam("p") String path,
                                    @RequestParam(value = "t", required = false) String t,
                                    @RequestParam(value = "dir", required = false, defaultValue = "false") boolean forceDir) {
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
