<template>
  <section class="document-detail">
    <a-empty v-if="!detail" description="选择一个文档查看详情" />
    <template v-else>
      <header>
        <h1>{{ detail.document.filename }}</h1>
        <a-tag>{{ detail.document.status }}</a-tag>
      </header>
      <a-descriptions :column="2" bordered>
        <a-descriptions-item label="Content Type">{{ detail.document.contentType }}</a-descriptions-item>
        <a-descriptions-item label="File Size">{{ detail.document.fileSize }}</a-descriptions-item>
        <a-descriptions-item label="Created">{{ detail.document.createdAt }}</a-descriptions-item>
        <a-descriptions-item label="Updated">{{ detail.document.updatedAt }}</a-descriptions-item>
      </a-descriptions>
      <a-list class="chunks" :bordered="false">
        <a-list-item v-for="chunk in detail.chunks" :key="chunk.id">
          <a-list-item-meta :title="`Chunk ${chunk.chunkIndex}`" :description="chunk.content" />
        </a-list-item>
      </a-list>
    </template>
  </section>
</template>

<script setup lang="ts">
import type { DocumentDetail } from '@/shared/api/types'

defineProps<{ detail: DocumentDetail | null }>()
</script>

<style scoped>
.document-detail {
  padding: 22px;
}

header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 18px;
}

.chunks {
  margin-top: 18px;
}
</style>
