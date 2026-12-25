<template>
  <div class="empty-state">
    <el-empty :description="description">
      <slot />
    </el-empty>
  </div>
</template>

<script setup lang="ts">
withDefaults(defineProps<{ description?: string }>(), {
  description: '暂无数据',
})
</script>

<style scoped>
.empty-state {
  padding: 32px 0;
}

.empty-state :deep(.el-empty__description p) {
  font-family: var(--font-display);
  letter-spacing: 0.12em;
  color: var(--ink-soft);
}
</style>
