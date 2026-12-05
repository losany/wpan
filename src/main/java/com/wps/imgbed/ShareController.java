package com.wps.imgbed;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 分享页的公开元信息接口。
 * 只需要分享 token（与 /view 的 t 参数同一个），不校验登录态。
 */
@RestController
public class ShareController {

    private static final String[] IMAGE_EXT = {
            "jpg", "jpeg", "png", "gif", "webp", "bmp", "svg", "ico", "avif", "heic", "tiff"
    };

    @Value("${wps.view-token:panbed}")
    private String viewToken;

    @GetMapping("/api/share/info")
    public Map<String, Object> info(@RequestParam("p") String path,
                                    @RequestParam(value = "t", required = false) String t) {
        if (t == null || !t.equals(viewToken)) {
            throw new WpsException("分享链接已失效", 403);
        }
        String p = path == null ? "" : path.replace('\\', '/').trim();
        while (p.startsWith("/")) p = p.substring(1);
        if (p.isEmpty() || p.contains("..") || p.startsWith("/") || !p.startsWith("users/")) {
            throw new WpsException("分享路径不合法", 400);
        }
        String name = p.substring(p.lastIndexOf('/') + 1);
        String ext = name.contains(".") ? name.substring(name.lastIndexOf('.') + 1).toLowerCase() : "";
        boolean image = false;
        for (String e : IMAGE_EXT) {
            if (e.equals(ext)) { image = true; break; }
        }

        String view = "/view/" + p + "?t=" + viewToken;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", true);
        m.put("name", name);
        m.put("path", p);
        m.put("ext", ext);
        m.put("image", image);
        m.put("view", view);
        m.put("share", "/share?p=" + p + "&t=" + viewToken);
        return m;
    }
}