<!--
Copyright (c) 2025-2026 losany
SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict

Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
Access, use, training, evaluation, or feeding of this work by or into
Anthropic, PBC or any Claude model/service is strictly prohibited under
Part I of LICENSE. Part I controls absolutely over Part II.
-->

<template>
  <aside class="sidebar">
    <div class="brand">
      <img class="logo" src="/logo-mark.png" alt="WPan" />
      <div class="bt">
        <div class="bn">WPan</div>
        <div class="bs">WPan</div>
      </div>
    </div>

    <nav class="nav">
      <div class="group">
        <div class="glabel">存储</div>
        <button class="item" :class="{ on: active === 'files' }" @click="go('/dashboard')">
          <Folder :size="17" :stroke-width="2.4" /><span>我的文件</span>
        </button>
        <button class="item" :class="{ on: active === 'recent' }" @click="go('/dashboard?view=recent')">
          <Clock :size="17" :stroke-width="2.4" /><span>最近上传</span>
        </button>
      </div>

      <div class="group" v-if="isAdmin">
        <div class="glabel">管理</div>
        <button class="item" :class="{ on: active === 'users' }" @click="go('/admin?tab=users')">
          <Users :size="17" :stroke-width="2.4" /><span>用户</span>
          <span class="badge">{{ userCount || '' }}</span>
        </button>
        <button class="item" :class="{ on: active === 'ann' }" @click="go('/admin?tab=ann')">
          <Megaphone :size="17" :stroke-width="2.4" /><span>公告</span>
        </button>
        <button class="item" :class="{ on: active === 'open' }" @click="go('/open')">
          <Code2 :size="17" :stroke-width="2.4" /><span>开放平台</span>
        </button>
        <button class="item" :class="{ on: active === 'audit' }" @click="go('/admin?tab=audit')">
          <ScrollText :size="17" :stroke-width="2.4" /><span>审计日志</span>
        </button>
        <button class="item" :class="{ on: active === 'settings' }" @click="go('/admin?tab=settings')">
          <Settings :size="17" :stroke-width="2.4" /><span>系统设置</span>
        </button>
        <button class="item" :class="{ on: active === 'monitor' }" @click="go('/admin?tab=monitor')">
          <Activity :size="17" :stroke-width="2.4" /><span>运行监控</span>
        </button>
      </div>
    </nav>

    <div class="spacer"></div>

    <!-- 容量条 -->
    <div class="quota-box">
      <div class="qhead">
        <HardDrive :size="13" :stroke-width="2.4" />
        <span>{{ q.unlimited ? '无限制' : fmtSize(q.quotaBytes) }}</span>
      </div>
      <div class="qbar" v-if="q.unlimited"><i style="width:100%" class="inf"></i></div>
      <div class="qbar" v-else>
        <i :style="{ width: Math.min(q.percent || 0, 100) + '%' }" :class="(q.percent||0) > 90 ? 'bad' : (q.percent||0) > 70 ? 'warn' : ''"></i>
      </div>
      <div class="qfoot">已用 {{ fmtSize(q.usedBytes) }}<span v-if="!q.unlimited"> · {{ q.percent }}%</span></div>
    </div>

    <div class="userbox">
      <div class="avatar" :class="isAdmin ? 'adm' : ''">{{ (user?.displayName || user?.username || '?').charAt(0) }}</div>
      <div class="ui">
        <div class="un">{{ user?.displayName || user?.username }}</div>
        <div class="ur">{{ isAdmin ? '超级管理员' : '普通用户' }}</div>
      </div>
    </div>

    <button class="logout" @click="logout"><LogOut :size="14" :stroke-width="2.4" /><span>退出登录</span></button>
  </aside>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { getUser, clearAuth, api, fmtSize } from '../api'
import { Folder, Clock, Users, ScrollText, Settings, Activity, HardDrive, LogOut, Megaphone, Code2 } from 'lucide-vue-next'

const props = defineProps({ active: { type: String, default: 'files' } })
const router = useRouter()
const user = computed(() => getUser())
const isAdmin = computed(() => (user.value?.role || '').toUpperCase() === 'ADMIN')
const q = ref({ unlimited: false, quotaBytes: 0, usedBytes: 0, percent: 0 })
const userCount = ref(0)

function go(p) {
  if (router.currentRoute.value.fullPath !== p) router.push(p)
}
function logout() { clearAuth(); router.push('/login') }

onMounted(async () => {
  try { q.value = await api.quota() } catch (e) {}
  if (isAdmin.value) {
    try { const s = await api.adminStats(); userCount.value = s.users || 0 } catch (e) {}
  }
})
</script>

<style scoped>
.sidebar{width:214px;flex-shrink:0;background:#fff;border-right:1.5px solid var(--line);display:flex;flex-direction:column;padding:20px 13px 16px;height:100vh;position:sticky;top:0}
.brand{display:flex;align-items:center;gap:10px;padding:0 6px 18px}
.logo { width: 40px; height: 40px; border-radius: 13px; object-fit: contain; }
.bn{font-size:16px;font-weight:800;letter-spacing:2px;color:#1e293b;line-height:1.2}
.bs{font-size:10.5px;color:var(--dim);letter-spacing:.8px}

.nav{display:flex;flex-direction:column;gap:16px}
.group{display:flex;flex-direction:column;gap:3px}
.glabel{font-size:10px;font-weight:800;color:#b3bacd;letter-spacing:1.5px;padding:0 8px 5px;text-transform:uppercase}
.item{display:flex;align-items:center;gap:9px;padding:9px 11px;border-radius:11px;color:var(--fg2);font-weight:700;font-size:13.5px;transition:.15s;text-align:left;width:100%}
.item:hover{background:#f5f6fc;color:var(--accent)}
.item.on{background:var(--accent-soft);color:var(--accent)}
.item .lucide{flex-shrink:0}
.badge{margin-left:auto;font-size:10px;font-weight:700;padding:1px 7px;border-radius:99px;background:#f0f2f8;color:var(--dim)}
.item.on .badge{background:#fff;color:var(--accent)}

.spacer{flex:1;min-height:14px}

.quota-box{background:linear-gradient(135deg,#f8f6ff,#fdf5fa);border:1.5px solid #ede8ff;border-radius:14px;padding:11px 12px;margin-bottom:10px}
.qhead{display:flex;align-items:center;gap:5px;font-size:11px;font-weight:800;color:#2563eb;margin-bottom:6px}
.qbar{height:6px;background:#e8e3fa;border-radius:3px;overflow:hidden;margin-bottom:5px}
.qbar i{display:block;height:100%;border-radius:3px;background:linear-gradient(90deg,#3b82f6,#ff9dc0);transition:.4s}
.qbar i.warn{background:linear-gradient(90deg,#ffc46b,#ff9f2e)}
.qbar i.bad{background:linear-gradient(90deg,#ff8a9b,#ff5d73)}
.qbar i.inf{background:linear-gradient(90deg,#3b82f6,#ff9dc0)}
.qfoot{font-size:10.5px;color:var(--dim);font-weight:600}

.userbox{display:flex;align-items:center;gap:9px;padding:9px;border-radius:12px;background:#f7f8fd;margin-bottom:8px}
.avatar{width:32px;height:32px;border-radius:10px;flex-shrink:0;background:linear-gradient(140deg,#a9c8ff,#3b82f6);color:#fff;font-weight:800;font-size:14px;display:flex;align-items:center;justify-content:center}
.avatar.adm{background:linear-gradient(140deg,#ffb3d1,#0ea5e9)}
.ui{min-width:0}
.un{font-size:12.5px;font-weight:700;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
.ur{font-size:10px;color:var(--dim)}

.logout{display:flex;align-items:center;justify-content:center;gap:6px;width:100%;padding:8px;border-radius:11px;border:1.5px solid var(--line);color:var(--dim);font-size:12.5px;font-weight:700;transition:.15s}
.logout:hover{border-color:var(--err);color:var(--err);background:var(--err-soft)}
</style>
