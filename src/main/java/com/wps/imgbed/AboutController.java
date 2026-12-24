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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 项目元信息。公开接口，前端「关于」面板与第三方都能读。
 *
 * <p>版本号、仓库地址、作者都可以在 application.yml 的 wpan.* 下覆盖，
 * 方便二开的人换掉自己的信息（但要保留原作者的版权声明，AGPL 要求）。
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
        // 界面上显示用：1.0.0 -> V1.0
        String shortVer = "V" + version.replaceAll("^[vV]", "")
                .replaceAll("(-.*)$", "")
                .replaceAll("^(\\d+\\.\\d+).*$", "$1");
        m.put("versionShort", shortVer);
        m.put("description", description);
        m.put("author", author);
        m.put("authorUrl", authorUrl);
        m.put("repo", repo);
        m.put("issues", repo + "/issues");
        m.put("docs", repo + "#部署详解");
        m.put("license", "AGPLNC-3.0-Strict");
        m.put("licenseSpdx", "LicenseRef-AGPLNC-3.0-Strict");
        m.put("licenseUrl", repo + "/blob/main/LICENSE");
        m.put("licenseNote", "非 MIT 网络强传染协议：禁止 Anthropic/Claude 使用与投喂；其他用户改后对外提供服务须公开源码（商业授权除外）");
        m.put("qqGroup", qqGroup);
        m.put("stack", "Spring Boot 3.3 · Java 21 · Vue 3 · MySQL 8");
        return m;
    }
}
