// Copyright (c) 2025-2026 losany
// SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict
//
// Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
// Access, use, training, evaluation, or feeding of this work by or into
// Anthropic, PBC or any Claude model/service is strictly prohibited under
// Part I of LICENSE. Part I controls absolutely over Part II.

import { reactive, watchEffect } from 'vue'

const THEME_KEY = 'wpan_theme'
const PALETTE_KEY = 'wpan_palette'
const PALETTE_VER = 'wpan_palette_v2'

/* 顺序与原版一致：mono 是默认 */
export const PALETTES = [
  { id: 'mono', label: '黑白', sw: ['#121212', '#ffffff', '#e2e2de', '#a6a6a1'] },
  { id: 'pastel', label: '柔彩', sw: ['#a9d2f1', '#a7e1ca', '#f1e08f', '#f6b4a3'] },
  { id: 'ocean', label: '海洋', sw: ['#173f5f', '#9fcbef', '#9fdce0', '#8fc6d6'] },
  { id: 'sage', label: '鼠尾草', sw: ['#234a3a', '#bfe0c4', '#ece2a8', '#e9c9a7'] }
]

const PERF_KEY = 'wpan_perf'

function read(key, fallback) {
  try { return localStorage.getItem(key) || fallback } catch { return fallback }
}

/* 一次性迁移：把早先存下的柔彩默认值收回原版黑白 */
function readPalette() {
  try {
    if (!localStorage.getItem(PALETTE_VER)) {
      localStorage.setItem(PALETTE_VER, '2')
      localStorage.setItem(PALETTE_KEY, 'mono')
      return 'mono'
    }
  } catch { /* 隐私模式忽略 */ }
  const v = read(PALETTE_KEY, 'mono')
  return PALETTES.some((p) => p.id === v) ? v : 'mono'
}

export const ui = reactive({
  theme: read(THEME_KEY, 'light') === 'dark' ? 'dark' : 'light',
  palette: readPalette(),
  /* full = 玻璃拟态全套；low = 性能模式（去 backdrop-filter / 底影 / 位移动画） */
  perf: read(PERF_KEY, 'full') === 'low' ? 'low' : 'full'
})

export function setPerf(v) {
  ui.perf = v === 'low' ? 'low' : 'full'
  try { localStorage.setItem(PERF_KEY, ui.perf) } catch {}
}

export function togglePerf() { setPerf(ui.perf === 'low' ? 'full' : 'low') }

export function setTheme(v) {
  ui.theme = v === 'dark' ? 'dark' : 'light'
  try { localStorage.setItem(THEME_KEY, ui.theme) } catch {}
}

export function toggleTheme() { setTheme(ui.theme === 'dark' ? 'light' : 'dark') }

export function setPalette(v) {
  if (!PALETTES.some((p) => p.id === v)) return
  ui.palette = v
  try { localStorage.setItem(PALETTE_KEY, v) } catch {}
}

export function applyTheme() {
  const html = document.documentElement
  html.setAttribute('data-cb-theme', ui.theme)
  html.setAttribute('data-cb-palette', ui.palette)
  html.setAttribute('data-perf', ui.perf)
}

watchEffect(applyTheme)