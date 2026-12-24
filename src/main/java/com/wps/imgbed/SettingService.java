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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.*;

/** 系统设置：键值对存 DB，改完即时生效 */
@Service
public class SettingService {

    private static final Logger log = LoggerFactory.getLogger(SettingService.class);
    private final JdbcTemplate jdbc;

    public static final Map<String, String> DEFAULTS;
    static {
        Map<String, String> d = new LinkedHashMap<>();
        d.put("allow_register", "true");
        d.put("allow_user_apikey", "true");
        d.put("maintenance", "false");
        d.put("maintenance_msg", "系统维护中，请稍后再试");
        d.put("max_upload_mb", "20");
        d.put("register_quota_mb", "512");
        d.put("quota_free_mb", "512");
        d.put("quota_vip_mb", "10240");
        d.put("quota_svip_mb", "102400");
        d.put("site_name", "WPan");
        DEFAULTS = Collections.unmodifiableMap(d);
    }

    public SettingService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        init();
    }

    private void init() {
        try {
            jdbc.execute("create table if not exists app_setting ("
                    + "k varchar(64) primary key, v varchar(512), updated_at datetime)");
        } catch (Exception e) { log.warn("建表失败: {}", e.getMessage()); }
    }

    public String get(String k) {
        try {
            List<String> vs = jdbc.queryForList("select v from app_setting where k = ?", String.class, k);
            if (!vs.isEmpty() && vs.get(0) != null && !vs.get(0).isEmpty()) return vs.get(0);
        } catch (Exception ignore) {}
        return DEFAULTS.getOrDefault(k, "");
    }

    public int getInt(String k, int def) {
        try { return Integer.parseInt(get(k).trim()); } catch (Exception e) { return def; }
    }

    public boolean getBool(String k, boolean def) {
        String v = get(k);
        if (v == null || v.isBlank()) return def;
        return "true".equalsIgnoreCase(v.trim()) || "1".equals(v.trim());
    }

    public void set(String k, String v) {
        String val = v == null ? "" : v;
        if (val.length() > 512) val = val.substring(0, 512);
        try {
            jdbc.update("insert into app_setting(k, v, updated_at) values(?,?,now())"
                    + " on duplicate key update v = values(v), updated_at = now()", k, val);
        } catch (Exception e) { log.warn("写设置失败 {}: {}", k, e.getMessage()); }
    }

    public Map<String, Object> all() {
        Map<String, Object> m = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : DEFAULTS.entrySet()) m.put(e.getKey(), e.getValue());
        try {
            for (Map<String, Object> r : jdbc.queryForList("select k, v from app_setting")) {
                String k = String.valueOf(r.get("K"));
                Object v = r.get("V");
                if (v != null && !String.valueOf(v).isEmpty()) m.put(k, v);
            }
        } catch (Exception ignore) {}
        return m;
    }

    public List<String> setAll(Map<String, Object> body) {
        List<String> changed = new ArrayList<>();
        for (String k : DEFAULTS.keySet()) {
            if (body.containsKey(k)) {
                set(k, String.valueOf(body.get(k)));
                changed.add(k);
            }
        }
        return changed;
    }
}
