<template>
  <div ref="chartRef" class="lr-chart" :style="{ height }" />
</template>

<script setup>
import { onMounted, onBeforeUnmount, ref, watch } from 'vue'
import * as echarts from 'echarts/core'
import { LineChart, BarChart } from 'echarts/charts'
import { GridComponent, TooltipComponent, LegendComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'

/**
 * 折线 + 柱状组合图表组件（看板 30 日趋势等）。
 * - 按需引入 echarts/core + LineChart/BarChart + Grid/Tooltip/Legend + CanvasRenderer
 * - ResizeObserver 自适应容器尺寸；组件卸载时 dispose 释放实例
 * - option 变化时 setOption(option, true) 全量替换
 */
echarts.use([LineChart, BarChart, GridComponent, TooltipComponent, LegendComponent, CanvasRenderer])

const props = defineProps({
  /** ECharts option */
  option: { type: Object, default: () => ({}) },
  /** 容器高度（CSS 值） */
  height: { type: String, default: '320px' }
})

const chartRef = ref(null)
/** echarts 实例 */
let chart = null
/** 容器尺寸监听 */
let observer = null

/** 初始化图表实例并绑定自适应监听 */
function init() {
  if (!chartRef.value || chart) return
  chart = echarts.init(chartRef.value)
  if (props.option) chart.setOption(props.option, true)
  if (typeof ResizeObserver !== 'undefined') {
    observer = new ResizeObserver(() => {
      if (chart) chart.resize()
    })
    observer.observe(chartRef.value)
  }
}

/** 重新设置 option */
function render() {
  if (!chart) return
  chart.setOption(props.option || {}, true)
}

/** 销毁图表实例与监听 */
function dispose() {
  if (observer) {
    observer.disconnect()
    observer = null
  }
  if (chart) {
    chart.dispose()
    chart = null
  }
}

watch(
  () => props.option,
  () => render(),
  { deep: true }
)

onMounted(init)
onBeforeUnmount(dispose)

defineExpose({ chart: () => chart, resize: () => chart && chart.resize() })
</script>

<style scoped>
.lr-chart {
  width: 100%;
  min-height: 120px;
}
</style>
