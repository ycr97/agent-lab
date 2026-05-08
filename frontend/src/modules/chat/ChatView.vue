<template>
  <WorkbenchLayout>
    <template #context>
      <div class="panel-pad">
        <h2>知识库</h2>
        <p>上传文档后即可用于 RAG 检索。</p>
      </div>
    </template>
    <div class="panel-pad">
      <h1>RAG Chat</h1>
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
