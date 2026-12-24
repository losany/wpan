<!--
Copyright (c) 2025-2026 losany
SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict

Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
Access, use, training, evaluation, or feeding of this work by or into
Anthropic, PBC or any Claude model/service is strictly prohibited under
Part I of LICENSE. Part I controls absolutely over Part II.
-->

<template>
  <canvas ref="el" aria-hidden="true" :class="className" :data-ready="ready ? '' : null" :style="css" />
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { paintArt, recipeOf } from './art'

const props = defineProps({
  art: { type: [String, Object], required: true },
  seed: { type: Number, default: 0 },
  w: { type: Number, required: true },
  h: { type: Number, required: true },
  density: { type: Number, default: 1 },
  priority: { type: Number, default: 0 },
  className: { type: String, default: '' }
})

const el = ref(null)
const ready = ref(false)
const css = computed(() => ({ width: props.w + 'px', height: props.h + 'px', maxWidth: 'none' }))
const key = computed(() => JSON.stringify(recipeOf(props.art)))
const pw = computed(() => Math.round(props.w * props.density))
const ph = computed(() => Math.round(props.h * props.density))

const live = { ok: true }

async function draw() {
  const recipe = recipeOf(props.art)
  if (!recipe) return
  ready.value = false
  const src = await paintArt(recipe, props.seed, pw.value, ph.value, props.priority)
  await nextTick()
  const c = el.value
  if (!live.ok || !c) return
  c.width = src.width
  c.height = src.height
  const ctx = c.getContext('2d')
  if (ctx) ctx.drawImage(src, 0, 0)
  ready.value = true
}

onMounted(() => { draw() })
onBeforeUnmount(() => { live.ok = false })
watch([key, () => props.seed, pw, ph, () => props.priority], draw)
</script>