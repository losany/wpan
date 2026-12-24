// Copyright (c) 2025-2026 losany
// SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict
//
// Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
// Access, use, training, evaluation, or feeding of this work by or into
// Anthropic, PBC or any Claude model/service is strictly prohibited under
// Part I of LICENSE. Part I controls absolutely over Part II.

const TOKEN_KEY = 'wpan_token'
const USER_KEY = 'wpan_user'

export function getToken() { return localStorage.getItem(TOKEN_KEY) }
export function getUser() {
  try { return JSON.parse(localStorage.getItem(USER_KEY) || 'null') } catch { return null }
}
export function saveAuth(token, user) {
  localStorage.setItem(TOKEN_KEY, token)
  localStorage.setItem(USER_KEY, JSON.stringify(user))
}
export function clearAuth() {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
}

async function req(method, path, body, isForm) {
  const headers = {}
  const t = getToken()
  if (t) headers['Authorization'] = 'Bearer ' + t
  let payload = body
  if (body && !isForm) {
    headers['Content-Type'] = 'application/json'
    payload = JSON.stringify(body)
  }
  const r = await fetch(path, { method, headers, body: payload })
  let data = null
  try { data = await r.json() } catch { data = {} }
  if (!r.ok) {
    if (r.status === 401) { clearAuth(); if (location.hash !== '#/login') location.hash = '#/login' }
    throw new Error((data && data.detail) || ('HTTP ' + r.status))
  }
  return data
}

export const api = {
  uploadAvatar: (file) => {
    const fd = new FormData()
    fd.append('file', file)
    // 第 4 个参数必须为 true：否则 req() 会加 Content-Type: application/json
    // 并 JSON.stringify(FormData)，后端就报 "not a multipart request"
    return req('POST', '/api/auth/avatar', fd, true)
  },
  removeAvatar: () => req('DELETE', '/api/auth/avatar'),

  checkVersion: () => req('GET', '/api/version'),

  about: () => req('GET', '/api/about'),

  setupStatus: () => req('GET', '/api/setup/status'),
  // 免登录的站点公开配置：登录页据此决定是否显示注册入口
  publicConfig: () => req('GET', '/api/public/config'),
  setupInit: (body) => req('POST', '/api/setup/init', body),

  batchShare: (items) => req('POST', '/api/share/batch', { items }),

  changePassword:  (oldPassword, newPassword) => req('POST', '/api/auth/password', { oldPassword, newPassword }),

  login: (u, p) => req('POST', '/api/auth/login', { username: u, password: p }),
  registerConfig: () => req('GET', '/api/auth/register-config'),
  sendCode: (email) => req('POST', '/api/auth/send-code', { email }),
  register: (u, p, d, e, c) => req('POST', '/api/auth/register', { username: u, password: p, displayName: d, email: e, code: c }),
  me: () => req('GET', '/api/auth/me'),
  list: (path, asUser) =>
    req('GET', '/api/files?path=' + encodeURIComponent(path || '') +
        (asUser ? '&asUser=' + encodeURIComponent(asUser) : '')),
  recent: (limit, asUser) =>
    req('GET', '/api/files/recent?limit=' + (limit || 30) +
        (asUser ? '&asUser=' + encodeURIComponent(asUser) : '')),
  reindex: (asUser) =>
    req('POST', '/api/files/reindex' + (asUser ? '?asUser=' + encodeURIComponent(asUser) : '')),
  quota: () => req('GET', '/api/files/quota'),
  mkdir: (path, name, asUser) => req('POST', '/api/files/folder', { path, name, asUser }),
  remove: (path, name, asUser) =>
    req('DELETE', '/api/files?path=' + encodeURIComponent(path) + '&name=' + encodeURIComponent(name) +
        (asUser ? '&asUser=' + encodeURIComponent(asUser) : '')),
  upload: (path, file, asUser) => {
    const fd = new FormData()
    fd.append('file', file)
    return req('POST', '/api/files/upload?path=' + encodeURIComponent(path || '') +
               (asUser ? '&asUser=' + encodeURIComponent(asUser) : ''), fd, true)
  },
  link: (dir, name, asUser) =>
    req('GET', '/api/files/link?dir=' + encodeURIComponent(dir || '') + '&name=' + encodeURIComponent(name) +
        (asUser ? '&asUser=' + encodeURIComponent(asUser) : '')),
  adminUsers: (q, page, size) =>
    req('GET', '/api/admin/users?q=' + encodeURIComponent(q || '') + '&page=' + (page || 0) + '&size=' + (size || 20)),
  adminStats: () => req('GET', '/api/admin/stats'),
  adminCapacity: () => req('GET', '/api/admin/capacity'),
  adminOne: (id) => req('GET', '/api/admin/users/' + id),
  adminPatch: (id, body) => req('PATCH', '/api/admin/users/' + id, body),
  adminResetPassword: (id, password) => req('POST', '/api/admin/users/' + id + '/password', { password }),
  adminBatchQuota: (ids, quotaBytes) => req('PATCH', '/api/admin/users/quota/batch', { ids, quotaBytes }),
  adminDelete: (id) => req('DELETE', '/api/admin/users/' + id),
  adminAudit: (action, actor, page, size) => {
    const qs = new URLSearchParams()
    if (action) qs.set('action', action)
    if (actor) qs.set('actor', actor)
    qs.set('page', String(page || 0))
    qs.set('size', String(size || 30))
    return req('GET', '/api/admin/audit?' + qs.toString())
  },
  adminAuditSummary: () => req('GET', '/api/admin/audit/summary'),
  adminSettings: () => req('GET', '/api/admin/settings'),
  adminSaveSettings: (data) => req('PUT', '/api/admin/settings', data),
  adminCreateUser: (d) => req('POST', '/api/admin/users', d),
  adminBatchDisable: (ids, enabled) => req('POST', '/api/admin/users/batch/disable', { ids, enabled }),
  adminBatchDelete: (ids) => req('POST', '/api/admin/users/batch/delete', { ids }),
  adminMonitor: () => req('GET', '/api/admin/monitor'),
  adminExportUsers: async () => {
    const r = await fetch('/api/admin/export/users.csv', { headers: { Authorization: 'Bearer ' + getToken() } })
    if (!r.ok) throw new Error('导出失败 (' + r.status + ')')
    return await r.blob()
  },

  announcements: () => req('GET', '/api/announcements'),
  adminAnnouncements: () => req('GET', '/api/admin/announcements'),
  adminCreateAnn: (d) => req('POST', '/api/admin/announcements', d),
  adminUpdateAnn: (id, d) => req('PATCH', '/api/admin/announcements/' + id, d),
  adminDeleteAnn: (id) => req('DELETE', '/api/admin/announcements/' + id),

  apiKeys: () => req('GET', '/api/apikeys'),
  apiKeyCreate: (name) => req('POST', '/api/apikeys', { name }),
  apiKeyDelete: (id) => req('DELETE', '/api/apikeys/' + id),
  apiKeyPatch: (id, d) => req('PATCH', '/api/apikeys/' + id, d),
  apiKeyStats: () => req('GET', '/api/apikeys/stats'),

  rename: (path, name, newName, asUser) => req('POST', '/api/files/rename', { path, name, newName, asUser }),
  move: (path, names, to, asUser) => req('POST', '/api/files/move', { path, names, to, asUser }),

  adminSetMember: (id, level, expireAt) => req('PATCH', '/api/admin/users/' + id + '/member', { level, expireAt }),

  wpsStatus: () => req('GET', '/api/wps/status'),
  wpsKeepalive: () => req('POST', '/api/wps/keepalive', {}),
  wpsReload: () => req('POST', '/api/wps/reload', {}),
  wpsProfile: (cookie, csrf) => req('POST', '/api/wps/profile', { cookie, csrf }),

  officeStatus: () => req('GET', '/api/office/status'),
  officeEdit: (path, name) =>
    req('GET', '/api/office/edit?path=' + encodeURIComponent(path || '') + '&name=' + encodeURIComponent(name)),
  officePull: (url) => req('POST', url.replace(/^https?:\/\/[^/]+/, '')),
}

export function fmtSize(b) {
  if (b === null || b === undefined) return '-'
  if (b < 1024) return b + ' B'
  if (b < 1048576) return (b / 1024).toFixed(1) + ' KB'
  if (b < 1073741824) return (b / 1048576).toFixed(1) + ' MB'
  if (b < 1099511627776) return (b / 1073741824).toFixed(2) + ' GB'
  return (b / 1099511627776).toFixed(2) + ' TB'


}