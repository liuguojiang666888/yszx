<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { Connection } from '@element-plus/icons-vue'
import { useSettingStore } from '@/store/setting'

/** 视觉高度（px）；图片为方图，按高度等比渲染 */
withDefaults(defineProps<{ size?: number }>(), { size: 22 })

const settingStore = useSettingStore()

/** 加载失败的 URL（D4-23 ⑤：图片加载失败时回退内置标识） */
const failedUrl = ref<string | null>(null)

const logoUrl = computed(() => settingStore.settings?.logoUrl || null)
const showImage = computed(() => !!logoUrl.value && failedUrl.value !== logoUrl.value)

function onImgError() {
  failedUrl.value = logoUrl.value
}

// 更换 Logo（保存新配置）后重置失败状态，允许重试新图
watch(logoUrl, () => {
  failedUrl.value = null
})
</script>

<template>
  <img
    v-if="showImage"
    class="site-logo-img"
    :src="logoUrl as string"
    :style="{ height: size + 'px', width: size + 'px' }"
    alt="平台 Logo"
    @error="onImgError"
  />
  <el-icon v-else :size="size"><Connection /></el-icon>
</template>

<style scoped>
.site-logo-img {
  object-fit: contain;
  border-radius: 6px;
  display: block;
}
</style>
