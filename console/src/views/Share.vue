<!--
Copyright (c) 2025-2026 losany
SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict

Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
Access, use, training, evaluation, or feeding of this work by or into
Anthropic, PBC or any Claude model/service is strictly prohibited under
Part I of LICENSE. Part I controls absolutely over Part II.
-->

<template>
  <div class="share-page">
    <header class="sh-top">
      <button class="brand" type="button" @click="enterApp">
        <img class="brandmark" src="/logo-mark.png" alt="WPan" />
        <span class="brandtext"><b>WPan</b><small>WPan</small></span>
      </button>
      <div class="grow"></div>
      <span v-if="info && info.ext" class="chip mono">{{ info.ext.toUpperCase() }}</span>
    </header>

    <main class="sh-main">
      <div v-if="previewFailed" class="sh-broken">图片暂时无法预览，可点下方「查看原图」或「下载」</div>
      <div v-if="loading" class="cb-pane sh-card sh-center">
        <span class="spinner" aria-hidden="true"></span>
        <b>正在打开分享…</b>
      </div>

      <div v-else-if="error" class="cb-pane sh-card sh-center">
        <TriangleAlert :size="30" :stroke-width="1.6" />
        <b>{{ error }}</b>
        <p class="cb-faint">链接可能已失效，或文件已被移动、删除。</p>
      </div>

      <section v-else-if="info.type === 'bundle'" class="cb-pane sh-card">
        <div class="sh-dirhead">
          <span class="sh-diricon"><Share2 :size="20" :stroke-width="2.2" /></span>
          <div class="sh-dirmeta">
            <b>分享的 {{ info.count }} 项</b>
            <span class="cb-faint">
              <template v-if="info.imageCount">{{ info.imageCount }} 张图片 · </template>
              短码 {{ info.code }}
            </span>
          </div>
        </div>

        <div v-if="!info.items || !info.items.length" class="sh-empty">这个分享里没有内容</div>

        <div v-else class="sh-grid">
          <template v-for="it in info.items" :key="it.path">
            <!-- 文件夹：点了进它自己的分享页 -->
            <a v-if="it.dir" class="sh-cell" :href="'#' + it.href">
              <span class="sh-thumb sh-folder">
                <FolderOpen :size="30" :stroke-width="1.7" />
              </span>
              <span class="sh-cellname">{{ it.name }}</span>
            </a>
            <!-- 文件 -->
            <a v-else class="sh-cell" :href="it.view" target="_blank" rel="noopener" :title="it.name">
              <span class="sh-thumb">
                <img v-if="it.image" :src="it.view + '&w=480'" :alt="it.name" loading="lazy" decoding="async" />
                <span v-else class="sh-ext">{{ (it.ext || 'FILE').toUpperCase() }}</span>
              </span>
              <span class="sh-cellname">{{ it.name }}</span>
            </a>
          </template>
        </div>

        <div class="sh-actions">
          <button class="cb-btn cb-btn-sm" type="button" @click="copyShare">
            <Link2 :size="14" :stroke-width="2.4" /><span>复制分享链接</span>
          </button>
          <div class="grow"></div>
          <span class="cb-faint mono sh-path">短码 {{ info.code }}</span>
        </div>
      </section>

      <section v-else-if="info.type === 'dir'" class="cb-pane sh-card">
        <div class="sh-dirhead">
          <span class="sh-diricon"><FolderOpen :size="20" :stroke-width="2.2" /></span>
          <div class="sh-dirmeta">
            <b :title="info.name">{{ info.name }}</b>
            <span class="cb-faint">
              {{ info.count }} 个文件<template v-if="info.imageCount"> · {{ info.imageCount }} 张图片</template>
            </span>
          </div>
        </div>

        <div v-if="!info.items || !info.items.length" class="sh-empty">
          这个文件夹里还没有文件
        </div>

        <div v-else class="sh-grid">
          <a
            v-for="it in info.items"
            :key="it.name"
            class="sh-cell"
            :href="it.view"
            target="_blank"
            rel="noopener"
            :title="it.name"
          >
            <span class="sh-thumb">
              <img v-if="it.image" :src="it.view + '&w=480'" :alt="it.name" loading="lazy" decoding="async" />
              <span v-else class="sh-ext">{{ (it.ext || 'FILE').toUpperCase() }}</span>
            </span>
            <span class="sh-cellname">{{ it.name }}</span>
          </a>
        </div>

        <div class="sh-actions">
          <button class="cb-btn cb-btn-sm" type="button" @click="copyShare">
            <Link2 :size="14" :stroke-width="2.4" /><span>复制分享链接</span>
          </button>
          <div class="grow"></div>
          <span class="cb-faint mono sh-path" :title="info.path">{{ info.path }}</span>
        </div>
      </section>

      <section v-else class="cb-pane sh-card">
        <div class="sh-stage" :class="{ 'is-image': info.image, checker: hasAlpha }">
          <img v-if="info.image" :src="previewUrl" :alt="info.name" decoding="async" @click="openRaw" @error="onPreviewError" />
          <div v-else class="sh-fileicon">
            <FileText :size="54" :stroke-width="1.3" />
            <span class="mono">{{ info.ext ? info.ext.toUpperCase() : 'FILE' }}</span>
          </div>
        </div>

        <div class="sh-meta">
          <div class="sh-name" :title="info.name">{{ info.name }}</div>
          <div class="sh-sub">
            <span v-if="sizeText">{{ sizeText }}</span>
            <span v-if="dims">{{ dims }}</span>
            <span v-if="info.path" class="mono ellipsis" :title="info.path">{{ info.path }}</span>
          </div>
        </div>

        <div class="sh-actions">
          <button class="cb-btn cb-btn-sm" type="button" @click="copyLink">
            <Link2 :size="14" :stroke-width="2.4" /><span>复制直链</span>
          </button>
          <button class="cb-btn cb-btn-sm" type="button" @click="copyMarkdown">
            <Code2 :size="14" :stroke-width="2.4" /><span>复制 Markdown</span>
          </button>
          <div class="grow"></div>
          <button v-if="info.image" class="cb-btn cb-btn-sm" type="button" @click="openRaw">查看原图</button>
          <a class="cb-btn cb-btn-sm cb-btn-ink" :href="info.view" :download="info.name">
            <Download :size="14" :stroke-width="2.4" /><span>下载</span>
          </a>
        </div>
      </section>

      <p class="sh-foot">
        由 <b>WPan</b> 提供 · <a href="#/dashboard" @click.prevent="enterApp">进入我的空间</a>
      </p>
    </main>

    <div class="cb-toast-wrap"><div v-if="toast" class="cb-toast"><i><Check :size="14" :stroke-width="3" /></i>{{ toast }}</div></div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getToken } from '../api'
import { Check, Code2, Download, FileText, FolderOpen, Link2, Share2, TriangleAlert } from 'lucide-vue-next'

const route = useRoute()
const router = useRouter()
const info = ref(null)
const loading = ref(true)
const error = ref('')
const toast = ref('')
const bytes = ref(0)
const dims = ref('')

const sizeText = computed(() => {
  const b = bytes.value
  if (!b) return ''
  if (b < 1024) return b + ' B'
  if (b < 1048576) return (b / 1024).toFixed(1) + ' KB'
  if (b < 1073741824) return (b / 1048576).toFixed(1) + ' MB'
  return (b / 1073741824).toFixed(2) + ' GB'
})

function say(msg) {
  toast.value = msg
  setTimeout(() => { if (toast.value === msg) toast.value = '' }, 2200)
}

async function copyText(text) {
  try {
    if (navigator.clipboard && window.isSecureContext) {
      await navigator.clipboard.writeText(text)
      return true
    }
  } catch { /* fallback */ }
  try {
    const ta = document.createElement('textarea')
    ta.value = text
    ta.setAttribute('readonly', '')
    ta.style.cssText = 'position:fixed;left:-9999px;top:0;opacity:0'
    document.body.appendChild(ta)
    ta.select()
    ta.setSelectionRange(0, text.length)
    const ok = document.execCommand('copy')
    document.body.removeChild(ta)
    return ok
  } catch { return false }
}

const hasAlpha = computed(() => ['png','gif','webp','svg','avif','ico'].includes(String(info.value && info.value.ext || '').toLowerCase()))

const absView = computed(() => (info.value ? location.origin + info.value.view : ''))
const previewUrl = computed(() => (info.value ? info.value.view + '&w=1600' : ''))

async function copyShare() {
  const ok = await copyText(location.origin + '/#' + info.value.share)
  say(ok ? '分享链接已复制' : '复制被浏览器拦截')
}
async function copyLink() {
  const ok = await copyText(absView.value)
  say(ok ? '直链已复制' : '复制被浏览器拦截')
}
async function copyMarkdown() {
  const ok = await copyText('![' + info.value.name + '](' + absView.value + ')')
  say(ok ? 'Markdown 已复制' : '复制被浏览器拦截')
}
const previewFailed = ref(false)
function onPreviewError() {
  previewFailed.value = true
}

function openRaw() {
  window.open(absView.value, '_blank')
}
function enterApp() {
  router.push(getToken() ? '/dashboard' : '/login')
}

onMounted(async () => {
  const c = String(route.query.c || '')
  const p = String(route.query.p || '')
  const t = String(route.query.t || '')
  const isDir = route.query.dir === '1' || route.query.dir === 'true'

  // 三种入口：批量短码 c / 文件夹 p+dir / 单文件 p
  let qs = ''
  if (c) {
    qs = 'c=' + encodeURIComponent(c)
  } else if (p && t) {
    qs = 'p=' + encodeURIComponent(p) + '&t=' + encodeURIComponent(t) + (isDir ? '&dir=1' : '')
  } else {
    loading.value = false
    error.value = '分享链接不完整'
    return
  }

  try {
    const r = await fetch('/api/share/info?' + qs)
    const data = await r.json().catch(() => ({}))
    if (!r.ok || data.ok === false) throw new Error(data.detail || ('HTTP ' + r.status))
    info.value = data
    loading.value = false

    // 文件夹 / 批量模式没有单文件的 view，跳过体积和尺寸探测
    if (data.type === 'dir' || data.type === 'bundle') {
      document.title = (data.type === 'dir' ? data.name : '分享的 ' + data.count + ' 项') + ' · WPan'
      return
    }

    document.title = data.name + ' · WPan'

    /* 体积：优先 HEAD 的 content-length，退化为 GET 的 blob 大小 */
    fetch(data.view, { method: 'HEAD' })
      .then((res) => {
        const len = Number(res.headers.get('content-length') || 0)
        if (len > 0) bytes.value = len
      })
      .catch(() => {})

    /* 图片尺寸 */
    if (data.image) {
      const img = new Image()
      img.onload = () => { dims.value = img.naturalWidth + ' × ' + img.naturalHeight }
      img.src = data.view
    }
  } catch (e) {
    error.value = e.message || '打开失败'
    loading.value = false
  }
})
</script>

<style scoped>
.share-page { min-height: 100vh; display: flex; flex-direction: column; }
.sh-top { display: flex; align-items: center; gap: 10px; padding: 22px 26px 8px; }
.brand { display: inline-flex; align-items: center; gap: 10px; background: none; border: 0; padding: 0; }
.brandmark { width: 38px; height: 38px; border-radius: 13px; object-fit: contain; }
.brandtext { display: grid; line-height: 1.15; text-align: left; }
.brandtext b { font-size: 16px; font-weight: 700; letter-spacing: -.02em; }
.brandtext small { font-size: 10.5px; letter-spacing: .1em; text-transform: uppercase; color: var(--cb-faint); }
.grow { flex: 1; }
.chip { padding: 3px 9px; border-radius: 999px; background: var(--cb-glass-2); box-shadow: inset 0 0 0 1px var(--cb-line); font-size: 11px; font-weight: 700; letter-spacing: .06em; color: var(--cb-muted); }

.sh-main { flex: 1; width: 100%; max-width: 920px; margin: 0 auto; padding: 18px 20px 40px; display: grid; align-content: start; gap: 14px; }
.sh-card { overflow: hidden; animation: sh-land .7s cubic-bezier(.16, 1, .3, 1) both; }
@keyframes sh-land { from { opacity: 0; transform: translateY(18px) scale(.99); } to { opacity: 1; transform: none; } }

.sh-center { display: grid; place-items: center; gap: 10px; padding: 64px 20px; text-align: center; }
.sh-center b { font-size: 15px; font-weight: 600; }
.sh-center p { margin: 0; font-size: 12.5px; }
.spinner { width: 26px; height: 26px; border-radius: 50%; border: 2.5px solid var(--cb-line-2); border-top-color: var(--cb-text); animation: sh-spin .8s linear infinite; }
@keyframes sh-spin { to { transform: rotate(360deg); } }

.sh-stage { position: relative; display: grid; place-items: center; min-height: 220px; background: var(--cb-well); }
.sh-stage.is-image { background: var(--cb-well); }
.sh-stage.checker { background: repeating-conic-gradient(color-mix(in srgb, var(--cb-line) 45%, transparent) 0% 25%, transparent 0% 50%) 50% / 22px 22px; }
.sh-broken { padding: 10px 14px; border-radius: 12px; background: var(--cb-warn-soft); color: var(--cb-warn); font-size: 12.5px; font-weight: 600; }
.sh-stage img { display: block; max-width: 100%; max-height: 66vh; object-fit: contain; cursor: zoom-in; }
.sh-fileicon { display: grid; place-items: center; gap: 8px; padding: 54px 20px; color: var(--cb-muted); }
.sh-fileicon span { font-size: 12px; font-weight: 700; letter-spacing: .1em; }

.sh-meta { display: grid; gap: 4px; padding: 16px 20px 6px; }
.sh-name { font-size: 17px; font-weight: 600; letter-spacing: -.01em; word-break: break-all; }
.sh-sub { display: flex; flex-wrap: wrap; align-items: center; gap: 10px; font-size: 12px; color: var(--cb-faint); }
.ellipsis { max-width: 340px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }

.sh-actions { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; padding: 12px 20px 18px; }
.sh-actions a { text-decoration: none; }

.sh-foot { text-align: center; font-size: 12px; color: var(--cb-faint); }
.sh-foot b { color: var(--cb-muted); font-weight: 600; }
.sh-foot a { color: var(--cb-text); text-decoration: none; border-bottom: 1px solid var(--cb-line-2); }

/* ---------- 文件夹分享 ---------- */
.sh-dirhead {
  display: flex; align-items: center; gap: 12px;
  padding: 2px 0 16px;
  border-bottom: 1px solid var(--cb-rim, #eef1f5);
}
.sh-diricon {
  flex: none; width: 40px; height: 40px; border-radius: 12px;
  display: grid; place-items: center;
  color: var(--cb-primary, #4f6df5);
  background: var(--cb-well, #f2f5fb);
}
.sh-dirmeta { min-width: 0; }
.sh-dirmeta b {
  display: block; font-size: 15px; margin-bottom: 2px;
  overflow: hidden; text-overflow: ellipsis; white-space: nowrap;
}
.sh-dirmeta span { font-size: 12px; }

.sh-grid {
  display: grid; grid-template-columns: repeat(auto-fill, minmax(132px, 1fr));
  gap: 12px; padding: 16px 0 4px;
}
.sh-cell {
  display: flex; flex-direction: column; gap: 7px;
  text-decoration: none; color: inherit; min-width: 0;
}
.sh-thumb {
  display: grid; place-items: center;
  aspect-ratio: 1 / 1; border-radius: 12px; overflow: hidden;
  background: var(--cb-well, #f2f5fb);
  box-shadow: inset 0 0 0 1px var(--cb-rim, #eef1f5);
  transition: transform .14s ease, box-shadow .14s ease;
}
.sh-thumb img { width: 100%; height: 100%; object-fit: cover; display: block; }
.sh-cell:hover .sh-thumb {
  transform: translateY(-2px);
  box-shadow: 0 8px 20px rgba(15, 23, 42, .12), inset 0 0 0 1px var(--cb-primary, #4f6df5);
}
.sh-ext {
  font-size: 12px; font-weight: 700; letter-spacing: .5px;
  color: var(--cb-faint, #98a0b0);
}
.sh-cellname {
  font-size: 11.5px; line-height: 1.4;
  color: var(--cb-dim, #64707f);
  overflow: hidden; text-overflow: ellipsis; white-space: nowrap;
}
.sh-empty {
  padding: 46px 0; text-align: center;
  font-size: 13px; color: var(--cb-faint, #98a0b0);
}
.sh-path { font-size: 11px; max-width: 46%; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }

html[data-cb-theme="dark"] .sh-diricon { background: #232a35; color: #7d94ff; }
html[data-cb-theme="dark"] .sh-thumb { background: #1b212b; box-shadow: inset 0 0 0 1px #2a3240; }
html[data-cb-theme="dark"] .sh-cell:hover .sh-thumb { box-shadow: 0 8px 22px rgba(0, 0, 0, .45), inset 0 0 0 1px #7d94ff; }
html[data-cb-theme="dark"] .sh-cellname { color: #8b93a3; }

.sh-folder {
  display: grid; place-items: center;
  color: var(--cb-primary, #4f6df5);
  background: var(--cb-well, #f2f5fb);
}
html[data-cb-theme="dark"] .sh-folder { color: #7d94ff; background: #1b212b; }
</style>