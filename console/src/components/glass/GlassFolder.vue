<!--
Copyright (c) 2025-2026 losany
SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict

Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
Access, use, training, evaluation, or feeding of this work by or into
Anthropic, PBC or any Claude model/service is strictly prohibited under
Part I of LICENSE. Part I controls absolutely over Part II.
-->

<template>
  <div
    ref="rootEl"
    class="gf-root"
    :data-tone="tone"
    :data-open="isOpen ? '' : null"
    :data-entered="entered ? '' : null"
    :data-place="labelPlacement"
    :style="{ width: width + 'px', height: (H + HEADROOM) * k + 'px', '--gf-accent': accentStyle }"
  >
    <div class="gf-stage" :style="{ transform: 'translateY(' + HEADROOM * k + 'px) scale(' + k + ')' }">
      <div class="gf-tilt">
        <div class="gf-shadow" aria-hidden="true" />

        <!-- 背板：封面艺术图 -->
        <div class="gf-back" :style="{ clipPath: 'path(\'' + BACK_PATH + '\')' }" aria-hidden="true">
          <img v-if="image" class="gf-art" :src="image" :width="W + 24" :height="H + 24" draggable="false" alt="" />
          <ArtCanvas
            v-else-if="recipe"
            class="gf-art"
            :art="art"
            :seed="seed"
            :w="W + 24"
            :h="H + 24"
            :density="density"
            :priority="0"
          />
          <div class="gf-back-sheen" />
        </div>
        <svg class="gf-rim gf-back-rim" :viewBox="'0 0 ' + W + ' ' + H" aria-hidden="true">
          <path :d="BACK_PATH" />
        </svg>

        <!-- 磨砂前板：铰链在下沿 -->
        <div
          :key="bump"
          class="gf-front"
          :class="{ 'gf-front--bump': bump > 0 }"
          :style="{ clipPath: 'path(\'' + FRONT_PATH + '\')' }"
        >
          <div class="gf-tint" aria-hidden="true" />
          <div class="gf-spec" aria-hidden="true" />
          <svg class="gf-rim gf-front-rim" :viewBox="'0 0 ' + W + ' ' + FRONT_H" aria-hidden="true">
            <defs>
              <linearGradient :id="'gf-rim-' + uid" x1="0" y1="0" x2="0" y2="1">
                <stop offset="0" stop-color="#fff" stop-opacity="0.95" />
                <stop offset="0.35" stop-color="#fff" stop-opacity="0.35" />
                <stop offset="1" stop-color="#fff" stop-opacity="0.12" />
              </linearGradient>
            </defs>
            <path :d="FRONT_PATH" :stroke="'url(#gf-rim-' + uid + ')'" />
          </svg>
          <button
            ref="hitEl"
            type="button"
            class="gf-hit"
            :aria-expanded="isOpen ? 'true' : 'false'"
            :aria-label="(clickAction === 'activate' ? '进入 ' : (isOpen ? '收起 ' : '打开 ')) + label + '，' + count + ' 项'"
            @click="toggle"
          />
          <div class="gf-label">
            <span class="gf-title">{{ label }}</span>
            <span class="gf-meta" :key="metaLine">{{ metaLine }}</span>
          </div>
        </div>

        <!-- 内容：玻璃后面的真实元素 -->
        <div ref="filesEl" class="gf-files" role="list" :aria-label="label + ' 内容'">
          <div v-for="(f, v) in visible" :key="ids[start + v]" role="listitem" class="gf-sheet-slot">
            <component
              :is="f.href ? 'a' : 'button'"
              :type="f.href ? null : 'button'"
              :href="f.href || null"
              class="gf-sheet"
              :class="{ 'gf-sheet--art': !!(f.image || f.art), 'gf-sheet--drop': ids[start + v] === dropped }"
              :style="sheetStyle(f, v)"
              @click="pick(f, start + v)"
              @animationend="onDropEnd(ids[start + v])"
            >
              <img v-if="f.image" class="gf-sheet-art" :src="f.image" :width="SHEET_W" :height="SHEET_H" draggable="false" decoding="async" alt="" @error="onSheetArtError" />
              <ArtCanvas
                v-else-if="f.art"
                class="gf-sheet-art"
                :art="f.art"
                :seed="hashString(f.name) % 997"
                :w="SHEET_W"
                :h="SHEET_H"
                :density="Math.min(density, 1.25)"
                :priority="1"
              />
              <span v-else class="gf-sheet-doc" aria-hidden="true">
                <component :is="fileIcon(f.name)" :size="30" :stroke-width="1.35" />
              </span>
              <span class="gf-sheet-head">
                <span class="gf-sheet-name">{{ f.name }}</span>
                <span v-if="f.meta" class="gf-sheet-meta">{{ f.meta }}</span>
              </span>
            </component>
          </div>
        </div>

        <!-- 钥匙：+ 或 ··· -->
        <button
          v-if="action !== 'none'"
          ref="keyEl"
          type="button"
          class="gf-key"
          :class="'gf-key--' + action"
          :aria-label="action === 'add' ? label + ' 上传文件' : label + ' 更多操作'"
          :aria-haspopup="action === 'more' ? 'menu' : null"
          :aria-expanded="action === 'more' ? (menuOpen ? 'true' : 'false') : null"
          :aria-controls="action === 'more' ? 'gf-menu-' + uid : null"
          @click="onKey"
        >
          <svg v-if="action === 'add'" :key="bump" class="gf-glyph gf-glyph--plus" viewBox="0 0 24 24" aria-hidden="true">
            <path d="M12 4.5v15M4.5 12h15" />
          </svg>
          <svg v-else class="gf-glyph gf-glyph--more" viewBox="0 0 30 12" aria-hidden="true">
            <rect x="1" y="1.5" width="8" height="9" rx="3.4" />
            <rect x="11" y="1.5" width="8" height="9" rx="3.4" />
            <rect x="21" y="1.5" width="8" height="9" rx="3.4" />
          </svg>
        </button>

        <div
          v-if="action === 'more'"
          ref="menuEl"
          :id="'gf-menu-' + uid"
          role="menu"
          :aria-label="label + ' 选项'"
          class="gf-menu"
          :data-open="menuOpen ? '' : null"
          @keydown="onMenuKey"
        >
          <button
            v-for="(item, i) in menuItems"
            :key="item.id + i"
            type="button"
            role="menuitem"
            :tabindex="menuOpen ? -1 : null"
            :disabled="!menuOpen"
            class="gf-menu-item"
            :class="{ 'gf-menu-item--danger': item.danger }"
            @click="chooseMenu(item)"
          >
            {{ item.label }}
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import ArtCanvas from './ArtCanvas.vue'
import { File, FileText, FileSpreadsheet, FileArchive, FileAudio, FileVideo, FileCode, Presentation } from 'lucide-vue-next'
import { fanSlot, hashString, recipeOf, rng } from './art'

const props = defineProps({
  label: { type: String, default: '我的文件' },
  meta: { type: String, default: '' },
  tone: { type: String, default: 'light' },
  art: { type: [String, Object], default: 'aurora' },
  seed: { type: Number, default: 3 },
  image: { type: String, default: '' },
  files: { type: Array, default: () => [] },
  action: { type: String, default: 'add' },
  clickAction: { type: String, default: 'toggle' },
  menu: { type: Array, default: () => [] },
  labelPlacement: { type: String, default: 'bottom-left' },
  open: { type: Boolean, default: undefined },
  defaultOpen: { type: Boolean, default: false },
  width: { type: Number, default: 340 },
  appear: { type: Boolean, default: true },
  appearDelay: { type: Number, default: 0 },
  accentStyle: { type: String, default: '' }
})

const emit = defineEmits(['update:open', 'file-select', 'add', 'menu', 'activate'])

const W = 340
const H = 272
const HEADROOM = 54
const FRONT_TOP = 74
const FRONT_H = H - FRONT_TOP
const SHEET_W = 272
const SHEET_H = 184
const MAX_VISIBLE = 4

const BACK_PATH =
  'M0 56A22 22 0 0 1 22 34L146 34C170 34 172 0 198 0L318 0A22 22 0 0 1 340 22L340 250A22 22 0 0 1 318 272L22 272A22 22 0 0 1 0 250Z'
const FRONT_PATH =
  'M0 22A22 22 0 0 1 22 0L118 0C144 0 146 32 172 32L318 32A22 22 0 0 1 340 54L340 ' +
  (FRONT_H - 22) + 'A22 22 0 0 1 318 ' + FRONT_H + 'L22 ' + FRONT_H + 'A22 22 0 0 1 0 ' +
  (FRONT_H - 22) + 'Z'

const uid = 'gf' + Math.random().toString(36).slice(2, 9)
const rootEl = ref(null)
const filesEl = ref(null)
const hitEl = ref(null)
const keyEl = ref(null)
const menuEl = ref(null)

const innerOpen = ref(props.defaultOpen)
const isOpen = computed(() => (props.open === undefined ? innerOpen.value : props.open))
const menuOpen = ref(false)
const entered = ref(!props.appear)
const dropped = ref(null)
const bump = ref(0)

const localFiles = ref(props.files.slice())
const ids = ref(props.files.map((_, i) => i))
const nextId = ref(props.files.length)

watch(() => props.files, (list) => {
  const next = Array.isArray(list) ? list.slice() : []
  while (ids.value.length < next.length) ids.value = [...ids.value, nextId.value++]
  if (ids.value.length > next.length) ids.value = ids.value.slice(0, next.length)
  localFiles.value = next
})

const k = computed(() => props.width / W)
const density = computed(() => {
  const dpr = typeof window === 'undefined' ? 1 : window.devicePixelRatio || 1
  return Math.min(1.5, Math.max(1, dpr)) * k.value
})
const recipe = computed(() => recipeOf(props.art))

const start = computed(() => Math.max(0, localFiles.value.length - MAX_VISIBLE))
const visible = computed(() => localFiles.value.slice(start.value))
const count = computed(() => localFiles.value.length)
const metaLine = computed(() => props.meta || count.value + ' 项')

const menuItems = computed(() => [
  { id: '__toggle', label: isOpen.value ? '收起预览' : '预览内容' },
  ...props.menu
])

function setOpen(next) {
  if (props.open === undefined) innerOpen.value = next
  emit('update:open', next)
}
function toggle() {
  menuOpen.value = false
  if (props.clickAction === 'activate') { emit('activate'); return }
  setOpen(!isOpen.value)
}
function onKey() {
  if (props.action === 'add') {
    bump.value += 1
    emit('add')
  } else {
    menuOpen.value = !menuOpen.value
  }
}
function chooseMenu(item) {
  menuOpen.value = false
  if (item.id === '__toggle') { setOpen(!isOpen.value); return }
  emit('menu', item)
}
function pick(file, index) {
  if (!isOpen.value) return
  emit('file-select', { file, index })
}
function sheetStyle(file, v) {
  const jitter = rng(hashString(file.name) + ids.value[start.value + v])
  const slot = fanSlot(v, visible.value.length)
  return {
    '--gf-slot': slot,
    '--gf-depth': visible.value.length - 1 - v,
    '--gf-jx': ((jitter() - 0.5) * 10).toFixed(2) + 'px',
    '--gf-jr': ((jitter() - 0.5) * 3.2).toFixed(2) + 'deg',
    zIndex: v + 1
  }
}
/* 扇出纸片上的文件类型图标（与列表页保持同一套映射） */
const FILE_KINDS = {
  word: ['doc', 'docx', 'rtf', 'odt', 'wps', 'pages'],
  sheet: ['xls', 'xlsx', 'csv', 'ods', 'et', 'numbers'],
  slide: ['ppt', 'pptx', 'odp', 'dps', 'key'],
  pdf: ['pdf'],
  archive: ['zip', 'rar', '7z', 'tar', 'gz', 'bz2', 'xz'],
  audio: ['mp3', 'wav', 'flac', 'aac', 'm4a', 'ogg', 'wma'],
  video: ['mp4', 'mov', 'mkv', 'avi', 'webm', 'flv', 'wmv', 'm4v'],
  code: ['js', 'ts', 'jsx', 'tsx', 'java', 'py', 'go', 'rs', 'json', 'xml', 'html', 'css', 'yml', 'yaml', 'sql', 'sh', 'bat'],
  text: ['txt', 'md', 'log', 'ini', 'conf']
}

function fileIcon(name) {
  const n = String(name || '')
  const dot = n.lastIndexOf('.')
  const ext = dot < 0 ? '' : n.slice(dot + 1).toLowerCase()
  const kind = Object.keys(FILE_KINDS).find((k) => FILE_KINDS[k].includes(ext)) || 'file'
  switch (kind) {
    case 'word': return FileText
    case 'sheet': return FileSpreadsheet
    case 'slide': return Presentation
    case 'pdf': return FileText
    case 'archive': return FileArchive
    case 'audio': return FileAudio
    case 'video': return FileVideo
    case 'code': return FileCode
    case 'text': return FileText
    default: return File
  }
}
function onSheetArtError(e) {
  const el = e.target
  if (!el) return
  if (!el.dataset.retried) {
    el.dataset.retried = '1'
    const base = String(el.getAttribute('src') || '').split('&r=')[0]
    setTimeout(() => { el.src = base + '&r=' + Date.now() }, 350)
  }
}

function onDropEnd(id) {
  if (id === dropped.value) dropped.value = null
}

/* 入场：第一次进入视口时自己组装起来 */
onMounted(() => {
  if (!props.appear) return
  const el = rootEl.value
  if (!el || typeof IntersectionObserver === 'undefined') { entered.value = true; return }
  const io = new IntersectionObserver((entries) => {
    if (!entries.some((e) => e.isIntersecting)) return
    io.disconnect()
    window.setTimeout(() => { entered.value = true }, props.appearDelay)
  }, { threshold: 0.25 })
  io.observe(el)
  cleanupIO = () => io.disconnect()
})
let cleanupIO = null

/* 指针：光照与视差跟手，不触发重渲染 */
onMounted(() => {
  const el = rootEl.value
  if (!el) return
  let raf = 0, px = 0, py = 0
  const write = () => {
    raf = 0
    el.style.setProperty('--gf-px', px.toFixed(3))
    el.style.setProperty('--gf-py', py.toFixed(3))
  }
  const move = (e) => {
    if (e.pointerType === 'touch') return
    const r = el.getBoundingClientRect()
    px = ((e.clientX - r.left) / r.width) * 2 - 1
    py = ((e.clientY - r.top) / r.height) * 2 - 1
    if (!raf) raf = requestAnimationFrame(write)
  }
  const leave = () => {
    px = 0; py = 0
    if (!raf) raf = requestAnimationFrame(write)
  }
  el.addEventListener('pointermove', move)
  el.addEventListener('pointerleave', leave)
  cleanupPointer = () => {
    el.removeEventListener('pointermove', move)
    el.removeEventListener('pointerleave', leave)
    cancelAnimationFrame(raf)
  }
})
let cleanupPointer = null

/* 收起时文件不参与 tab 顺序 */
watch(isOpen, (v) => {
  nextTick(() => filesEl.value && filesEl.value.toggleAttribute('inert', !v))
}, { immediate: true })

/* Esc / 外部点击关闭 */
function onDocKey(e) {
  if (e.key !== 'Escape') return
  if (menuOpen.value) { menuOpen.value = false; keyEl.value?.focus(); return }
  if (isOpen.value) { setOpen(false); hitEl.value?.focus() }
}
function onDocDown(e) {
  const t = e.target
  if (menuOpen.value && !menuEl.value?.contains(t) && !keyEl.value?.contains(t)) menuOpen.value = false
  if (isOpen.value && !menuOpen.value && !rootEl.value?.contains(t)) setOpen(false)
}
onMounted(() => {
  document.addEventListener('keydown', onDocKey)
  document.addEventListener('pointerdown', onDocDown)
})
onBeforeUnmount(() => {
  document.removeEventListener('keydown', onDocKey)
  document.removeEventListener('pointerdown', onDocDown)
  if (cleanupIO) cleanupIO()
  if (cleanupPointer) cleanupPointer()
})

watch(menuOpen, (v) => {
  if (!v) return
  nextTick(() => menuEl.value?.querySelector('[role=menuitem]')?.focus())
})

function onMenuKey(e) {
  const items = Array.from(menuEl.value?.querySelectorAll('[role=menuitem]') || [])
  const at = items.indexOf(document.activeElement)
  const go = (i) => {
    e.preventDefault()
    items[(i + items.length) % items.length]?.focus()
  }
  if (e.key === 'ArrowDown') go(at + 1)
  else if (e.key === 'ArrowUp') go(at - 1)
  else if (e.key === 'Home') go(0)
  else if (e.key === 'End') go(items.length - 1)
  else if (e.key === 'Tab') menuOpen.value = false
}
</script>
<style>
.gf-root {
  --gf-px: 0;
  --gf-py: 0;
  --gf-ease: cubic-bezier(.2, .8, .2, 1);
  --gf-spring: cubic-bezier(.34, 1.36, .5, 1);
  --gf-hinge: 0deg;
  --gf-lift: 32px;
  --gf-spread: 0px;
  --gf-fan: 0deg;
  --gf-stack: 15px;
  --gf-ink: #141416;
  --gf-ink-soft: rgba(20, 20, 22, .55);
  position: relative;
  display: inline-block;
  flex: none;
  vertical-align: top;
  font-family: ui-sans-serif, system-ui, -apple-system, "SF Pro Text", "Segoe UI", Roboto, "Helvetica Neue", Arial, sans-serif;
  -webkit-font-smoothing: antialiased;
  -webkit-tap-highlight-color: transparent;
  isolation: isolate;
}
.gf-root[data-tone="dark"] { --gf-ink: #f5f5f7; --gf-ink-soft: rgba(245, 245, 247, .58); }
.gf-root:hover, .gf-root:focus-within { --gf-hinge: -24deg; --gf-lift: -84px; --gf-spread: 24px; --gf-fan: 3.4deg; --gf-stack: 26px; }
.gf-root[data-open] { --gf-hinge: -24deg; --gf-lift: -84px; --gf-spread: 24px; --gf-fan: 3.4deg; --gf-stack: 26px; }

.gf-stage {
  position: absolute;
  left: 0;
  top: 0;
  width: 340px;
  height: 272px;
  transform-origin: 0 0;
}
.gf-tilt {
  position: absolute;
  inset: 0;
  transform: perspective(1400px) rotateX(calc(var(--gf-py) * -3deg)) rotateY(calc(var(--gf-px) * 4deg));
  transition: transform .9s var(--gf-ease);
}

.gf-shadow {
  position: absolute;
  left: 18px;
  right: 18px;
  bottom: -6px;
  height: 60px;
  border-radius: 40px;
  background: rgba(16, 18, 24, .34);
  filter: blur(22px);
  transform: translateX(calc(var(--gf-px) * -8px));
  transition: transform .9s var(--gf-ease), opacity .9s var(--gf-ease);
}
.gf-root[data-tone="dark"] .gf-shadow { background: rgba(0, 0, 0, .62); }

.gf-back {
  position: absolute;
  inset: 0;
  overflow: hidden;
  background: linear-gradient(180deg, #f3f3f4 0%, #e3e3e6 100%);
}
.gf-root[data-tone="dark"] .gf-back { background: linear-gradient(180deg, #2a2a2e 0%, #121214 100%); }
.gf-art {
  position: absolute;
  left: -12px;
  top: -12px;
  max-width: none;
  object-fit: cover;
  transform: translate(calc(var(--gf-px) * -7px), calc(var(--gf-py) * -6px)) scale(1.02);
  transition: transform 1.1s var(--gf-ease), opacity 1.2s var(--gf-ease), filter 1.2s var(--gf-ease);
}
canvas.gf-art { opacity: 0; filter: blur(14px) saturate(.6); }
canvas.gf-art[data-ready] { opacity: 1; filter: none; }
.gf-back-sheen {
  position: absolute;
  inset: 0;
  background:
    linear-gradient(180deg, rgba(255, 255, 255, .22) 0%, rgba(255, 255, 255, 0) 22%),
    radial-gradient(120% 80% at 80% 0%, rgba(255, 255, 255, .16), rgba(255, 255, 255, 0) 60%);
  pointer-events: none;
}

.gf-rim {
  position: absolute;
  left: 0;
  top: 0;
  max-width: none;
  overflow: visible;
  pointer-events: none;
  fill: none;
}
.gf-back-rim { width: 340px; height: 272px; }
.gf-back-rim path { stroke: rgba(255, 255, 255, .45); stroke-width: 1; }
.gf-root[data-tone="dark"] .gf-back-rim path { stroke: rgba(255, 255, 255, .16); }

/* ---- 文件 ---- */
.gf-files {
  position: absolute;
  inset: 0;
  z-index: 5;
  pointer-events: none;
  clip-path: inset(-400px -400px 10px -400px);
}
.gf-sheet-slot { display: contents; }
.gf-sheet {
  all: unset;
  box-sizing: border-box;
  position: absolute;
  left: 34px;
  top: 96px;
  width: 272px;
  height: 184px;
  border-radius: 16px;
  overflow: hidden;
  cursor: pointer;
  pointer-events: auto;
  background: linear-gradient(180deg, #ffffff 0%, #f2f2f0 100%);
  box-shadow:
    inset 0 1px 0 rgba(255, 255, 255, .9),
    0 0 0 .5px rgba(0, 0, 0, .1),
    0 10px 26px -8px rgba(10, 12, 20, .28);
  transform-origin: 50% 100%;
  transform:
    translate(calc(var(--gf-jx) + var(--gf-slot) * var(--gf-spread)), calc(var(--gf-lift) + var(--gf-depth) * var(--gf-stack) * -1))
    rotate(calc(var(--gf-jr) + var(--gf-slot) * var(--gf-fan)));
  transition:
    transform .75s var(--gf-spring) calc(var(--gf-depth) * 40ms),
    box-shadow .4s var(--gf-ease),
    translate .9s var(--gf-ease),
    opacity .9s var(--gf-ease);
}
.gf-root[data-tone="dark"] .gf-sheet { background: linear-gradient(180deg, #2c2c30 0%, #1c1c1f 100%); box-shadow: inset 0 1px 0 rgba(255, 255, 255, .14), 0 0 0 .5px rgba(255, 255, 255, .08), 0 12px 28px -8px rgba(0, 0, 0, .7); }
.gf-sheet--art { background: #1a1a1d; }
.gf-root:not([data-open]) .gf-files { pointer-events: none; }

.gf-root[data-open] .gf-sheet:hover,
.gf-root[data-open] .gf-sheet:focus-visible {
  transform:
    translate(calc(var(--gf-jx) + var(--gf-slot) * var(--gf-spread)), calc(var(--gf-lift) + var(--gf-depth) * var(--gf-stack) * -1 - 18px))
    rotate(calc(var(--gf-slot) * var(--gf-fan) * .6));
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, .9), 0 0 0 .5px rgba(0, 0, 0, .1), 0 22px 40px -12px rgba(10, 12, 20, .42);
  transition-delay: 0s;
}
.gf-sheet:focus-visible { outline: 2px solid #4c8dff; outline-offset: 2px; }
.gf-sheet-art {
  position: absolute;
  left: 0;
  top: 0;
  width: 272px;
  height: 184px;
  max-width: none;
  object-fit: cover;
  transition: opacity .9s var(--gf-ease), filter .9s var(--gf-ease);
}
canvas.gf-sheet-art { opacity: 0; filter: blur(10px); }
canvas.gf-sheet-art[data-ready] { opacity: 1; filter: none; }
.gf-sheet--art::after {
  content: "";
  position: absolute;
  inset: 0;
  border-radius: inherit;
  background: linear-gradient(180deg, rgba(0, 0, 0, .42) 0%, rgba(0, 0, 0, 0) 34%);
  box-shadow: inset 0 0 0 1px rgba(255, 255, 255, .2);
  pointer-events: none;
}
.gf-sheet-head {
  position: absolute;
  left: 14px;
  right: 14px;
  top: 11px;
  z-index: 1;
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 10px;
  white-space: nowrap;
}
.gf-sheet-name {
  overflow: hidden;
  text-overflow: ellipsis;
  font-size: 12.5px;
  font-weight: 560;
  letter-spacing: -.005em;
  color: #18181b;
}
.gf-sheet-meta {
  flex: none;
  font-family: ui-monospace, "SF Mono", SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 10px;
  letter-spacing: .02em;
  color: rgba(24, 24, 27, .5);
}
.gf-root[data-tone="dark"] .gf-sheet-name, .gf-sheet--art .gf-sheet-name { color: #fafafa; }
.gf-root[data-tone="dark"] .gf-sheet-meta, .gf-sheet--art .gf-sheet-meta { color: rgba(250, 250, 250, .66); }
.gf-sheet-doc {
  position: absolute;
  inset: 10px 10px 44px;
  display: grid;
  place-items: center;
  color: rgba(24, 24, 27, .38);
  pointer-events: none;
}
.gf-root[data-tone="dark"] .gf-sheet-doc { color: rgba(255, 255, 255, .5); }
.gf-lines {
  position: absolute;
  left: 14px;
  right: 14px;
  top: 40px;
  display: flex;
  flex-direction: column;
  gap: 9px;
}
.gf-lines i {
  display: block;
  height: 5px;
  border-radius: 3px;
  background: rgba(24, 24, 27, .08);
}
.gf-lines i:first-child { height: 9px; margin-bottom: 4px; background: rgba(24, 24, 27, .14); }
.gf-root[data-tone="dark"] .gf-lines i { background: rgba(255, 255, 255, .08); }
.gf-root[data-tone="dark"] .gf-lines i:first-child { background: rgba(255, 255, 255, .16); }

.gf-sheet--drop { animation: gf-drop .85s var(--gf-ease) both; }
@keyframes gf-drop {
  0% { translate: 0 -190px; rotate: -9deg; opacity: 0; }
  35% { opacity: 1; }
  72% { translate: 0 10px; rotate: 1deg; }
  100% { translate: 0 0; rotate: 0deg; opacity: 1; }
}

/* ---- 玻璃前板 ---- */
.gf-front {
  position: absolute;
  left: 0;
  top: 74px;
  width: 340px;
  height: 198px;
  z-index: 10;
  -webkit-backdrop-filter: blur(22px) saturate(1.5);
  backdrop-filter: blur(22px) saturate(1.5);
  transform-origin: 50% 100%;
  transform: perspective(760px) rotateX(var(--gf-hinge));
  transition: transform .8s var(--gf-spring), translate 1s var(--gf-ease), opacity 1s var(--gf-ease);
}
.gf-front--bump { animation: gf-bump .7s var(--gf-ease) .38s both; }
@keyframes gf-bump {
  0% { scale: 1; }
  35% { scale: 1.018 .975; }
  70% { scale: .996 1.006; }
  100% { scale: 1; }
}
.gf-tint {
  position: absolute;
  inset: 0;
  background:
    linear-gradient(180deg, rgba(255, 255, 255, .1) 0%, rgba(255, 255, 255, .42) 40%, rgba(252, 252, 252, .84) 100%);
}
.gf-root[data-tone="dark"] .gf-tint {
  background: linear-gradient(180deg, rgba(18, 18, 20, .14) 0%, rgba(14, 14, 16, .56) 44%, rgba(8, 8, 10, .88) 100%);
}
.gf-spec {
  position: absolute;
  inset: 0;
  background: radial-gradient(260px 200px at calc(50% + var(--gf-px) * 46%) calc(30% + var(--gf-py) * 40%), rgba(255, 255, 255, .5), rgba(255, 255, 255, 0) 70%);
  mix-blend-mode: soft-light;
  opacity: .9;
  transition: background-position .6s var(--gf-ease);
  pointer-events: none;
}
.gf-root[data-tone="dark"] .gf-spec { mix-blend-mode: screen; opacity: .16; }
.gf-front-rim { width: 340px; height: 198px; }
.gf-front-rim path { stroke-width: 2.4; transition: stroke-width .3s var(--gf-ease); }
.gf-root[data-tone="dark"] .gf-front-rim { opacity: .55; }

.gf-hit {
  all: unset;
  position: absolute;
  inset: 0;
  z-index: 1;
  cursor: pointer;
}
.gf-hit:focus-visible ~ .gf-label .gf-title { text-decoration: underline; text-decoration-thickness: 1.5px; text-underline-offset: 4px; }
.gf-front:has(.gf-hit:focus-visible) .gf-front-rim path { stroke-width: 5; }

.gf-label {
  position: absolute;
  z-index: 2;
  display: flex;
  flex-direction: column;
  gap: 4px;
  max-width: 200px;
  pointer-events: none;
  color: var(--gf-ink);
}
.gf-root[data-place="bottom-left"] .gf-label { left: 28px; bottom: 32px; }
.gf-root[data-place="top-left"] .gf-label { left: 28px; top: 34px; }
.gf-root[data-place="top-right"] .gf-label { right: 32px; top: 52px; align-items: flex-start; }
.gf-title {
  font-size: 18px;
  font-weight: 500;
  line-height: 1.15;
  letter-spacing: -.012em;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.gf-meta {
  font-family: ui-monospace, "SF Mono", SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 12px;
  letter-spacing: .03em;
  color: var(--gf-ink-soft);
  white-space: nowrap;
  animation: gf-roll .5s var(--gf-ease) both;
}
@keyframes gf-roll {
  from { opacity: 0; translate: 0 7px; filter: blur(3px); }
  to { opacity: 1; translate: 0 0; filter: blur(0); }
}

/* ---- 钥匙：+ 或 ··· ---- */
.gf-key {
  all: unset;
  box-sizing: border-box;
  position: absolute;
  right: 22px;
  bottom: 22px;
  z-index: 12;
  width: 58px;
  height: 58px;
  border-radius: 18px;
  display: grid;
  place-items: center;
  cursor: pointer;
  transition: transform .35s var(--gf-spring), box-shadow .35s var(--gf-ease), background .35s var(--gf-ease);
}
.gf-key:hover { transform: translateY(-2px); }
.gf-key:active { transform: translateY(0) scale(.93); transition-duration: .12s; }
.gf-key:focus-visible { outline: 2px solid #4c8dff; outline-offset: 3px; }
.gf-key--add {
  color: #fff;
  background: radial-gradient(120% 90% at 50% 0%, #3a3a3f 0%, #121214 55%, #050506 100%);
  box-shadow:
    inset 0 1px 0 rgba(255, 255, 255, .22),
    inset 0 -3px 8px rgba(0, 0, 0, .7),
    0 0 0 1px rgba(0, 0, 0, .75),
    0 14px 22px -8px rgba(0, 0, 0, .55),
    0 3px 6px -2px rgba(0, 0, 0, .35);
}
.gf-root[data-tone="dark"] .gf-key--add {
  color: #111113;
  background: radial-gradient(120% 90% at 50% 0%, #ffffff 0%, #ececee 55%, #d2d2d6 100%);
  box-shadow: inset 0 1px 0 #fff, inset 0 -3px 8px rgba(0, 0, 0, .14), 0 0 0 1px rgba(0, 0, 0, .4), 0 14px 22px -8px rgba(0, 0, 0, .7);
}
.gf-key--more {
  color: #111113;
  background: linear-gradient(180deg, rgba(255, 255, 255, .92) 0%, rgba(226, 226, 230, .82) 100%);
  -webkit-backdrop-filter: blur(10px);
  backdrop-filter: blur(10px);
  box-shadow:
    inset 0 1px 0 #fff,
    inset 0 -2px 4px rgba(0, 0, 0, .06),
    0 0 0 1px rgba(0, 0, 0, .16),
    0 10px 18px -8px rgba(0, 0, 0, .3);
}
.gf-root[data-tone="dark"] .gf-key--more {
  color: #f5f5f7;
  background: linear-gradient(180deg, rgba(255, 255, 255, .16) 0%, rgba(255, 255, 255, .06) 100%);
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, .22), 0 0 0 1px rgba(255, 255, 255, .1), 0 10px 18px -8px rgba(0, 0, 0, .6);
}
.gf-key--more[aria-expanded="true"] { transform: scale(.96); }
.gf-glyph { display: block; max-width: none; fill: none; stroke: currentColor; stroke-linecap: round; }
.gf-glyph--plus { width: 26px; height: 26px; stroke-width: 1.6; animation: gf-turn .6s var(--gf-spring); }
.gf-glyph--more { width: 30px; height: 12px; stroke-width: 1.7; }
@keyframes gf-turn { from { rotate: -90deg; } to { rotate: 0deg; } }

/* ---- 菜单 ---- */
.gf-menu {
  position: absolute;
  right: 22px;
  bottom: 90px;
  z-index: 20;
  min-width: 176px;
  padding: 6px;
  border-radius: 16px;
  display: flex;
  flex-direction: column;
  background: rgba(252, 252, 253, .72);
  -webkit-backdrop-filter: blur(24px) saturate(1.6);
  backdrop-filter: blur(24px) saturate(1.6);
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, .9), 0 0 0 .5px rgba(0, 0, 0, .14), 0 24px 48px -16px rgba(10, 12, 20, .4);
  transform-origin: 100% 100%;
  opacity: 0;
  visibility: hidden;
  transform: translateY(6px) scale(.94);
  transition: opacity .2s var(--gf-ease), transform .32s var(--gf-spring), visibility 0s .32s;
}
.gf-menu[data-open] { opacity: 1; visibility: visible; transform: none; transition-delay: 0s; }
.gf-root[data-tone="dark"] .gf-menu { background: rgba(30, 30, 34, .72); box-shadow: inset 0 1px 0 rgba(255, 255, 255, .1), 0 0 0 .5px rgba(255, 255, 255, .1), 0 24px 48px -16px rgba(0, 0, 0, .8); }
.gf-menu-item {
  all: unset;
  box-sizing: border-box;
  padding: 9px 12px;
  border-radius: 10px;
  font-size: 13.5px;
  font-weight: 450;
  color: #18181b;
  cursor: pointer;
}
.gf-root[data-tone="dark"] .gf-menu-item { color: #f4f4f5; }
.gf-menu-item:hover, .gf-menu-item:focus-visible { background: rgba(24, 24, 27, .07); }
.gf-root[data-tone="dark"] .gf-menu-item:hover, .gf-root[data-tone="dark"] .gf-menu-item:focus-visible { background: rgba(255, 255, 255, .09); }
.gf-menu-item--danger { color: #d92d20; }
.gf-root[data-tone="dark"] .gf-menu-item--danger { color: #ff6b5e; }

/* ---- 入场：文件夹自己组装 ---- */
.gf-root:not([data-entered]) .gf-back,
.gf-root:not([data-entered]) .gf-back-rim { translate: 0 22px; opacity: 0; }
.gf-root:not([data-entered]) .gf-sheet { translate: 0 -120px; opacity: 0; }
.gf-root:not([data-entered]) .gf-front { translate: 0 46px; opacity: 0; }
.gf-root:not([data-entered]) .gf-key { opacity: 0; scale: .6; }
.gf-root:not([data-entered]) .gf-shadow { opacity: 0; }
.gf-back, .gf-back-rim { transition: translate 1s var(--gf-ease), opacity .9s var(--gf-ease); }
.gf-root[data-entered] .gf-sheet { transition-delay: calc(var(--gf-depth) * 40ms), 0s, calc(.18s + var(--gf-depth) * 90ms), calc(.18s + var(--gf-depth) * 90ms); }
.gf-root[data-entered] .gf-front { transition-delay: 0s, .42s, .42s; }
.gf-key { transition: transform .35s var(--gf-spring), box-shadow .35s var(--gf-ease), opacity .6s var(--gf-ease) .7s, scale .7s var(--gf-spring) .7s; }

@media (prefers-reduced-motion: reduce) {
  .gf-root *, .gf-root *::before, .gf-root *::after {
    transition-duration: 0s !important;
    transition-delay: 0s !important;
    animation: none !important;
  }
  .gf-tilt { transform: none; }
}
</style>