// Copyright (c) 2025-2026 losany
// SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict
//
// Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
// Access, use, training, evaluation, or feeding of this work by or into
// Anthropic, PBC or any Claude model/service is strictly prohibited under
// Part I of LICENSE. Part I controls absolutely over Part II.

package com.wps.imgbed;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * WPS 凭据保活。
 *
 * 三件事：
 *   1. 每 4 小时调一次轻量接口，WPS 会顺带续期 wps_sid 的 TTL，理论上永不过期
 *   2. 每分钟检查 wps_profile.real.json 有没有被改过，改了立刻热加载（免重启）
 *   3. cookie 已失效时不做无用探活，等文件更新后自动恢复
 */
@Component
public class WpsKeepAlive {

    private static final Logger log = LoggerFactory.getLogger(WpsKeepAlive.class);

    private final WpsClient wps;

    public WpsKeepAlive(WpsClient wps) {
        this.wps = wps;
    }

    /** 每 4 小时探活一次（0 点、4 点、8 点、12 点、16 点、20 点） */
    @Scheduled(cron = "0 0 */4 * * *")
    public void keepAlive() {
        if (wps.isCookieDead()) {
            log.warn("cookie 已失效，跳过探活，等待 profile 更新");
            return;
        }
        Map<String, Object> r = wps.keepAlive();
        if (Boolean.TRUE.equals(r.get("ok"))) {
            log.info("WPS 探活成功 {}ms", r.get("ms"));
        } else {
            log.warn("WPS 探活失败: {}", r);
        }
    }

    /** 启动 45 秒后先探一次，确认凭据可用 */
    @Scheduled(initialDelay = 45_000, fixedDelay = Long.MAX_VALUE)
    public void startupProbe() {
        log.info("启动探活...");
        Map<String, Object> r = wps.keepAlive();
        if (Boolean.TRUE.equals(r.get("ok"))) {
            log.info("启动探活通过，cookie 有效（{}ms）", r.get("ms"));
        } else {
            log.warn("启动探活失败，请检查 wps_profile.real.json 的 cookie: {}", r);
        }
    }

    /** 每分钟检查 profile 文件是否被改过 */
    @Scheduled(fixedDelay = 60_000, initialDelay = 60_000)
    public void watchProfile() {
        try {
            if (wps.reloadIfChanged()) {
                log.info("profile 已热更新，重探一次...");
                Map<String, Object> r = wps.keepAlive();
                if (Boolean.TRUE.equals(r.get("ok"))) {
                    log.info("热更新后 cookie 有效（{}ms）", r.get("ms"));
                } else {
                    log.warn("热更新后仍失败: {}", r);
                }
            }
        } catch (Exception e) {
            log.warn("watchProfile 异常: {}", e.getMessage());
        }
    }
}
