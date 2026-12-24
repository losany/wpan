<!--
Copyright (c) 2025-2026 losany
SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict

Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
Access, use, training, evaluation, or feeding of this work by or into
Anthropic, PBC or any Claude model/service is strictly prohibited under
Part I of LICENSE. Part I controls absolutely over Part II.
-->

<template>
  <div class="dockrail">
    <nav class="cb-dock" aria-label="主导航">
      <button class="cb-dock-btn brandbtn" type="button" :title="'WPan'" @click="go('/dashboard')">
        <img class="brandmark" src="/logo-mark.png" alt="WPan" />
        <span class="cb-tipr">WPan</span>
      </button>

      <span class="cb-dock-sep"></span>

      <button
        v-for="it in primary"
        :key="it.key"
        class="cb-dock-btn"
        type="button"
        :class="{ on: active === it.key }"
        :aria-current="active === it.key ? 'page' : undefined"
        :aria-label="it.label"
        @click="go(it.to)"
      >
        <component :is="it.icon" :size="18" :stroke-width="2.2" />
        <span v-if="it.badge" class="badge">{{ it.badge }}</span>
        <span class="cb-tipr">{{ it.label }}</span>
      </button>

      <template v-if="isAdmin">
        <span class="cb-dock-sep"></span>
        <button
          v-for="it in manage"
          :key="it.key"
          class="cb-dock-btn"
          type="button"
          :class="{ on: active === it.key }"
          :aria-current="active === it.key ? 'page' : undefined"
          :aria-label="it.label"
          @click="go(it.to)"
        >
          <component :is="it.icon" :size="18" :stroke-width="2.2" />
          <span class="cb-tipr">{{ it.label }}</span>
        </button>
      </template>

      <span class="cb-dock-sep"></span>

      <button class="cb-dock-btn" type="button" :aria-label="ui.theme === 'dark' ? '切到浅色' : '切到深色'" @click="toggleTheme">
        <Sun v-if="ui.theme === 'dark'" :size="18" :stroke-width="2.2" />
        <Moon v-else :size="18" :stroke-width="2.2" />
        <span class="cb-tipr">{{ ui.theme === 'dark' ? '浅色模式' : '深色模式' }}</span>
      </button>

      <div class="palwrap">
        <button
          class="cb-dock-btn"
          type="button"
          :aria-label="ui.perf === 'low' ? '切到画质模式' : '切到性能模式'"
          :title="ui.perf === 'low' ? '性能模式（已精简特效）' : '画质模式（玻璃拟态）'"
          :class="{ on: ui.perf === 'low' }"
          @click="togglePerf"
        >
          <Zap :size="18" :stroke-width="2.2" />
        </button>
        <button class="cb-dock-btn" type="button" aria-label="配色" :aria-expanded="palOpen" @click="palOpen = !palOpen">
          <Palette :size="18" :stroke-width="2.2" />
          <span class="cb-tipr">配色 · {{ palLabel }}</span>
        </button>
        <transition name="pop">
          <div v-if="palOpen" class="palpop cb-float">
            <p class="paltitle">配色</p>
            <button
              v-for="p in PALETTES"
              :key="p.id"
              type="button"
              class="palbtn"
              :class="{ on: ui.palette === p.id }"
              @click="pick(p.id)"
            >
              <span class="swatches">
                <i v-for="c in p.sw" :key="c" :style="{ background: c }"></i>
              </span>
              <span class="palname">{{ p.label }}</span>
              <Check v-if="ui.palette === p.id" :size="13" :stroke-width="3" />
            </button>
          </div>
        </transition>
      </div>

      <span class="cb-dock-sep"></span>

      <button class="cb-dock-btn" type="button" aria-label="关于" @click="aboutOpen = true">
        <Info :size="18" :stroke-width="2.2" />
        <span v-if="props.update?.updateAvailable" class="updot" :title="'有新版本 v' + props.update.latest"></span>
        <span class="cb-tipr">关于</span>
      </button>

      <button class="cb-dock-btn" type="button" aria-label="退出登录" @click="logout">
        <LogOut :size="18" :stroke-width="2.2" />
        <span class="cb-tipr">退出登录</span>
      </button>
    </nav>
  </div>
  <AboutDialog v-model:open="aboutOpen" :update="props.update" />

  <nav class="mobiledock cb-dock" aria-label="主导航">
    <button v-for="it in mobileItems" :key="it.key" class="cb-dock-btn" type="button" :class="{ on: active === it.key }" @click="go(it.to)">
      <component :is="it.icon" :size="18" :stroke-width="2.2" />
    </button>
    <button class="cb-dock-btn" type="button" @click="toggleTheme">
      <Sun v-if="ui.theme === 'dark'" :size="18" :stroke-width="2.2" />
      <Moon v-else :size="18" :stroke-width="2.2" />
    </button>
    <button class="cb-dock-btn" type="button" @click="logout">
      <LogOut :size="18" :stroke-width="2.2" />
    </button>
  </nav>
</template>

<script setup>
import AboutDialog from './AboutDialog.vue'
import { computed, ref, onMounted, onBeforeUnmount } from 'vue'
import { useRouter } from 'vue-router'
import {
  Folder, Clock, Users, Bell, Code2, ScrollText, Settings, Activity,
  Sun, Moon, Palette, LogOut, Check, Zap, Info
} from 'lucide-vue-next'
import { getUser, clearAuth, api } from '../api'
import { ui, PALETTES, toggleTheme, setPalette, togglePerf } from '../theme'

const props = defineProps({ active: { type: String, default: 'files' } })
const router = useRouter()
const user = computed(() => getUser())
const isAdmin = computed(() => String(user.value?.role || '').toUpperCase() === 'ADMIN')
const userCount = ref(0)
const palOpen = ref(false)
const palLabel = computed(() => (PALETTES.find(p => p.id === ui.palette) || {}).label || '')

const primary = computed(() => [
  { key: 'files', label: '我的文件', icon: Folder, to: '/dashboard' },
  { key: 'recent', label: '最近上传', icon: Clock, to: '/dashboard?view=recent' }
])

const manage = computed(() => [
  { key: 'users', label: '用户', icon: Users, to: '/admin?tab=users', badge: userCount.value || '' },
  { key: 'ann', label: '公告', icon: Bell, to: '/admin?tab=ann' },
  { key: 'open', label: '开放平台', icon: Code2, to: '/open' },
  { key: 'audit', label: '审计日志', icon: ScrollText, to: '/admin?tab=audit' },
  { key: 'settings', label: '系统设置', icon: Settings, to: '/admin?tab=settings' },
  { key: 'monitor', label: '运行监控', icon: Activity, to: '/admin?tab=monitor' }
])

const mobileItems = computed(() => {
  const all = [...primary.value, ...(isAdmin.value ? manage.value.slice(0, 3) : [])]
  return all.filter(i => ['files', 'recent', 'users', 'ann', 'open'].includes(i.key))
})

function go(p) {
  palOpen.value = false
  if (router.currentRoute.value.fullPath !== p) router.push(p)
}
function pick(id) { setPalette(id); palOpen.value = false }
const aboutOpen = ref(false)

function logout() { clearAuth(); router.push('/login') }

function onDocClick(e) {
  if (palOpen.value && !e.target.closest('.palwrap')) palOpen.value = false
}
onMounted(async () => {
  document.addEventListener('click', onDocClick)
  if (isAdmin.value) {
    try { const s = await api.adminStats(); userCount.value = s.users || 0 } catch {}
  }
})
onBeforeUnmount(() => document.removeEventListener('click', onDocClick))
</script>

<style scoped>
.dockrail { position: fixed; left: 16px; top: 0; height: 100vh; display: flex; align-items: center; z-index: 30; }
.brandbtn { opacity: 1; }
.brandmark { width: 26px; height: 26px; border-radius: 8px; object-fit: contain; }
.badge { position: absolute; top: 3px; right: 2px; min-width: 16px; height: 16px; padding: 0 4px; border-radius: 999px; background: var(--cb-coral); color: #14202a; font-size: 10px; font-weight: 800; line-height: 16px; }
.palwrap { position: relative; }
.palpop { position: absolute; left: calc(100% + 12px); top: 50%; transform: translateY(-50%); width: 190px; padding: 10px; border-radius: 18px; display: grid; gap: 4px; z-index: 70; }
.paltitle { font-size: 11px; font-weight: 700; color: var(--cb-faint); padding: 2px 6px 4px; letter-spacing: .06em; text-transform: uppercase; }
.palbtn { display: flex; align-items: center; gap: 9px; padding: 7px 8px; border-radius: 12px; font-size: 12.5px; font-weight: 600; color: var(--cb-text); transition: background-color .18s; }
.palbtn:hover { background: var(--cb-well); }
.palbtn.on { background: var(--cb-well); }
.swatches { display: grid; grid-template-columns: 1fr 1fr; width: 24px; height: 24px; border-radius: 8px; overflow: hidden; box-shadow: inset 0 0 0 1px rgba(0, 0, 0, .08); }
.swatches i { display: block; }
.palname { flex: 1; text-align: left; }
.pop-enter-active, .pop-leave-active { transition: opacity .2s, transform .2s cubic-bezier(.22, 1, .36, 1); }
.pop-enter-from, .pop-leave-to { opacity: 0; transform: translate(-6px, -50%); }
.mobiledock { display: none; }
@media (max-width: 1023px) {
  .dockrail { display: none; }
  .mobiledock { display: flex; flex-direction: row; position: fixed; left: 12px; right: 12px; bottom: max(12px, env(safe-area-inset-bottom)); z-index: 40; justify-content: center; border-radius: 999px; padding: 6px; }
  .mobiledock .cb-dock-btn.on::after { right: auto; left: 50%; top: auto; bottom: 2px; margin: 0 0 0 -2.5px; }
}

.updot {
  position: absolute; top: 7px; right: 7px;
  width: 7px; height: 7px; border-radius: 50%;
  background: #ef4444; box-shadow: 0 0 0 2px var(--cb-tool, #1a1f2b);
  animation: upd-pulse 2s ease-in-out infinite;
}
@keyframes upd-pulse { 0%, 100% { opacity: 1 } 50% { opacity: .45 } }
</style>
