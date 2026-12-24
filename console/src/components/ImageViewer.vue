<!--
Copyright (c) 2025-2026 losany
SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict

Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
Access, use, training, evaluation, or feeding of this work by or into
Anthropic, PBC or any Claude model/service is strictly prohibited under
Part I of LICENSE. Part I controls absolutely over Part II.
-->

<template>
  <teleport to="body">
    <transition name="iv">
      <div v-if="open && current" class="iv" @click.self="close">
        <header class="iv-top">
          <div class="iv-title">
            <b :title="current.name">{{ current.name }}</b>
            <span class="iv-idx">{{ index + 1 }} / {{ items.length }}</span>
          </div>
          <div class="iv-grow"></div>
          <button class="iv-btn" type="button" title="缩小" @click="zoom(-0.5)"><ZoomOut :size="17" :stroke-width="2.2" /></button>
          <span class="iv-scale">{{ Math.round(scale * 100) }}%</span>
          <button class="iv-btn" type="button" title="放大" @click="zoom(0.5)"><ZoomIn :size="17" :stroke-width="2.2" /></button>
          <span class="iv-sep"></span>
          <button class="iv-btn" type="button" title="向左旋转（R）" @click="rotate(-90)"><RotateCcw :size="17" :stroke-width="2.2" /></button>
          <button class="iv-btn" type="button" title="向右旋转（Shift+R）" @click="rotate(90)"><RotateCw :size="17" :stroke-width="2.2" /></button>
          <span class="iv-sep"></span>
          <button class="iv-btn" type="button" title="复制直链" @click="emit('copy-link', current)"><Link2 :size="17" :stroke-width="2.2" /></button>
          <button class="iv-btn" type="button" title="分享页面" @click="emit('share', current)"><Share2 :size="17" :stroke-width="2.2" /></button>
          <a class="iv-btn" :href="current.view" target="_blank" rel="noopener" title="查看原图（新窗口）"><ExternalLink :size="17" :stroke-width="2.2" /></a>
          <a class="iv-btn" :href="current.view" :download="current.name" title="下载原图"><Download :size="17" :stroke-width="2.2" /></a>
          <button class="iv-btn" type="button" title="关闭（Esc）" @click="close"><X :size="18" :stroke-width="2.4" /></button>
        </header>

        <div
          class="iv-stage"
          :class="{ grabbed: dragging, zoomed: scale > 1 }"
          @wheel.prevent="onWheel"
          @dblclick.prevent="toggleZoom"
          @mousedown.prevent="startDrag"
        >
          <img
            :key="current.path"
            class="iv-img"
            :class="{ ready: loaded, quarter: isQuarter }"
            :src="displaySrc"
            :style="imgStyle"
            draggable="false"
            alt=""
            @load="onLoad"
            @error="onError"
          />
          <div v-if="!loaded" class="iv-loading"><span class="iv-spin"></span></div>
          <button v-if="index > 0" class="iv-nav prev" type="button" title="上一张（←）" @click.stop="go(-1)">
            <ChevronLeft :size="24" :stroke-width="2.4" />
          </button>
          <button v-if="index < items.length - 1" class="iv-nav next" type="button" title="下一张（→）" @click.stop="go(1)">
            <ChevronRight :size="24" :stroke-width="2.4" />
          </button>
        </div>

        <footer class="iv-foot">
          <span>{{ fmtSize(current.size) }}</span>
          <span v-if="natural && fullSrc">{{ natural }}</span>
          <span v-if="scale > 1">拖动可平移</span>
          <div class="iv-grow"></div>
          <span class="iv-hint">滚轮缩放 · 双击放大 · ← → 切换 · Esc 关闭</span>
        </footer>
      </div>
    </transition>
  </teleport>
</template>

<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { ChevronLeft, ChevronRight, Download, ExternalLink, Link2, RotateCcw, RotateCw, Share2, X, ZoomIn, ZoomOut } from 'lucide-vue-next'

const props = defineProps({
  open: { type: Boolean, default: false },
  items: { type: Array, default: () => [] },
  index: { type: Number, default: 0 }
})
const emit = defineEmits(['close', 'update:index', 'copy-link', 'share'])

const current = computed(() => props.items[props.index] || null)
const displaySrc = ref('')
const loaded = ref(false)
const fullSrc = ref('')
const natural = ref('')
const scale = ref(1)
const rotation = ref(0)
const tx = ref(0)
const ty = ref(0)
const dragging = ref(false)

let dragStart = null

function withW(url, w) {
  if (!url) return url
  return url + (url.includes('?') ? '&' : '?') + 'w=' + w
}

function fmtSize(n) {
  const b = Number(n) || 0
  if (!b) return ''
  if (b < 1024) return b + ' B'
  if (b < 1048576) return (b / 1024).toFixed(1) + ' KB'
  if (b < 1073741824) return (b / 1048576).toFixed(2) + ' MB'
  return (b / 1073741824).toFixed(2) + ' GB'
}

const isQuarter = computed(() => rotation.value % 180 !== 0)
const imgStyle = computed(() => ({
  transform: 'translate(' + tx.value + 'px,' + ty.value + 'px) rotate(' + rotation.value + 'deg) scale(' + scale.value + ')'
}))

function reset() {
  scale.value = 1
  rotation.value = 0
  tx.value = 0
  ty.value = 0
  dragging.value = false
  loaded.value = false
  natural.value = ''
  fullSrc.value = ''
  const it = current.value
  /* 先用列表里已经缓存过的 560px 图，立刻有画面 */
  displaySrc.value = it ? withW(it.view, 560) : ''
}

/* 逐级升清：560（列表已缓存，秒出）→ 1200 → 1600，到哪级用哪级，只升不降 */
function preloadFull() {
  const it = current.value
  if (!it) return
  ;[1200, 1600].forEach((w) => {
    const img = new Image()
    img.onload = () => {
      if (!current.value || current.value.path !== it.path) return
      const m = displaySrc.value.match(/[?&]w=(\d+)/)
      const curW = m ? Number(m[1]) : 0
      if (curW >= w) return
      fullSrc.value = withW(it.view, w)
    }
    img.src = withW(it.view, w)
  })
}

watch(() => [props.index, props.open], () => {
  if (!props.open) return
  reset()
  preloadFull()
}, { immediate: true })

watch(fullSrc, (v) => { if (v) displaySrc.value = v })

function onLoad(e) {
  loaded.value = true
  const el = e.target
  if (el && el.naturalWidth) natural.value = el.naturalWidth + ' × ' + el.naturalHeight
}

function onError() {
  loaded.value = true
}

function zoom(delta) {
  const next = Math.min(6, Math.max(1, Math.round((scale.value + delta) * 100) / 100))
  scale.value = next
  if (next === 1) { tx.value = 0; ty.value = 0 }
}

function rotate(deg) {
  rotation.value = ((rotation.value + deg) % 360 + 360) % 360
  tx.value = 0
  ty.value = 0
}

function onWheel(e) {
  const step = e.deltaY > 0 ? -0.25 : 0.25
  zoom(step)
}

function toggleZoom(e) {
  if (scale.value > 1) {
    zoom(-10)
    return
  }
  scale.value = 2.4
  const rect = e.currentTarget.getBoundingClientRect()
  const cx = e.clientX - rect.left - rect.width / 2
  const cy = e.clientY - rect.top - rect.height / 2
  tx.value = -cx * 1.4
  ty.value = -cy * 1.4
}

function startDrag(e) {
  if (scale.value <= 1) return
  dragging.value = true
  dragStart = { x: e.clientX, y: e.clientY, tx: tx.value, ty: ty.value }
  window.addEventListener('mousemove', onDrag)
  window.addEventListener('mouseup', endDrag)
}

function onDrag(e) {
  if (!dragStart) return
  tx.value = dragStart.tx + (e.clientX - dragStart.x)
  ty.value = dragStart.ty + (e.clientY - dragStart.y)
}

function endDrag() {
  dragging.value = false
  dragStart = null
  window.removeEventListener('mousemove', onDrag)
  window.removeEventListener('mouseup', endDrag)
}

function go(step) {
  const next = props.index + step
  if (next < 0 || next >= props.items.length) return
  emit('update:index', next)
}

function close() {
  emit('close')
}

function onKey(e) {
  if (!props.open) return
  if (e.key === 'Escape') { e.preventDefault(); close() }
  else if (e.key === 'ArrowLeft') { e.preventDefault(); go(-1) }
  else if (e.key === 'ArrowRight') { e.preventDefault(); go(1) }
  else if (e.key === '+' || e.key === '=') { e.preventDefault(); zoom(0.5) }
  else if (e.key === '-' || e.key === '_') { e.preventDefault(); zoom(-0.5) }
  else if (e.key === '0') { e.preventDefault(); zoom(-10); rotation.value = 0; tx.value = 0; ty.value = 0 }
  else if (e.key === 'r' || e.key === 'R') { e.preventDefault(); rotate(e.shiftKey ? -90 : 90) }
}

watch(() => props.open, (v) => {
  if (v) {
    window.addEventListener('keydown', onKey)
    document.body.style.overflow = 'hidden'
  } else {
    window.removeEventListener('keydown', onKey)
    document.body.style.overflow = ''
    endDrag()
  }
}, { immediate: true })

onBeforeUnmount(() => {
  window.removeEventListener('keydown', onKey)
  endDrag()
  document.body.style.overflow = ''
})
</script>

<style scoped>
.iv {
  position: fixed;
  inset: 0;
  z-index: 320;
  display: grid;
  grid-template-rows: auto 1fr auto;
  background: rgba(14, 16, 19, .9);
  backdrop-filter: blur(18px) saturate(1.1);
  color: #f4f6f8;
  user-select: none;
}
.iv-grow { flex: 1; }

.iv-top {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 10px 14px;
  border-bottom: 1px solid rgba(255, 255, 255, .08);
}
.iv-title { display: flex; align-items: baseline; gap: 10px; min-width: 0; }
.iv-title b { font-size: 13.5px; font-weight: 600; max-width: 46vw; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.iv-idx { font-size: 11.5px; opacity: .55; font-variant-numeric: tabular-nums; }
.iv-scale { font-size: 11.5px; opacity: .7; min-width: 42px; text-align: center; font-variant-numeric: tabular-nums; }
.iv-sep { width: 1px; height: 18px; background: rgba(255, 255, 255, .14); margin: 0 4px; }

.iv-btn {
  display: grid;
  place-items: center;
  width: 32px;
  height: 32px;
  border: 0;
  border-radius: 10px;
  background: transparent;
  color: rgba(255, 255, 255, .78);
  cursor: pointer;
  transition: background-color .18s, color .18s, transform .18s;
  text-decoration: none;
}
.iv-btn:hover { background: rgba(255, 255, 255, .12); color: #fff; }
.iv-btn:active { transform: scale(.94); }

.iv-stage {
  position: relative;
  display: grid;
  place-items: center;
  overflow: hidden;
  min-height: 0;
}
.iv-stage.zoomed { cursor: grab; }
.iv-stage.grabbed { cursor: grabbing; }

.iv-stage { --ivw: calc(100vw - 96px); --ivh: calc(100vh - 118px); }
.iv-img {
  max-width: var(--ivw);
  max-height: var(--ivh);
  object-fit: contain;
  opacity: 0;
  transform-origin: center center;
  transition: opacity .28s var(--ease), transform .22s var(--ease);
  will-change: transform;
}
.iv-img.ready { opacity: 1; }
.iv-img.quarter { max-width: var(--ivh); max-height: var(--ivw); }

.iv-loading { position: absolute; display: grid; place-items: center; }
.iv-spin {
  width: 28px;
  height: 28px;
  border-radius: 50%;
  border: 2.5px solid rgba(255, 255, 255, .22);
  border-top-color: #fff;
  animation: ivspin .8s linear infinite;
}
@keyframes ivspin { to { transform: rotate(360deg); } }

.iv-nav {
  position: absolute;
  top: 50%;
  translate: 0 -50%;
  display: grid;
  place-items: center;
  width: 46px;
  height: 46px;
  border: 1px solid rgba(255, 255, 255, .14);
  border-radius: 50%;
  background: rgba(20, 22, 26, .6);
  backdrop-filter: blur(8px);
  color: #fff;
  cursor: pointer;
  opacity: .5;
  transition: opacity .2s, transform .2s, background-color .2s;
}
.iv-nav:hover { opacity: 1; background: rgba(255, 255, 255, .16); }
.iv-nav.prev { left: 18px; }
.iv-nav.next { right: 18px; }
.iv-nav:active { transform: translateY(0) scale(.94); }

.iv-foot {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 9px 16px 14px;
  font-size: 12px;
  opacity: .7;
  border-top: 1px solid rgba(255, 255, 255, .06);
}
.iv-hint { opacity: .75; }

.iv-enter-active, .iv-leave-active { transition: opacity .22s var(--ease); }
.iv-enter-active .iv-img, .iv-leave-active .iv-img { transition: transform .26s var(--ease), opacity .22s var(--ease); }
.iv-enter-from, .iv-leave-to { opacity: 0; }
.iv-enter-from .iv-img { transform: scale(.94); }
</style>