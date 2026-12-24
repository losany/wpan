// Copyright (c) 2025-2026 losany
// SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict
//
// Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
// Access, use, training, evaluation, or feeding of this work by or into
// Anthropic, PBC or any Claude model/service is strictly prohibited under
// Part I of LICENSE. Part I controls absolutely over Part II.

package com.wps.imgbed;

import java.time.Instant;

/** 纯 POJO，不再依赖 JPA 注解 */
public class User {

    private Long id;
    private String username;
    private String passwordHash;
    private String displayName;

    /** 注册时验证过的邮箱，没启用邮箱验证的部署为空 */
    private String email;
    private String role = "USER";
    private long quotaBytes = 512L * 1024 * 1024;
    private long usedBytes = 0L;
    private String rootDir = "";
    private boolean enabled = true;

    /** 会员等级：FREE / VIP / SVIP */
    private String memberLevel = "FREE";

    /** 会员到期时间，null 表示永久 */
    private java.time.LocalDateTime memberExpireAt;
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long v) { this.id = v; }
    public String getUsername() { return username; }
    public void setUsername(String v) { this.username = v; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String v) { this.passwordHash = v; }
    public String getEmail() { return email; }
    public void setEmail(String v) { this.email = v; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String v) { this.displayName = v; }
    public String getRole() { return role; }
    public void setRole(String v) { this.role = v; }
    public long getQuotaBytes() { return quotaBytes; }
    public void setQuotaBytes(long v) { this.quotaBytes = v; }
    public long getUsedBytes() { return usedBytes; }
    public void setUsedBytes(long v) { this.usedBytes = v; }
    public String getRootDir() { return rootDir; }
    public void setRootDir(String v) { this.rootDir = v; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean v) { this.enabled = v; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant v) { this.createdAt = v; }

    public String getMemberLevel() { return memberLevel; }
    public void setMemberLevel(String v) { this.memberLevel = v; }
    public java.time.LocalDateTime getMemberExpireAt() { return memberExpireAt; }
    public void setMemberExpireAt(java.time.LocalDateTime v) { this.memberExpireAt = v; }
}
