<!--
Copyright (c) 2025-2026 losany
SPDX-License-Identifier: LicenseRef-AGPLNC-3.0-Strict

Licensed under the AGPL-3.0 + NO CLAUDE Strict License (AGPLNC-3.0-Strict).
Access, use, training, evaluation, or feeding of this work by or into
Anthropic, PBC or any Claude model/service is strictly prohibited under
Part I of LICENSE. Part I controls absolutely over Part II.
-->

<template>
  <div class="cb-tabs" :class="variant" role="tablist">
    <button
      v-for="it in items"
      :key="it.id"
      type="button"
      role="tab"
      :aria-selected="it.id === modelValue"
      :class="{ on: it.id === modelValue }"
      @click="$emit('update:modelValue', it.id)"
    >
      <component v-if="it.icon" :is="it.icon" :size="15" :stroke-width="2.2" />
      <span>{{ it.label }}</span>
      <em v-if="it.count !== undefined && it.count !== null && it.count !== ''">{{ it.count }}</em>
    </button>
  </div>
</template>

<script setup>
defineProps({
  items: { type: Array, default: () => [] },
  modelValue: { type: [String, Number], default: '' },
  variant: { type: String, default: 'ink' }
})
defineEmits(['update:modelValue'])
</script>