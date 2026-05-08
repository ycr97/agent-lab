<template>
  <WorkbenchLayout>
    <template #context>
      <div class="context">
        <h2>配置</h2>
        <p>只显示非敏感运行配置。</p>
      </div>
    </template>
    <section class="page">
      <h1>Settings</h1>
      <a-descriptions v-if="runtime.settings" bordered :column="2">
        <a-descriptions-item label="Chunk Size">{{ runtime.settings.chunkSize }}</a-descriptions-item>
        <a-descriptions-item label="Chunk Overlap">{{ runtime.settings.chunkOverlap }}</a-descriptions-item>
        <a-descriptions-item label="Top K">{{ runtime.settings.topK }}</a-descriptions-item>
        <a-descriptions-item label="History Window">{{ runtime.settings.historyWindow }}</a-descriptions-item>
        <a-descriptions-item label="Embedding Dimensions">{{ runtime.settings.embeddingDimensions }}</a-descriptions-item>
      </a-descriptions>
      <a-empty v-else description="配置未加载" />
    </section>
  </WorkbenchLayout>
</template>

<script setup lang="ts">
import { onMounted } from 'vue'
import WorkbenchLayout from '@/layouts/WorkbenchLayout.vue'
import { useRuntimeStore } from '@/shared/stores/runtime'

const runtime = useRuntimeStore()

onMounted(() => {
  void runtime.load()
})
</script>

<style scoped>
.context,
.page {
  padding: 22px;
}
</style>
