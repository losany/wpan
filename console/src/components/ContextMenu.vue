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
    <div v-if="open" class="ctx-mask" @mousedown.self="emit('close')" @contextmenu.prevent="emit('close')">
      <div ref="menuEl" class="ctx-menu" :style="{ left: pos.x + 'px', top: pos.y + 'px' }" @mousedown.stop>
        <button
          v-for="it in items"
          :key="it.id"
          class="ctx-item"
          :class="{ danger: it.danger, disabled: it.disabled }"
          type="button"
          :disabled="it.disabled"
          @click="pick(it)"
        >
          <component :is="it.icon" v-if="it.icon" :size="15" :stroke-width="2.1" />
          <span>{{ it.label }}</span>
          <kbd v-if="it.hint">{{ it.hint }}</kbd>
        </button>
      </div>
    </div>
  </teleport>
</template>

<script setup>
import { computed, nextTick, ref, watch } from 'vue'

const props = defineProps({
  open: { type: Boolean, default: false },
  x: { type: Number, default: 0 },
  y: { type: Number, default: 0 },
  items: { type: Array, default: () => [] }
})
const emit = defineEmits(['pick', 'close'])

const menuEl = ref(null)
const size = ref({ w: 210, h: 0 })

const pos = computed(() => {
  const vw = window.innerWidth
  const vh = window.innerHeight
  const w = size.value.w || 210
  const h = size.value.h || props.items.length * 34 + 14
  let x = props.x
  let y = props.y
  if (x + w > vw - 8) x = Math.max(8, vw - w - 8)
  if (y + h > vh - 8) y = Math.max(8, vh - h - 8)
  return { x, y }
})

watch(() => props.open, async (v) => {
  if (!v) return
  await nextTick()
  const el = menuEl.value
  if (el) size.value = { w: el.offsetWidth, h: el.offsetHeight }
})

function pick(it) {
  if (it.disabled) return
  emit('pick', it.id)
}
</script>

<style scoped>
.ctx-mask { position: fixed; inset: 0; z-index: 400; }
.ctx-menu {
  position: fixed;
  min-width: 190px;
  padding: 6px;
  border-radius: 13px;
  background: var(--cb-float);
  box-shadow: 0 18px 44px rgba(12, 18, 22, .18), inset 0 0 0 1px var(--cb-rim);
  display: grid;
  gap: 1px;
  animation: ctx-in .14s var(--ease) both;
}
@keyframes ctx-in { from { opacity: 0; transform: translateY(-4px) scale(.98); } to { opacity: 1; transform: none; } }
.ctx-item {
  display: flex;
  align-items: center;
  gap: 9px;
  width: 100%;
  padding: 7px 9px;
  border: 0;
  border-radius: 8px;
  background: transparent;
  color: var(--cb-text);
  font-size: 12.5px;
  text-align: left;
  cursor: pointer;
  transition: background-color .12s;
}
.ctx-item span { flex: 1; }
.ctx-item kbd {
  font-family: ui-monospace, Consolas, monospace;
  font-size: 10px;
  opacity: .45;
  background: none;
  padding: 0;
}
.ctx-item:hover { background: var(--cb-well); }
.ctx-item.danger { color: #c53030; }
.ctx-item.danger:hover { background: color-mix(in srgb, #c53030 10%, transparent); }
.ctx-item.disabled { opacity: .38; cursor: default; }
.ctx-item.disabled:hover { background: transparent; }
</style>