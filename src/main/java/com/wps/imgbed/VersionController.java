// Copyright (c) 2025-2026 losany
// SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict
//
// Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
// Access, use, training, evaluation, or feeding of this work by or into
// Anthropic, PBC or any Claude model/service is strictly prohibited under
// Part I of LICENSE. Part I controls absolutely over Part II.

package com.wps.imgbed;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 版本检查。查 GitHub 上的最新 tag，和当前版本比对，告诉前端有没有更新。
 *
 * <p>设计上的几个考虑：
 * <ul>
 *   <li><b>不自动下载、不自动替换 jar</b> —— 自更新在容器里会把自己删掉，风险太高。
 *       这里只做"告诉你该升了"，具体动作交给人。</li>
 *   <li><b>网络失败静默降级</b> —— 国内访问 api.github.com 经常超时，
 *       查不到就当没有更新，绝不因此报错或拖慢启动。</li>
 *   <li><b>30 分钟缓存</b> —— GitHub 未认证 API 每小时只给 60 次，缓存避免打满。</li>
 *   <li><b>可关</b> —— {@code wpan.update-check-enabled=false} 后完全不发外部请求。</li>
 * </ul>
 */
@RestController
@RequestMapping("/api")
public class VersionController {

    private static final Pattern TAG = Pattern.compile("\"tag_name\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern HTML_URL = Pattern.compile("\"html_url\"\\s*:\\s*\"([^\"]+)\"");

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(4))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    @Value("${wpan.version:1.0.0}")
    private String current;

    @Value("${wpan.repo:https://github.com/losany/wpan}")
    private String repo;

    @Value("${wpan.update-check-enabled:true}")
    private boolean enabled;

    /** 30 分钟缓存，避免把 GitHub 的匿名配额打满 */
    private volatile Map<String, Object> cached;
    private volatile long cachedAt = 0L;

    @GetMapping("/version")
    public Map<String, Object> version(@RequestParam(defaultValue = "false") boolean force) {
        long now = System.currentTimeMillis();
        if (!force && cached != null && now - cachedAt < 30 * 60 * 1000L) {
            return cached;
        }

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("current", current);
        m.put("enabled", enabled);

        if (!enabled) {
            m.put("latest", null);
            m.put("updateAvailable", false);
            m.put("reason", "disabled");
            return m;
        }

        try {
            String tag = fetchLatestTag();
            if (tag == null || tag.isBlank()) {
                m.put("latest", null);
                m.put("updateAvailable", false);
                m.put("reason", "no-release");
            } else {
                String latest = clean(tag);
                m.put("latest", latest);
                m.put("updateAvailable", compare(latest, clean(current)) > 0);
                m.put("tag", tag);
                m.put("url", repo + "/releases/tag/" + tag);
                m.put("notesUrl", repo + "/releases");
            }
        } catch (Exception e) {
            // 网络不通、被墙、超时 —— 都当"没有更新"处理，不打扰用户
            m.put("latest", null);
            m.put("updateAvailable", false);
            m.put("reason", "unreachable");
            m.put("error", shortMsg(e));
        }

        cached = m;
        cachedAt = now;
        return m;
    }

    /** 先查正式 release，没有再退回 tag 列表（很多人只打 tag 不发 release） */
    private String fetchLatestTag() throws Exception {
        String apiBase = repo.replace("https://github.com/", "https://api.github.com/repos/");

        String rel = get(apiBase + "/releases/latest");
        if (rel != null) {
            Matcher t = TAG.matcher(rel);
            if (t.find()) return t.group(1);
        }
        String tags = get(apiBase + "/tags");
        if (tags != null) {
            Matcher t = TAG.matcher(tags);
            if (t.find()) return t.group(1);
        }
        return null;
    }

    private String get(String url) {
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(5))
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "WPan/" + current)
                    .GET()
                    .build();
            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() >= 200 && res.statusCode() < 300) return res.body();
        } catch (Exception ignore) {
            // 交给上层统一降级
        }
        return null;
    }

    /** 去掉 v 前缀和 -beta 之类的后缀，只留数字段 */
    private static String clean(String v) {
        if (v == null) return "0";
        String s = v.trim();
        if (s.startsWith("v") || s.startsWith("V")) s = s.substring(1);
        int dash = s.indexOf('-');
        if (dash > 0) s = s.substring(0, dash);
        return s.isEmpty() ? "0" : s;
    }

    /** 语义化版本比较：1.10.0 > 1.9.2 */
    static int compare(String a, String b) {
        String[] pa = a.split("\\.");
        String[] pb = b.split("\\.");
        int n = Math.max(pa.length, pb.length);
        for (int i = 0; i < n; i++) {
            int x = i < pa.length ? num(pa[i]) : 0;
            int y = i < pb.length ? num(pb[i]) : 0;
            if (x != y) return Integer.compare(x, y);
        }
        return 0;
    }

    private static int num(String s) {
        try {
            return Integer.parseInt(s.replaceAll("[^0-9]", ""));
        } catch (Exception e) {
            return 0;
        }
    }

    private static String shortMsg(Exception e) {
        String m = String.valueOf(e.getMessage());
        return m.length() > 120 ? m.substring(0, 120) : m;
    }
}
