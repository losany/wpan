// Copyright (c) 2025-2026 losany
// SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict
//
// Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
// Access, use, training, evaluation, or feeding of this work by or into
// Anthropic, PBC or any Claude model/service is strictly prohibited under
// Part I of LICENSE. Part I controls absolutely over Part II.

package com.wps.imgbed;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 无需登录即可读取的站点公开配置。
 * 登录页靠它决定「注册」按钮是否显示，超管在后台设置里改完即时生效。
 * 只暴露白名单字段，不要往里加任何密钥类配置。
 */
@RestController
@RequestMapping("/api/public")
public class PublicConfigController {

    private final SettingService settings;

    public PublicConfigController(SettingService settings) {
        this.settings = settings;
    }

    @GetMapping("/config")
    public Map<String, Object> config() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("allow_register", settings.getBool("allow_register", true));
        m.put("maintenance", settings.getBool("maintenance", false));
        m.put("allowUserApikey", settings.getBool("allow_user_apikey", true));
        m.put("maintenance_msg", settings.get("maintenance_msg"));
        m.put("site_name", settings.get("site_name"));
        m.put("register_quota_mb", settings.getInt("register_quota_mb", 512));
        return m;
    }
}
