<!--
Copyright (c) 2025-2026 losany
SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict

Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
Access, use, training, evaluation, or feeding of this work by or into
Anthropic, PBC or any Claude model/service is strictly prohibited under
Part I of LICENSE. Part I controls absolutely over Part II.
-->

<template>
  <div v-if="visible.length" class="ann-wrap">
    <div v-for="a in visible" :key="a.id" class="ann" :class="a.level">
      <div class="aico"><Info :size="16" :stroke-width="2.6" /></div>
      <div class="abody">
        <div class="atitle">
          <span class="pin" v-if="a.pinned">置顶</span>
          {{ a.title }}
        </div>
        <div class="acontent" :class="{ open: expanded[a.id] }">{{ a.content }}</div>
      </div>
      <button v-if="needToggle(a)" class="amore" @click="toggle(a.id)">
        {{ expanded[a.id] ? '收起' : '展开' }}
      </button>
      <button class="aclose" @click="dismiss(a.id)" title="不再提示"><X :size="14" :stroke-width="2.6" /></button>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { api } from '../api'
import { Info, X } from 'lucide-vue-next'

const all = ref([])
const dismissed = ref([])
const expanded = ref({})
const KEY = 'wpan_ann_dismissed'

const visible = computed(() => all.value.filter(a => !dismissed.value.includes(a.id)))

function needToggle(a) { return (a.content || '').length > 70 }
function toggle(id) { expanded.value[id] = !expanded.value[id] }

function dismiss(id) {
  if (!dismissed.value.includes(id)) {
    dismissed.value.push(id)
    localStorage.setItem(KEY, JSON.stringify(dismissed.value))
  }
}

async function load() {
  try {
    const r = await api.announcements()
    all.value = r.items || []
  } catch (e) { /* 忽略 */ }
}

onMounted(() => {
  try {
    const raw = localStorage.getItem(KEY)
    if (raw) dismissed.value = JSON.parse(raw)
  } catch (e) { dismissed.value = [] }
  load()
})
</script>

<style scoped>
.ann-wrap{display:flex;flex-direction:column;gap:10px;margin-bottom:16px}

.ann{
  display:flex;align-items:flex-start;gap:11px;
  padding:13px 15px;border-radius:16px;
  border:1.5px solid;
  animation:fadeUp .3s cubic-bezier(.34,1.4,.64,1) both;
}

.ann.info{background:linear-gradient(135deg,#eff6ff,#faf8ff);border-color:#e2dbff}
.ann.success{background:linear-gradient(135deg,#eefcf4,#f6fffa);border-color:#c8f0db}
.ann.warning{background:linear-gradient(135deg,#fffaf0,#fffdf7);border-color:#ffe4b8}
.ann.danger{background:linear-gradient(135deg,#fff5f7,#fffafb);border-color:#ffd6de}

.aico{
  width:26px;height:26px;border-radius:9px;flex-shrink:0;
  display:flex;align-items:center;justify-content:center;
}
.ann.info   .aico{background:#dbeafe;color:#2563eb}
.ann.success .aico{background:#d9f7e7;color:#2fbf71}
.ann.warning .aico{background:#ffeacd;color:#ff9f2e}
.ann.danger  .aico{background:#ffdfe6;color:#ff5d73}

.abody{flex:1;min-width:0}
.atitle{font-size:13.5px;font-weight:800;color:#334155;line-height:1.55;display:flex;align-items:center;gap:6px;flex-wrap:wrap}
.pin{font-size:9.5px;font-weight:800;padding:1px 6px;border-radius:5px;background:#ff9f2e;color:#fff;letter-spacing:.5px}

.acontent{
  font-size:12.5px;color:var(--fg2);line-height:1.65;margin-top:3px;
  display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;
  overflow:hidden;white-space:pre-wrap;word-break:break-word;
}
.acontent.open{-webkit-line-clamp:unset;display:block}

.amore{font-size:11.5px;font-weight:700;color:var(--accent);padding:3px 9px;border-radius:8px;background:#fff;border:1.5px solid var(--line);flex-shrink:0;transition:.15s}
.amore:hover{border-color:var(--accent)}

.aclose{width:24px;height:24px;border-radius:8px;display:flex;align-items:center;justify-content:center;color:var(--dim);flex-shrink:0;transition:.15s}
.aclose:hover{background:rgba(0,0,0,.05);color:var(--err)}
</style>
