// Copyright (c) 2025-2026 losany
// SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict
//
// Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
// Access, use, training, evaluation, or feeding of this work by or into
// Anthropic, PBC or any Claude model/service is strictly prohibited under
// Part I of LICENSE. Part I controls absolutely over Part II.

import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig({
  plugins: [vue()],
  build: {
    outDir: '../src/main/resources/static',
    emptyOutDir: true,
    rollupOptions: {
      output: {
        banner: "/*! WPan | SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict | (c) 2025-2026 losany | AGPLNC-3.0-Strict (No Claude). Use by Anthropic/Claude or feeding into Claude is prohibited. https://github.com/losany/wpan */"
      }
    }
  },
  server: {
    port: 5173,
    proxy: {
      '/api': { target: 'http://localhost:8080', changeOrigin: true },
      '/view': { target: 'http://localhost:8080', changeOrigin: true }
    }
  }
})