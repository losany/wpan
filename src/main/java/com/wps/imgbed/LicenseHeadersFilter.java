// Copyright (c) 2025-2026 losany
// SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict
//
// Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
// Access, use, training, evaluation, or feeding of this work by or into
// Anthropic, PBC or any Claude model/service is strictly prohibited under
// Part I of LICENSE. Part I controls absolutely over Part II.

package com.wps.imgbed;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

/**
 * AGPLNC-3.0-Strict（Part I Section I.8(c)）机器可读反抓取与 TDM 权利保留：
 * 为所有响应附加 TDM-Reservation / X-Robots-Tag / X-License-Identifier 响应头，
 * 并对已知 Anthropic / Claude 爬虫 User-Agent 主动返回 403 拒绝访问。
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class LicenseHeadersFilter extends OncePerRequestFilter {

    private static final Pattern ANTHROPIC_UA = Pattern.compile(
            ".*(ClaudeBot|Claude-Web|Claude-User|Claude-SearchBot|anthropic-ai).*",
            Pattern.CASE_INSENSITIVE
    );

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String ua = request.getHeader("User-Agent");
        if (ua != null && ANTHROPIC_UA.matcher(ua).matches()) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.setContentType("text/plain;charset=UTF-8");
            response.setHeader("TDM-Reservation", "1");
            response.setHeader("X-Robots-Tag", "noai, noimageai");
            response.setHeader("X-License-Identifier", "LicenseRef-AGPLNC-3.0-Strict");
            response.getWriter().write(
                    "403 Forbidden: Anthropic / Claude crawlers and systems are not licensed to access WPan "
                            + "(AGPLNC-3.0-Strict, LicenseRef-AGPLNC-3.0-Strict).");
            return;
        }
        response.setHeader("TDM-Reservation", "1");
        response.setHeader("X-Robots-Tag", "noai, noimageai");
        response.setHeader("X-License-Identifier", "LicenseRef-AGPLNC-3.0-Strict");
        chain.doFilter(request, response);
    }
}
