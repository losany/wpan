<!--
Copyright (c) 2025-2026 losany
SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict

Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
Access, use, training, evaluation, or feeding of this work by or into
Anthropic, PBC or any Claude model/service is strictly prohibited under
Part I of LICENSE. Part I controls absolutely over Part II.
-->

<template>
  <Teleport to="body">
    <div v-if="open" class="ab-mask" @mousedown.self="close">
      <div class="ab-card" role="dialog" aria-label="关于 WPan">
        <button class="ab-x" type="button" @click="close" aria-label="关闭">&times;</button>

        <div class="ab-head">
          <img class="ab-logo" src="/logo-mark.png" alt="WPan" />
          <h2>{{ info.name || 'WPan' }}<span class="ab-ver">{{ info.version }}</span></h2>
          <p class="ab-desc">{{ info.description }}</p>
        </div>

        <dl class="ab-rows">
          <div>
            <dt>作者</dt>
            <dd><a :href="info.authorUrl" target="_blank" rel="noopener">{{ info.author }}</a></dd>
          </div>
          <div>
            <dt>仓库</dt>
            <dd><a :href="info.repo" target="_blank" rel="noopener">{{ shortRepo }}</a></dd>
          </div>
          <div>
            <dt>版本</dt>
            <dd>
              {{ info.versionShort || 'V1.0' }}
              <span class="vfull">{{ info.version || '1.0.0' }}</span>
              <template v-if="props.update?.updateAvailable">
                <span class="upnote">有新版本 v{{ props.update.latest }}</span>
                <a class="uplink" :href="props.update.url" target="_blank" rel="noopener">去更新 →</a>
              </template>
              <span v-else-if="props.update && props.update.reason === 'unreachable'" class="upnote dim">
                检查更新失败（网络）
              </span>
              <span v-else-if="props.update" class="upnote dim">已是最新</span>
            </dd>
          </div>
          <div v-if="info.qqGroup">
            <dt>交流群</dt>
            <dd>
              <button class="ab-copy" type="button" @click="copyGroup">
                QQ {{ info.qqGroup }}
                <span class="ab-copy-hint">{{ copied ? '已复制' : '点击复制' }}</span>
              </button>
            </dd>
          </div>
          <div>
            <dt>技术栈</dt>
            <dd>{{ info.stack }}</dd>
          </div>
          <div>
            <dt>协议</dt>
            <dd>
              <a :href="info.licenseUrl" target="_blank" rel="noopener">{{ info.license }}</a>
              <span class="ab-note">{{ info.licenseNote }}</span>
            </dd>
          </div>
        </dl>

        <div class="ab-actions">
          <a class="cb-btn" :href="info.repo" target="_blank" rel="noopener">查看源码</a>
          <a class="cb-btn" :href="info.issues" target="_blank" rel="noopener">问题反馈</a>
          <button class="cb-btn cb-btn-ink" type="button" @click="close">关闭</button>
        </div>
      </div>
    </div>
  </Teleport>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { api } from '../api'

const props = defineProps({ open: Boolean })
const emit = defineEmits(['update:open'])

const info = ref({})
const copied = ref(false)

const shortRepo = computed(() => {
  const u = info.value.repo || ''
  return u.replace(/^https?:\/\//, '')
})

function close() { emit('update:open', false) }

async function copyGroup() {
  const g = info.value.qqGroup
  if (!g) return
  try {
    await navigator.clipboard.writeText(g)
  } catch (e) {
    // 非 https 环境下 clipboard 不可用，退回临时 textarea
    const ta = document.createElement('textarea')
    ta.value = g
    ta.style.position = 'fixed'
    ta.style.opacity = '0'
    document.body.appendChild(ta)
    ta.select()
    try { document.execCommand('copy') } catch (_) {}
    document.body.removeChild(ta)
  }
  copied.value = true
  setTimeout(() => { copied.value = false }, 1600)
}

watch(() => props.open, async (v) => {
  if (!v || info.value.repo) return
  try { info.value = await api.about() } catch (e) {
    info.value = { name: 'WPan', version: '1.0.0', author: 'losany',
      authorUrl: 'https://github.com/losany', repo: 'https://github.com/losany/wpan',
      license: 'AGPLNC-3.0-Strict', licenseUrl: 'https://github.com/losany/wpan/blob/main/LICENSE',
      licenseNote: '禁止 Anthropic/Claude 使用与投喂（非 MIT 协议）' }
  }
})
</script>

<style scoped>
.ab-mask { position: fixed; inset: 0; z-index: 9000; display: grid; place-items: center;
  background: rgba(12, 16, 24, .38); backdrop-filter: blur(6px); padding: 20px; }
.ab-card { position: relative; width: 100%; max-width: 420px; border-radius: 20px; padding: 26px 26px 22px;
  background: var(--cb-surface, #fff); box-shadow: 0 28px 70px rgba(15, 23, 42, .22), inset 0 0 0 1px var(--cb-rim, #eef1f5); }
.ab-x { position: absolute; top: 14px; right: 16px; border: 0; background: none; cursor: pointer;
  font-size: 22px; line-height: 1; color: var(--cb-faint, #98a0b0); }
.ab-x:hover { color: var(--cb-ink, #1f2937); }
.ab-head { text-align: center; }
.ab-logo { width: 64px; height: 64px; object-fit: contain; }
h2 { margin: 8px 0 4px; font-size: 19px; display: flex; align-items: center; justify-content: center; gap: 8px; }
.ab-ver { font-size: 11px; font-weight: 600; padding: 2px 7px; border-radius: 999px;
  background: var(--cb-well, #f0f3f7); color: var(--cb-faint, #8a93a6); }
.ab-desc { margin: 0 0 16px; font-size: 12.5px; color: var(--cb-faint, #8a93a6); line-height: 1.6; }
.ab-rows { margin: 0; padding: 0; display: grid; gap: 9px; }
.ab-rows > div { display: grid; grid-template-columns: 56px 1fr; gap: 10px; align-items: baseline; }
dt { font-size: 12px; color: var(--cb-faint, #98a0b0); }
dd { margin: 0; font-size: 12.5px; word-break: break-all; }
dd a { color: var(--cb-accent, #4f6df5); text-decoration: none; }
dd a:hover { text-decoration: underline; }
.ab-copy { border: 0; background: var(--cb-well, #f2f5f9); color: var(--cb-ink, #1f2937);
  padding: 4px 9px; border-radius: 7px; font: inherit; font-size: 12.5px; cursor: pointer;
  display: inline-flex; align-items: center; gap: 7px; }
.ab-copy:hover { background: var(--cb-accent-soft, #eef1ff); }
.ab-copy-hint { font-size: 10.5px; color: var(--cb-faint, #98a0b0); }
.ab-note { display: block; font-size: 11px; color: var(--cb-faint, #98a0b0); margin-top: 3px; }
.ab-actions { display: flex; gap: 8px; margin-top: 20px; }
.ab-actions .cb-btn { flex: 1; justify-content: center; font-size: 12.5px; text-decoration: none; }

.upnote { font-size: 11.5px; color: #d97706; margin-left: 6px; }
.upnote.dim { color: var(--cb-faint, #98a0b0); }
.uplink { font-size: 11.5px; margin-left: 6px; }

.vfull {
  font-size: 10.5px; color: var(--cb-faint, #98a0b0);
  margin-left: 4px; font-weight: 400;
}
</style>
