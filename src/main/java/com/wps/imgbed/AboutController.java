package com.wps.imgbed;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 项目元信息。公开接口，前端「关于」面板与第三方都能读。
 *
 * <p>版本号、仓库地址、作者都可以在 application.yml 的 wpan.* 下覆盖，
 * 方便二开的人换掉自己的信息（记得同时遵守 PolyForm 非商业协议）。
 */
@RestController
@RequestMapping("/api")
public class AboutController {

    @Value("${wpan.name:WPan}")
    private String name;

    @Value("${wpan.version:1.0.0}")
    private String version;

    @Value("${wpan.description:把 WPS 云空间变成你自己的图床}")
    private String description;

    @Value("${wpan.author:losany}")
    private String author;

    @Value("${wpan.author-url:https://github.com/losany}")
    private String authorUrl;

    @Value("${wpan.repo:https://github.com/losany/wpan}")
    private String repo;

    @Value("${wpan.qq-group:}")
    private String qqGroup;

    @GetMapping("/about")
    public Map<String, Object> about() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", name);
        m.put("version", version);
        m.put("description", description);
        m.put("author", author);
        m.put("authorUrl", authorUrl);
        m.put("repo", repo);
        m.put("issues", repo + "/issues");
        m.put("docs", repo + "#部署详解");
        m.put("license", "PolyForm Noncommercial 1.0.0");
        m.put("licenseUrl", repo + "/blob/main/LICENSE");
        m.put("licenseNote", "源码可见，允许个人/非商业使用；商业使用需另行授权");
        m.put("qqGroup", qqGroup);
        m.put("stack", "Spring Boot 3.3 · Java 21 · Vue 3 · MySQL 8");
        return m;
    }
}
