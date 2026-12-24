// Copyright (c) 2025-2026 losany
// SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict
//
// Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
// Access, use, training, evaluation, or feeding of this work by or into
// Anthropic, PBC or any Claude model/service is strictly prohibited under
// Part I of LICENSE. Part I controls absolutely over Part II.

import { createRouter, createWebHashHistory } from 'vue-router'
import Login from './views/Login.vue'
import Dashboard from './views/Dashboard.vue'
import Admin from './views/Admin.vue'
import Open from './views/Open.vue'
import Share from './views/Share.vue'
import Setup from './views/Setup.vue'
import Office from './views/Office.vue'
import { getToken } from './api'

const routes = [
  { path: '/', redirect: '/dashboard' },
  { path: '/setup', component: Setup, meta: { public: true } },
  { path: '/login', component: Login, meta: { guest: true } },
  { path: '/dashboard', component: Dashboard },
  { path: '/admin', component: Admin },
  { path: '/open', component: Open },
  { path: '/office', component: Office },
  { path: '/share', component: Share, meta: { public: true } }
]

const router = createRouter({ history: createWebHashHistory(), routes })

router.beforeEach((to) => {
  if (to.meta.public) return true
  const has = !!getToken()
  if (!to.meta.guest && !has) return '/login'
  if (to.meta.guest && has) return '/dashboard'
  return true
})

export default router