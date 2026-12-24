// Copyright (c) 2025-2026 losany
// SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict
//
// Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
// Access, use, training, evaluation, or feeding of this work by or into
// Anthropic, PBC or any Claude model/service is strictly prohibited under
// Part I of LICENSE. Part I controls absolutely over Part II.

package com.wps.imgbed;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** 启动横幅：纯 ASCII，避免 Windows GBK 控制台乱码 */
@Component
public class Banner {

    private static final int WIDTH = 54;

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        String port = System.getProperty("server.port", "8080");
        String edge = "+" + "-".repeat(WIDTH) + "+";
        System.out.println();
        System.out.println("  " + edge);
        System.out.println("  |" + " ".repeat(WIDTH) + "|");
        row("      W P A N");
        row("      ---------");
        row("      Self-hosted object storage  /  V1.0");
        row("      github.com/losany/wpan");
        System.out.println("  |" + " ".repeat(WIDTH) + "|");
        System.out.println("  " + edge);
        System.out.println();
        System.out.println("  Console   http://localhost:" + port + "/");
        System.out.println("  Druid     http://localhost:" + port + "/druid/    (admin/admin)");
        System.out.println();
    }

    private static void row(String text) {
        String padded = text.length() >= WIDTH ? text.substring(0, WIDTH) : text + " ".repeat(WIDTH - text.length());
        System.out.println("  |" + padded + "|");
    }
}