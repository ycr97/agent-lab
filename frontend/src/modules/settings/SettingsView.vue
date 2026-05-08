<template>
  <WorkbenchLayout>
    <template #context>
      <div class="panel-pad">
        <h2>配置</h2>
        <p>只显示非敏感运行配置。</p>
      </div>
    </template>
    <div class="panel-pad">
      <h1>Settings</h1>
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
