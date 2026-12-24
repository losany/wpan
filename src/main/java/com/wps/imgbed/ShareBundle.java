// Copyright (c) 2025-2026 losany
// SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict
//
// Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
// Access, use, training, evaluation, or feeding of this work by or into
// Anthropic, PBC or any Claude model/service is strictly prohibited under
// Part I of LICENSE. Part I controls absolutely over Part II.

package com.wps.imgbed;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 批量分享：把用户选中的若干项打包成一个短码。
 *
 * <p>为什么不用 URL 直接带路径：路径里有中文，十个文件编码完 URL 长到没法看，
 * 而且随时可能超过浏览器和 Nginx 的长度限制。所以这里落一张小表，URL 只放短码。
 *
 * <p>短码用 SecureRandom 生成，字母表去掉了容易看混的 0/O/1/l/I。
 */
@Service
public class ShareBundle {

    /** 去掉了 0 O 1 l I，念出来也不会搞错 */
    private static final char[] ALPHABET = "23456789abcdefghjkmnpqrstuvwxyz".toCharArray();
    private static final int CODE_LEN = 8;
    private final SecureRandom random = new SecureRandom();

    private final JdbcTemplate jdbc;

    public ShareBundle(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        ensureTable();
    }

    private void ensureTable() {
        try {
            jdbc.execute("create table if not exists app_share ("
                    + "code varchar(16) not null primary key, "
                    + "payload text not null, "
                    + "created_at timestamp not null)");
        } catch (Exception ignore) {
            // 表已存在
        }
    }

    /** 存一份打包数据，返回短码 */
    public String save(String payloadJson) {
        for (int attempt = 0; attempt < 5; attempt++) {
            String code = randomCode();
            try {
                jdbc.update("insert into app_share(code, payload, created_at) values(?, ?, now())",
                        code, payloadJson);
                return code;
            } catch (Exception e) {
                // 撞码了就再试一次
            }
        }
        throw new WpsException("生成分享码失败，请重试", 500);
    }

    public String load(String code) {
        if (code == null || code.isBlank()) return null;
        try {
            var list = jdbc.queryForList("select payload from app_share where code = ?", code);
            return list.isEmpty() ? null : String.valueOf(list.get(0).get("payload"));
        } catch (Exception e) {
            return null;
        }
    }

    public Map<String, Object> stats() {
        Map<String, Object> m = new LinkedHashMap<>();
        try {
            Integer n = jdbc.queryForObject("select count(*) from app_share", Integer.class);
            m.put("count", n == null ? 0 : n);
        } catch (Exception e) {
            m.put("count", 0);
        }
        return m;
    }

    private String randomCode() {
        StringBuilder sb = new StringBuilder(CODE_LEN);
        for (int i = 0; i < CODE_LEN; i++) {
            sb.append(ALPHABET[random.nextInt(ALPHABET.length)]);
        }
        return sb.toString();
    }
}
