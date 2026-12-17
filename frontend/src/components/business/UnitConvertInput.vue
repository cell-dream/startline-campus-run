<script setup>
import { computed, ref, watch } from 'vue'
import { formatRaceTime, parseRaceTime } from '@/utils/format'

defineOptions({ name: 'UnitConvertInput' })

const props = defineProps({
  modelValue: { type: [Number, String], default: null },
  placeholder: { type: String, default: '输入秒（如 225.5）或 m\'ss"（如 3\'45"50）' }
})

const emit = defineEmits(['update:modelValue'])

const text = ref('')

function parseInput(value) {
  const raw = String(value ?? '').trim()
  if (!raw) {
    return null
  }
  if (/^\d+(\.\d+)?$/.test(raw)) {
    return Number(Number(raw).toFixed(2))
  }
  const parsed = parseRaceTime(raw)
  if (parsed === null) {
    return null
  }
  return Number(parsed.toFixed(2))
}

watch(
  () => props.modelValue,
  (value) => {
    if (value === null || value === undefined || value === '') {
      text.value = ''
      return
    }
    const current = parseInput(text.value)
    if (Number(value) !== current) {
      text.value = formatRaceTime(Number(value))
    }
  },
  { immediate: true }
)

function handleInput(value) {
  emit('update:modelValue', parseInput(value))
}

const hint = computed(() => {
  const seconds = parseInput(text.value)
  if (seconds === null) {
    return ''
  }
  return `= ${formatRaceTime(seconds)}（${seconds.toFixed(2)} 秒）`
})
</script>

<template>
  <div class="unit-convert-input">
    <el-input v-model="text" :placeholder="placeholder" clearable @input="handleInput" />
    <div v-if="hint" class="unit-convert-input__hint">{{ hint }}</div>
  </div>
</template>
