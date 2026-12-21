<script setup lang="ts">
// 图表卡（通用组件占位，配合 utils/echarts.ts 的 useECharts 使用）
</script>

<template>
  <div class="chart-card">
    <slot />
  </div>
</template>

<style scoped>
.chart-card {
  background: #ffffff;
  border-radius: 4px;
  padding: 16px;
}
</style>
