// Copyright (c) 2025-2026 losany
// SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict
//
// Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
// Access, use, training, evaluation, or feeding of this work by or into
// Anthropic, PBC or any Claude model/service is strictly prohibited under
// Part I of LICENSE. Part I controls absolutely over Part II.

package com.wps.imgbed;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.wps.imgbed.mapper.UserMapper;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class AuthService {

    private final UserMapper users;
    private final JwtUtil jwt;
    private final org.springframework.jdbc.core.JdbcTemplate jdbc;
    private final EmailService emails;
    private final SettingService settings;
    private final BCryptPasswordEncoder enc = new BCryptPasswordEncoder();

    @Value("${wps.default-quota-mb:512}")
    private long defaultQuotaMb;

    @Value("${wps.admin-username:admin}")
    private String adminUser;

    @Value("${wps.admin-password:admin123}")
    private String adminPass;

    /** 应急用：启动时带这个值会把 admin 密码强制改成它（改完请去掉该配置） */
    @Value("${wps.admin-reset-password:}")
    private String adminResetPass;

    /** 头像目录：按 userId 命名的 jpg，不进云盘也不进数据库 */
    @Value("${wps.avatar-dir:data/avatar}")
    private String avatarDir;

    public AuthService(UserMapper users, JwtUtil jwt, org.springframework.jdbc.core.JdbcTemplate jdbc,
                       SettingService settings, EmailService emails) {
        this.users = users;
        this.jwt = jwt;
        this.jdbc = jdbc;
        this.settings = settings;
        this.emails = emails;
        ensureSchema(jdbc);
    }

    /** 用户改自己的密码：先验原密码，再写新哈希 */
    @Transactional
    public Map<String, Object> changePassword(long userId, String oldPwd, String newPwd) {
        User u = users.findById(userId);
        if (u == null) throw new WpsException("用户不存在", 404);
        if (oldPwd == null || !enc.matches(oldPwd, u.getPasswordHash())) {
            throw new WpsException("原密码不正确", 400);
        }
        if (newPwd == null || newPwd.length() < 6) throw new WpsException("新密码至少 6 位", 400);
        if (newPwd.equals(oldPwd)) throw new WpsException("新密码不能与原密码相同", 400);
        jdbc.update("update app_user set password_hash = ? where id = ?", enc.encode(newPwd), userId);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", true);
        return m;
    }

    /** 首次启动自动建表（H2 / MySQL 通用） */
    private void ensureSchema(org.springframework.jdbc.core.JdbcTemplate jdbc) {
        // 每一条 DDL 都单独 try：MySQL 8.0 不支持 "if not exists" 的 add column / create index，
        // 一旦某条抛异常，后面的语句就不会执行了 —— 之前 email 列建不出来就是被前一条拖累的。
        try {
            jdbc.execute("create table if not exists app_user ("
                    + "id bigint auto_increment primary key, "
                    + "username varchar(64) not null, "
                    + "password_hash varchar(128) not null, "
                    + "display_name varchar(64), "
                    + "role varchar(16) not null default 'USER', "
                    + "quota_bytes bigint not null default 536870912, "
                    + "used_bytes bigint not null default 0, "
                    + "root_dir varchar(255), "
                    + "enabled boolean not null default true, "
                    + "created_at timestamp not null)");
        } catch (Exception ignore) {}

        addColumnIfMissing(jdbc, "email", "varchar(160) null");
        addColumnIfMissing(jdbc, "member_level", "varchar(16) default 'FREE'");
        addColumnIfMissing(jdbc, "member_expire_at", "timestamp null");

        // 唯一索引：先看 information_schema 里有没有，没有再建
        try {
            Integer idx = jdbc.queryForObject(
                    "select count(*) from information_schema.statistics "
                    + "where table_schema = database() and table_name = 'app_user' "
                    + "and index_name = 'uk_app_user_name'", Integer.class);
            if (idx == null || idx == 0) {
                jdbc.execute("create unique index uk_app_user_name on app_user(username)");
            }
        } catch (Exception ignore) {}
    }

    /** 列不存在才加。MySQL 8.0 不认 "add column if not exists"，只能自己查 */
    private void addColumnIfMissing(org.springframework.jdbc.core.JdbcTemplate jdbc,
                                    String column, String definition) {
        try {
            Integer has = jdbc.queryForObject(
                    "select count(*) from information_schema.columns "
                    + "where table_schema = database() and table_name = 'app_user' and column_name = ?",
                    Integer.class, column);
            if (has == null || has == 0) {
                jdbc.execute("alter table app_user add column " + column + " " + definition);
            }
        } catch (Exception ignore) {}
    }

    /** 忘记密码时的后门：用 -Dwps.admin-reset-password=新密码 启动一次即可 */
    private void applyEmergencyReset() {
        if (adminResetPass == null || adminResetPass.isBlank()) return;
        if (adminResetPass.length() < 6) {
            System.err.println("[auth] wps.admin-reset-password 至少 6 位，已忽略");
            return;
        }
        try {
            jdbc.update("update app_user set password_hash = ? where username = ?",
                    enc.encode(adminResetPass), adminUser);
            System.out.println("[auth] 已按 wps.admin-reset-password 重置管理员密码，请重启前移除该配置");
        } catch (Exception e) {
            System.err.println("[auth] 重置管理员密码失败: " + e.getMessage());
        }
    }

    @Transactional
    public Map<String, Object> register(String username, String password, String displayName,
                                        String email, String code) {
        // 超管在「设置」里关掉开放注册后，注册入口在后端一并失效，不能只靠前端隐藏按钮
        if (!settings.getBool("allow_register", true)) {
            throw new WpsException("管理员已关闭注册，请联系管理员开通账号", 403);
        }
        if (settings.getBool("maintenance", false)) {
            throw new WpsException(settings.get("maintenance_msg"), 503);
        }
        if (username == null || username.length() < 3 || username.length() > 32) {
            throw new WpsException("用户名需 3~32 字符", 400);
        }
        if (!username.matches("[A-Za-z0-9_.-]+")) {
            throw new WpsException("用户名只能用字母数字和 _ . -", 400);
        }
        if (password == null || password.length() < 6) {
            throw new WpsException("密码至少 6 位", 400);
        }
        if (users.countByUsername(username) > 0) {
            throw new WpsException("用户名已被占用", 409);
        }

        // 配了 SMTP 就强制校验邮箱验证码；没配的部署（本地/内网）跳过这一步
        String mail = null;
        if (emails.enabled()) {
            mail = EmailService.normalize(email);
            if (mail == null) throw new WpsException("请填写有效的邮箱地址", 400);
            if (!emails.verify(mail, code, "register")) {
                throw new WpsException("验证码不正确或已过期，请重新获取", 400);
            }
            Integer dup = jdbc.queryForObject("select count(*) from app_user where email = ?", Integer.class, mail);
            if (dup != null && dup > 0) {
                throw new WpsException("这个邮箱已经注册过了", 409);
            }
        }

        User u = new User();
        u.setUsername(username);
        u.setPasswordHash(enc.encode(password));
        u.setDisplayName(displayName == null || displayName.isBlank() ? username : displayName);
        u.setEmail(mail);
        u.setRole("USER");
        u.setQuotaBytes(defaultQuotaMb * 1024 * 1024);
        u.setRootDir("users/" + username);
        u.setMemberLevel("FREE");
        users.insert(u);
        return tokenPayload(u);
    }

    /**
     * 管理员在后台手动建号：不要求邮箱验证码，但同样做用户名和密码校验。
     * 和公开注册的区别只有"跳过邮箱校验"这一点 —— 否则后台建号会被卡住。
     */
    @Transactional
    public Map<String, Object> createUser(String username, String password, String displayName) {
        if (username == null || username.length() < 3 || username.length() > 32) {
            throw new WpsException("用户名需 3~32 字符", 400);
        }
        if (!username.matches("[A-Za-z0-9_.-]+")) {
            throw new WpsException("用户名只能用字母数字和 _ . -", 400);
        }
        if (password == null || password.length() < 6) {
            throw new WpsException("密码至少 6 位", 400);
        }
        if (users.countByUsername(username) > 0) {
            throw new WpsException("用户名已被占用", 409);
        }
        User u = new User();
        u.setUsername(username);
        u.setPasswordHash(enc.encode(password));
        u.setDisplayName(displayName == null || displayName.isBlank() ? username : displayName);
        u.setRole("USER");
        u.setQuotaBytes(defaultQuotaMb * 1024 * 1024);
        u.setRootDir("users/" + username);
        u.setMemberLevel("FREE");
        users.insert(u);
        return tokenPayload(u);
    }

    /** 初始化向导用：创建第一个管理员（仅当系统还没有用户时由 SetupController 调用） */
    @Transactional
    public Map<String, Object> createAdmin(String username, String password, String displayName) {
        if (username == null || !username.matches("[A-Za-z0-9_.-]{3,32}")) {
            throw new WpsException("用户名需 3~32 位，只能用字母数字和 _ . -", 400);
        }
        if (password == null || password.length() < 6) {
            throw new WpsException("密码至少 6 位", 400);
        }
        if (users.countByUsername(username) > 0) {
            throw new WpsException("用户名已被占用", 409);
        }
        User u = new User();
        u.setUsername(username);
        u.setPasswordHash(enc.encode(password));
        u.setDisplayName(displayName == null || displayName.isBlank() ? username : displayName);
        u.setRole("ADMIN");
        u.setQuotaBytes(10L * 1024 * 1024 * 1024);
        u.setRootDir("users/" + username);
        u.setMemberLevel("FREE");
        users.insert(u);
        return tokenPayload(u);
    }

    public Map<String, Object> login(String username, String password) {
        User u = users.findByUsername(username);
        if (u == null) throw new WpsException("用户名或密码错误", 401);
        if (!u.isEnabled()) throw new WpsException("账号已禁用", 403);
        if (!enc.matches(password, u.getPasswordHash())) {
            throw new WpsException("用户名或密码错误", 401);
        }
        return tokenPayload(u);
    }

    private Map<String, Object> tokenPayload(User u) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("token", jwt.sign(u.getId(), u.getUsername()));
        m.put("user", view(u));
        return m;
    }

    public Map<String, Object> view(User u) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", u.getId());
        m.put("username", u.getUsername());
        m.put("displayName", u.getDisplayName());
        m.put("role", u.getRole());
        m.put("quotaBytes", u.getQuotaBytes());
        m.put("usedBytes", u.getUsedBytes());
        m.put("rootDir", u.getRootDir());
        m.put("enabled", u.isEnabled());
        m.put("memberLevel", u.getMemberLevel() == null ? "FREE" : u.getMemberLevel());
        m.put("memberExpireAt", u.getMemberExpireAt() == null ? null : u.getMemberExpireAt().toString());
        m.put("unlimited", "ADMIN".equalsIgnoreCase(u.getRole()));
        m.put("avatar", avatarUrl(u.getId()));
        m.put("createdAt", u.getCreatedAt() == null ? null : u.getCreatedAt().toString());
        return m;
    }

    /** 头像地址：文件存在才返回，前端拿不到就显示首字母 */
    private String avatarUrl(Long userId) {
        if (userId == null) return null;
        try {
            java.nio.file.Path p = java.nio.file.Path.of(avatarDir).resolve(userId + ".jpg");
            if (!java.nio.file.Files.exists(p)) return null;
            return "/api/avatar/" + userId + "?v=" + java.nio.file.Files.getLastModifiedTime(p).toMillis();
        } catch (Exception e) {
            return null;
        }
    }

    public User require(long uid) {
        User u = users.findById(uid);
        if (u == null) throw new WpsException("用户不存在", 401);
        return u;
    }
}