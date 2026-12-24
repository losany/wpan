// Copyright (c) 2025-2026 losany
// SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict
//
// Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
// Access, use, training, evaluation, or feeding of this work by or into
// Anthropic, PBC or any Claude model/service is strictly prohibited under
// Part I of LICENSE. Part I controls absolutely over Part II.

package com.wps.imgbed;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "wps")
public class WpsProperties {

    /** profile json 路径（含 cookie / csrf / 接口模板） */
    private String profile = "wps_profile.real.json";
    /** 目标空间 group id */
    private String groupId = "3227766629";
    /** 图床根目录，空表示空间根 */
    private String root = "图床";
    /** 浏览 token */
    private String viewToken = "wpsdemo";
    /** 单文件上限 MB */
    private int maxUploadMb = 20;
    /** 上传并发上限 */
    private int uploadConcurrency = 4;
    /** 内存缓存条目数 */
    private int memCacheSize = 512;

    /** 内存缓存总字节上限（MB），防止大文件撑爆堆 */
    private int memCacheMaxMb = 256;
    /** 内存缓存 TTL 秒 */
    private int memCacheTtl = 300;
    /** 是否启用磁盘缓存（落盘会占本地存储，默认关闭） */
    private boolean diskCacheEnabled = false;
    /** 是否启用 Redis 二级缓存 */
    private boolean redisCacheEnabled = true;
    /** 磁盘缓存目录 */
    private String diskCacheDir = ".viewcache";
    /** 磁盘缓存 TTL 秒 */
    private int diskCacheTtl = 3600;
    /** 缩略图落盘缓存目录（重启后仍有效） */
    private String thumbCacheDir = ".viewcache/thumb";
    /** 缩略图磁盘缓存有效期（小时） */
    private int thumbCacheHours = 336;
    /** 缩略图磁盘缓存总大小上限（MB） */
    private int thumbCacheMaxMb = 512;
    /** HTTP 超时秒 */
    private int timeoutSeconds = 120;

    public String getThumbCacheDir() { return thumbCacheDir; }
    public void setThumbCacheDir(String v) { this.thumbCacheDir = v; }
    public int getThumbCacheHours() { return thumbCacheHours; }
    public void setThumbCacheHours(int v) { this.thumbCacheHours = v; }
    public int getThumbCacheMaxMb() { return thumbCacheMaxMb; }
    public void setThumbCacheMaxMb(int v) { this.thumbCacheMaxMb = v; }

    public String getProfile() { return profile; }
    public void setProfile(String v) { this.profile = v; }
    public String getGroupId() { return groupId; }
    public void setGroupId(String v) { this.groupId = v; }
    public String getRoot() { return root; }
    public void setRoot(String v) { this.root = v; }
    public String getViewToken() { return viewToken; }
    public void setViewToken(String v) { this.viewToken = v; }
    public int getMaxUploadMb() { return maxUploadMb; }
    public void setMaxUploadMb(int v) { this.maxUploadMb = v; }
    public int getUploadConcurrency() { return uploadConcurrency; }
    public void setUploadConcurrency(int v) { this.uploadConcurrency = v; }
    public int getMemCacheSize() { return memCacheSize; }
    public void setMemCacheSize(int v) { this.memCacheSize = v; }
    public int getMemCacheMaxMb() { return memCacheMaxMb; }
    public void setMemCacheMaxMb(int v) { this.memCacheMaxMb = v; }
    public int getMemCacheTtl() { return memCacheTtl; }
    public void setMemCacheTtl(int v) { this.memCacheTtl = v; }
    public boolean isDiskCacheEnabled() { return diskCacheEnabled; }
    public void setDiskCacheEnabled(boolean v) { this.diskCacheEnabled = v; }
    public boolean isRedisCacheEnabled() { return redisCacheEnabled; }
    public void setRedisCacheEnabled(boolean v) { this.redisCacheEnabled = v; }
    public String getDiskCacheDir() { return diskCacheDir; }
    public void setDiskCacheDir(String v) { this.diskCacheDir = v; }
    public int getDiskCacheTtl() { return diskCacheTtl; }
    public void setDiskCacheTtl(int v) { this.diskCacheTtl = v; }
    public int getTimeoutSeconds() { return timeoutSeconds; }
    public void setTimeoutSeconds(int v) { this.timeoutSeconds = v; }
}