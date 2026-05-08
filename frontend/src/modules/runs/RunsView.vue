<template>
  <WorkbenchLayout>
    <template #context>
      <div class="panel-pad">
        <h2>运行状态</h2>
        <p>健康检查和关键依赖状态。</p>
      </div>
    </template>
    <div class="panel-pad">
      <h1>Runs</h1>
    </div>
  </WorkbenchLayout>
</template>

<script setup lang="ts">
import WorkbenchLayout from '@/layouts/WorkbenchLayout.vue'
</script>

<style scoped>
.panel-pad {
  padding: 20px;
}
</style>
