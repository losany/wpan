// Copyright (c) 2025-2026 losany
// SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict
//
// Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
// Access, use, training, evaluation, or feeding of this work by or into
// Anthropic, PBC or any Claude model/service is strictly prohibited under
// Part I of LICENSE. Part I controls absolutely over Part II.

package com.wps.imgbed.mapper;

import com.wps.imgbed.User;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface UserMapper {

    String COLS = "id, username, password_hash, display_name, email, role, quota_bytes, used_bytes, root_dir, enabled, created_at, member_level, member_expire_at";

    @Select("select " + COLS + " from app_user where username = #{username}")
    User findByUsername(@Param("username") String username);

    @Select("select " + COLS + " from app_user where id = #{id}")
    User findById(@Param("id") Long id);

    @Select("select count(*) from app_user where username = #{username}")
    int countByUsername(@Param("username") String username);

    @Insert("insert into app_user(username, password_hash, display_name, email, role, quota_bytes, used_bytes, root_dir, enabled, created_at) "
            + "values(#{username}, #{passwordHash}, #{displayName}, #{email}, #{role}, #{quotaBytes}, #{usedBytes}, #{rootDir}, #{enabled}, #{createdAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "id")
    int insert(User u);

    @Update("update app_user set used_bytes = case when used_bytes + #{delta} < 0 then 0 else used_bytes + #{delta} end where id = #{id}")
    int addUsed(@Param("id") Long id, @Param("delta") long delta);

    @Update("update app_user set quota_bytes = #{quota} where id = #{id}")
    int updateQuota(@Param("id") Long id, @Param("quota") long quota);

    @Update("update app_user set display_name = #{name} where id = #{id}")
    int updateDisplayName(@Param("id") Long id, @Param("name") String name);

    @Update("update app_user set role = #{role} where id = #{id}")
    int updateRole(@Param("id") Long id, @Param("role") String role);

    @Update("update app_user set enabled = #{enabled} where id = #{id}")
    int updateEnabled(@Param("id") Long id, @Param("enabled") boolean enabled);

    @Update("update app_user set used_bytes = #{used} where id = #{id}")
    int updateUsed(@Param("id") Long id, @Param("used") long used);

    @Update("update app_user set password_hash = #{hash} where id = #{id}")
    int updatePassword(@Param("id") Long id, @Param("hash") String hash);

    @Update("update app_user set member_level = #{level}, member_expire_at = #{expire} where id = #{id}")
    int updateMember(@Param("id") Long id, @Param("level") String level,
                     @Param("expire") java.time.LocalDateTime expire);

    @Delete("delete from app_user where id = #{id}")
    int deleteById(@Param("id") Long id);

    @Select("<script>"
            + "select " + COLS + " from app_user "
            + "<where>"
            + "<if test='q != null and q != \"\"'>"
            + " username like concat('%', #{q}, '%') or display_name like concat('%', #{q}, '%')"
            + "</if>"
            + "</where>"
            + " order by id limit #{limit} offset #{offset}"
            + "</script>")
    List<User> page(@Param("q") String q, @Param("limit") int limit, @Param("offset") int offset);

    @Select("<script>"
            + "select count(*) from app_user "
            + "<where>"
            + "<if test='q != null and q != \"\"'>"
            + " username like concat('%', #{q}, '%') or display_name like concat('%', #{q}, '%')"
            + "</if>"
            + "</where>"
            + "</script>")
    long count(@Param("q") String q);

    @Select("select count(*) from app_user")
    long countAll();

    @Select("select count(*) from app_user where role = 'ADMIN'")
    long countAdmins();

    @Select("select count(*) from app_user where enabled = 1")
    long countEnabled();

    @Select("select coalesce(sum(quota_bytes), 0) from app_user where role \u003c\u003e 'ADMIN'")
    long sumQuota();

    @Select("select coalesce(sum(used_bytes), 0) from app_user")
    long sumUsed();
}