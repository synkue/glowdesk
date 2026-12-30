<template>
  <div ref="el" :style="{ height, width: '100%' }"></div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import * as echarts from 'echarts'

const props = withDefaults(defineProps<{ option: any; height?: string | number }>(), { height: 280 })
const el = ref<HTMLElement>()
const height = computed(() => (typeof props.height === 'number' ? props.height + 'px' : props.height))
let chart: echarts.ECharts | null = null
let ro: ResizeObserver | null = null

function render() {
  if (!el.value) return
  if (!chart) chart = echarts.init(el.value)
  const opt = { color: ['#6d5efc', '#f26b9a', '#2dbfa0', '#f6a723', '#5aa9f8', '#9b8cff'], ...props.option }
  chart.setOption(opt, true)
}

onMounted(() => {
  render()
  ro = new ResizeObserver(() => chart?.resize())
  if (el.value) ro.observe(el.value)
})
watch(() => props.option, render, { deep: true })
onBeforeUnmount(() => {
  ro?.disconnect()
  chart?.dispose()
})
</script>
