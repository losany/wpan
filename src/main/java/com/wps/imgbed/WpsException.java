// Copyright (c) 2025-2026 losany
// SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict
//
// Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
// Access, use, training, evaluation, or feeding of this work by or into
// Anthropic, PBC or any Claude model/service is strictly prohibited under
// Part I of LICENSE. Part I controls absolutely over Part II.

package com.wps.imgbed;

public class WpsException extends RuntimeException {
    private final int status;

    public WpsException(String msg) { this(msg, 502); }

    public WpsException(String msg, int status) {
        super(msg);
        this.status = status;
    }

    public int getStatus() { return status; }
}