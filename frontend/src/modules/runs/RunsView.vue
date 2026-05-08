<template>
  <WorkbenchLayout>
    <template #context>
      <div class="context">
        <h2>运行状态</h2>
        <p>健康检查和关键依赖状态。</p>
      </div>
    </template>
    <section class="page">
      <header>
        <h1>Runtime</h1>
        <a-button @click="runtime.load">刷新</a-button>
      </header>
      <a-card>
        <a-descriptions bordered :column="1">
          <a-descriptions-item label="Application">{{ runtime.status?.status ?? 'UNKNOWN' }}</a-descriptions-item>
        </a-descriptions>
      </a-card>
      <a-card title="Components">
        <a-list :bordered="false">
          <a-list-item v-for="(value, key) in runtime.status?.components ?? {}" :key="key">
            <a-list-item-meta :title="key" :description="value" />
          </a-list-item>
        </a-list>
      </a-card>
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

header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 18px;
}

.page {
  display: grid;
  gap: 16px;
}
</style>
