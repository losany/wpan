// Copyright (c) 2025-2026 losany
// SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict
//
// Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
// Access, use, training, evaluation, or feeding of this work by or into
// Anthropic, PBC or any Claude model/service is strictly prohibited under
// Part I of LICENSE. Part I controls absolutely over Part II.

package com.wps.imgbed;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 注册验证码：生成 6 位数字、落库、发邮件。
 *
 * <p><b>没配 SMTP 时整体降级</b>：{@link #enabled()} 返回 false，
 * 注册流程不要求验证码，直接按老方式创建账号。这样本地开发和内网部署不会被卡住，
 * 但只要配了 {@code spring.mail.host}，校验就强制生效。
 *
 * <p>防刷：同一个邮箱 60 秒内只能发一次，一天最多 10 次；验证码 10 分钟过期，用后即删。
 */
@Service
public class EmailService {

    private static final int CODE_TTL_MINUTES = 10;
    private static final int RESEND_SECONDS = 60;
    private static final int DAILY_LIMIT = 10;

    private final SecureRandom random = new SecureRandom();
    private final JdbcTemplate jdbc;
    private final JavaMailSender mailer;

    @Value("${spring.mail.host:}")
    private String mailHost;

    @Value("${spring.mail.username:}")
    private String mailUser;

    @Value("${wpan.mail-from:}")
    private String mailFrom;

    @Value("${wpan.site-name:WPan}")
    private String siteName;

    public EmailService(JdbcTemplate jdbc, JavaMailSender mailer) {
        this.jdbc = jdbc;
        this.mailer = mailer;
        ensureTable();
    }

    private void ensureTable() {
        try {
            jdbc.execute("create table if not exists app_email_code ("
                    + "id bigint auto_increment primary key, "
                    + "email varchar(160) not null, "
                    + "code varchar(8) not null, "
                    + "purpose varchar(24) not null default 'register', "
                    + "created_at timestamp not null)");
            jdbc.execute("create index if not exists idx_email_code on app_email_code(email, purpose)");
        } catch (Exception ignore) {
            // 表已存在
        }
    }

    /** SMTP 配了才算启用；没配就跳过验证环节 */
    public boolean enabled() {
        return mailHost != null && !mailHost.isBlank();
    }

    /** 发验证码。返回结果里带 retryAfter 秒数方便前端倒计时 */
    public Map<String, Object> send(String email, String purpose) {
        if (!enabled()) {
            throw new WpsException("管理员还没有配置邮件服务，暂时不能发送验证码", 503);
        }
        String e = normalize(email);
        if (e == null) throw new WpsException("邮箱格式不对", 400);

        // 60 秒内不允许重复发
        try {
            List<Map<String, Object>> recent = jdbc.queryForList(
                    "select code from app_email_code where email = ? and purpose = ? "
                            + "and created_at > date_sub(now(), interval ? second) "
                            + "order by id desc limit 1", e, purpose, RESEND_SECONDS);
            if (!recent.isEmpty()) {
                throw new WpsException("刚发过，请 " + RESEND_SECONDS + " 秒后再试", 429);
            }
        } catch (WpsException we) {
            throw we;
        } catch (Exception ignore) {
            // 某些库没有 date_sub，跳过限流检查
        }

        // 一天最多 10 次
        try {
            Integer today = jdbc.queryForObject(
                    "select count(*) from app_email_code where email = ? and purpose = ? "
                            + "and created_at > date_sub(now(), interval 1 day)", Integer.class, e, purpose);
            if (today != null && today >= DAILY_LIMIT) {
                throw new WpsException("今天发送次数太多了，明天再试", 429);
            }
        } catch (WpsException we) {
            throw we;
        } catch (Exception ignore) {
        }

        String code = String.format("%06d", random.nextInt(1_000_000));
        jdbc.update("insert into app_email_code(email, code, purpose, created_at) values(?, ?, ?, now())",
                e, code, purpose);

        try {
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setFrom(mailFrom == null || mailFrom.isBlank()
                    ? (mailUser == null || mailUser.isBlank() ? "noreply@localhost" : mailUser)
                    : mailFrom);
            msg.setTo(e);
            msg.setSubject("【" + siteName + "】注册验证码 " + code);
            msg.setText("你的注册验证码是：" + code + "\n\n"
                    + CODE_TTL_MINUTES + " 分钟内有效，用完即失效。\n"
                    + "如果不是你本人操作，忽略这封邮件即可。\n\n"
                    + "—— " + siteName);
            mailer.send(msg);
        } catch (Exception ex) {
            // 发不出去就把码删掉，避免留下一个用户拿不到的码
            try { jdbc.update("delete from app_email_code where email = ? and code = ?", e, code); } catch (Exception ignore) {}
            throw new WpsException("邮件发送失败：" + shortMsg(ex), 502);
        }

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", true);
        m.put("email", mask(e));
        m.put("retryAfter", RESEND_SECONDS);
        m.put("expiresIn", CODE_TTL_MINUTES * 60);
        return m;
    }

    /** 校验验证码，成功后立刻作废 */
    public boolean verify(String email, String code, String purpose) {
        if (!enabled()) return true;              // 没启用的部署直接放行
        String e = normalize(email);
        if (e == null || code == null || code.isBlank()) return false;
        try {
            List<Map<String, Object>> rows = jdbc.queryForList(
                    "select id from app_email_code where email = ? and code = ? and purpose = ? "
                            + "and created_at > date_sub(now(), interval ? minute) "
                            + "order by id desc limit 1", e, code.trim(), purpose, CODE_TTL_MINUTES);
            if (rows.isEmpty()) return false;
            Object id = rows.get(0).get("id");
            jdbc.update("delete from app_email_code where id = ?", id);
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    /** 邮箱格式校验，顺便往返格式规范化 */
    public static String normalize(String email) {
        if (email == null) return null;
        String e = email.trim().toLowerCase();
        if (e.length() < 5 || e.length() > 160) return null;
        if (!e.matches("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")) return null;
        return e;
    }

    /** abc@qq.com -> a**@qq.com，返回给前端展示用 */
    private static String mask(String email) {
        int at = email.indexOf('@');
        if (at <= 1) return email;
        String name = email.substring(0, at);
        String shown = name.length() <= 2 ? name.substring(0, 1) + "*" : name.substring(0, 1) + "***";
        return shown + email.substring(at);
    }

    private static String shortMsg(Exception e) {
        String m = String.valueOf(e.getMessage());
        int nl = m.indexOf('\n');
        if (nl > 0) m = m.substring(0, nl);
        return m.length() > 120 ? m.substring(0, 120) : m;
    }
}
