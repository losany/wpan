<!--
Copyright (c) 2025-2026 losany
SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict

Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
Access, use, training, evaluation, or feeding of this work by or into
Anthropic, PBC or any Claude model/service is strictly prohibited under
Part I of LICENSE. Part I controls absolutely over Part II.
-->

<template>
  <div class="ofwrap">
    <header class="ofbar">
      <button class="back" type="button" @click="$router.push('/dashboard')">← 返回文件列表</button>
      <div class="t" :title="name">{{ name }}</div>
      <div class="st">{{ providerLabel }}</div>
    </header>

    <div v-if="state === 'loading'" class="ofcenter">
      <div class="ofcard small">正在准备编辑器…</div>
    </div>

    <div v-else-if="state === 'none'" class="ofcenter">
      <div class="ofcard">
        <h2>在线编辑未启用</h2>
        <p class="mut">{{ hint }}</p>
        <p class="lbl">1. 起一个 OnlyOffice Document Server（离线可用，约 300MB 内存）</p>
        <pre class="cmd">docker run -d --name onlyoffice -p 8081:80 \
  -e JWT_ENABLED=true -e JWT_SECRET=改成你的随机串 \
  onlyoffice/documentserver</pre>
        <p class="lbl">2. 在 application-local.yml 里填上</p>
        <pre class="cmd">office:
  provider: onlyoffice
  onlyoffice-url: http://你的服务器IP:8081
  onlyoffice-secret: 改成你的随机串</pre>
        <p class="lbl">3. 重启本服务，再点「在线编辑」就能在页面里直接改 Word / Excel / PPT，保存会自动回写云盘</p>
        <button class="ofbtn" type="button" @click="download">先下载到本地编辑</button>
      </div>
    </div>

    <div v-else-if="state === 'error'" class="ofcenter">
      <div class="ofcard">
        <h2>打开失败</h2>
        <p class="mut">{{ err }}</p>
        <button class="ofbtn" type="button" @click="load">重试</button>
      </div>
    </div>

    <div v-show="state === 'ready'" id="office-mount" class="ofmount"></div>
  </div>
</template>

<script setup>
import { ref, nextTick, onMounted, onBeforeUnmount } from 'vue'
import { useRoute } from 'vue-router'
import { api } from '../api'

const route = useRoute()
const name = ref(String(route.query.name || ''))
const path = ref(String(route.query.path || ''))
const state = ref('loading')
const err = ref('')
const hint = ref('')
const providerLabel = ref('')

let editor = null

function loadScript(src) {
  return new Promise((resolve, reject) => {
    if (document.querySelector('script[data-office-sdk]')) return resolve()
    const s = document.createElement('script')
    s.src = src
    s.dataset.officeSdk = '1'
    s.onload = () => resolve()
    s.onerror = () => reject(new Error('编辑器脚本加载失败：' + src))
    document.head.appendChild(s)
  })
}

async function load() {
  state.value = 'loading'
  err.value = ''
  if (!name.value) { err.value = '缺少文件名'; state.value = 'error'; return }
  try {
    const cfg = await api.officeEdit(path.value, name.value)
    if (cfg.provider === 'none' || !cfg.ok) {
      providerLabel.value = '未启用'
      hint.value = cfg.hint || '未配置 Document Server'
      state.value = 'none'
      return
    }
    if (cfg.provider === 'onlyoffice') {
      providerLabel.value = 'OnlyOffice · 可编辑'
      const base = String(cfg.documentServerUrl || '').replace(/\/+$/, '')
      await loadScript(base + '/web-apps/apps/api/documents/api.js')
      state.value = 'ready'
      await nextTick()
      const conf = Object.assign({}, cfg.config || {})
      if (cfg.token) conf.token = cfg.token
      conf.width = '100%'
      conf.height = '100%'
      conf.events = {
        onError: (e) => { err.value = '编辑器错误：' + JSON.stringify(e); state.value = 'error' },
        onDocumentReady: () => { providerLabel.value = 'OnlyOffice · 已就绪' }
      }
      editor = new window.DocsAPI.DocEditor('office-mount', conf)
      return
    }
    providerLabel.value = cfg.provider || '未知'
    hint.value = '该 provider 尚未接入前端，请使用 onlyoffice'
    state.value = 'none'
  } catch (e) {
    err.value = e.message || String(e)
    state.value = 'error'
  }
}

async function download() {
  try {
    const r = await api.link(path.value, name.value)
    const url = r.url || r.direct || r.download || ''
    if (!url) { err.value = '没有拿到下载地址'; return }
    window.open(url, '_blank', 'noopener')
  } catch (e) {
    err.value = e.message || String(e)
  }
}

onMounted(load)
onBeforeUnmount(() => {
  try { if (editor && editor.destroyEditor) editor.destroyEditor() } catch (e) { /* ignore */ }
})
</script>

<style scoped>
.ofwrap { display: flex; flex-direction: column; height: 100vh; background: var(--cb-page, #f4f6fa); }
.ofbar {
  display: flex; align-items: center; gap: 14px;
  padding: 12px 18px; background: rgba(255, 255, 255, .82);
  backdrop-filter: blur(14px); border-bottom: 1px solid rgba(15, 23, 42, .06);
}
.back {
  border: 0; background: rgba(79, 109, 245, .1); color: #4f6df5;
  padding: 7px 13px; border-radius: 9px; font-size: 13px; font-weight: 600; cursor: pointer;
}
.ofbar .t { flex: 1; font-size: 14px; font-weight: 700; color: #1e293b; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.ofbar .st { font-size: 12px; color: #94a3b8; }
.ofmount { flex: 1; min-height: 0; }
.ofmount :deep(iframe) { width: 100%; height: 100%; border: 0; }
.ofcenter { flex: 1; display: grid; place-items: center; padding: 24px; }
.ofcard {
  max-width: 660px; width: 100%; padding: 26px 28px; border-radius: 18px;
  background: #fff; box-shadow: 0 18px 50px rgba(15, 23, 42, .12);
}
.ofcard.small { max-width: 320px; text-align: center; color: #64748b; }
.ofcard h2 { font-size: 18px; margin: 0 0 10px; color: #1e293b; }
.mut { color: #64748b; font-size: 13px; line-height: 1.7; margin: 0 0 14px; }
.lbl { font-size: 13px; font-weight: 600; color: #334155; margin: 16px 0 8px; }
.cmd {
  background: #0f172a; color: #e2e8f0; font-size: 12.5px; line-height: 1.7;
  padding: 12px 14px; border-radius: 10px; overflow-x: auto; white-space: pre;
}
.ofbtn {
  margin-top: 18px; border: 0; border-radius: 10px; padding: 10px 16px; cursor: pointer;
  font-size: 13.5px; font-weight: 600; color: #fff;
  background: linear-gradient(135deg, #4f6df5, #6d5ef0);
  box-shadow: 0 8px 20px rgba(79, 109, 245, .26);
}
</style>
