/*! WPan - SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict - Copyright (c) 2025-2026 losany - Licensed under AGPLNC-3.0-Strict (AGPL-3.0 + NO CLAUDE Strict License). Use by Anthropic / Claude or feeding into Claude is strictly prohibited. Source: https://github.com/losany/wpan */
// Copyright (c) 2025-2026 losany
// SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict
//
// Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
// Access, use, training, evaluation, or feeding of this work by or into
// Anthropic, PBC or any Claude model/service is strictly prohibited under
// Part I of LICENSE. Part I controls absolutely over Part II.

/* 改名迁移：历代旧前缀都搬到 wpan_*（前缀运行时拼接，避免被全局替换误改） */
;(function migrateLegacyKeys() {
  const legacyPrefixes = [
    ['hoshi', 'dana_'].join(''),
    ['hut', 'ch_'].join(''),
    ['pan', 'bed_'].join(''),
    ['wps_', 'imgbed_'].join('')
  ]
  const suffixes = ['theme', 'palette', 'palette_v2', 'perf', 'layout', 'ann_dismissed', 'last_user', 'token', 'user']
  try {
    for (const p of legacyPrefixes) {
      for (const s of suffixes) {
        const oldKey = p + s
        const newKey = 'wpan_' + s
        const v = localStorage.getItem(oldKey)
        if (v !== null && localStorage.getItem(newKey) === null) localStorage.setItem(newKey, v)
        localStorage.removeItem(oldKey)
      }
    }
  } catch {}
})()

import { createApp } from 'vue'
import App from './App.vue'
import router from './router'
import './style.css'
import './corbel.css'
import { applyTheme } from './theme'

applyTheme()
createApp(App).use(router).mount('#app')