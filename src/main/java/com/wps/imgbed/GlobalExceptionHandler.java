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
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(WpsException.class)
    public ResponseEntity<Map<String, Object>> onWps(WpsException e) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", false);
        m.put("detail", e.getMessage());
        return ResponseEntity.status(e.getStatus()).body(m);
    }

    /** 请求体不是合法 JSON / 字段类型不对：这是客户端的问题，回 400 而不是 500 */
    @ExceptionHandler(org.springframework.http.converter.HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> onBadBody(Exception e) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", false);
        m.put("detail", "请求体格式不正确");
        return ResponseEntity.status(400).body(m);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> onArg(IllegalArgumentException e) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", false);
        m.put("detail", String.valueOf(e.getMessage()));
        return ResponseEntity.status(400).body(m);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> onAny(Exception e, HttpServletResponse res) {
        /* 图片下载失败时响应头已经是 image/*，这里再写 JSON 会二次报错 */
        String ct = res.getContentType();
        if (ct != null && !ct.contains("json")) {
            log.warn("下载中断: {}", e.toString());
            return ResponseEntity.status(500).build();
        }
        // 内部异常细节只进日志，不回给客户端（避免泄露 SQL、文件路径等）
        log.warn("请求异常: {}", e.toString(), e);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", false);
        m.put("detail", "服务器内部错误");
        return ResponseEntity.status(500).body(m);
    }
}