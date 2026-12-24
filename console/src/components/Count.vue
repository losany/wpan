<!--
Copyright (c) 2025-2026 losany
SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict

Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
Access, use, training, evaluation, or feeding of this work by or into
Anthropic, PBC or any Claude model/service is strictly prohibited under
Part I of LICENSE. Part I controls absolutely over Part II.
-->

<template><span>{{ display }}</span></template>

<script setup>
import { ref, watch, onMounted, onBeforeUnmount } from 'vue'

const props = defineProps({
  value: { type: Number, default: 0 },
  format: { type: Function, default: (n) => String(Math.round(n)) },
  duration: { type: Number, default: 1200 },
  delay: { type: Number, default: 0 }
})

const display = ref(props.format(0))
let raf = null
let timer = null

function run(to) {
  cancelAnimationFrame(raf)
  clearTimeout(timer)
  const from = Number.isFinite(Number(prevValue)) ? prevValue : 0
  const start = performance.now()
  const dur = Math.max(1, props.duration)
  const tick = (now) => {
    const t = Math.min(1, (now - start) / dur)
    const e = 1 - Math.pow(1 - t, 3)
    const v = from + (to - from) * e
    display.value = props.format(v)
    if (t < 1) raf = requestAnimationFrame(tick)
    else display.value = props.format(to)
  }
  raf = requestAnimationFrame(tick)
}

let prevValue = 0
onMounted(() => {
  const reduce = window.matchMedia('(prefers-reduced-motion: reduce)').matches
  if (reduce) { display.value = props.format(props.value); prevValue = props.value; return }
  timer = setTimeout(() => run(props.value), props.delay)
  prevValue = 0
})
watch(() => props.value, (v) => {
  const from = prevValue
  prevValue = v
  const reduce = window.matchMedia('(prefers-reduced-motion: reduce)').matches
  if (reduce) { display.value = props.format(v); return }
  run(v)
  void from
})
onBeforeUnmount(() => { cancelAnimationFrame(raf); clearTimeout(timer) })
</script>