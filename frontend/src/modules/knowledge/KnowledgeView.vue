<template>
  <WorkbenchLayout>
    <template #context>
      <div class="panel-pad">
        <h2>知识库</h2>
        <p>文档管理上下文。</p>
      </div>
    </template>
    <div class="panel-pad">
      <h1>Knowledge</h1>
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
