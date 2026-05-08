<template>
  <section class="document-list">
    <header>
      <div>
        <h2>知识库</h2>
        <p>{{ documents.length }} documents</p>
      </div>
      <a-upload :show-file-list="false" :custom-request="upload">
        <template #upload-button>
          <a-button type="primary">上传</a-button>
        </template>
      </a-upload>
    </header>

    <a-spin :loading="loading">
      <a-list :bordered="false">
        <a-list-item v-for="document in documents" :key="document.id">
          <a-list-item-meta :title="document.filename" :description="`${document.fileSize} bytes`" />
          <template #actions>
            <a-tag :color="statusColor(document.status)">{{ document.status }}</a-tag>
            <a-button v-if="document.status === 'FAILED'" size="mini" @click="$emit('retry', document.id)">重试</a-button>
          </template>
        </a-list-item>
      </a-list>
    </a-spin>
  </section>
</template>

<script setup lang="ts">
import type { RequestOption } from '@arco-design/web-vue'
import type { DocumentItem, DocumentStatus } from '@/shared/api/types'

defineProps<{ documents: DocumentItem[]; loading: boolean }>()
const emit = defineEmits<{ refresh: []; upload: [file: File]; retry: [id: string] }>()

function upload(option: RequestOption) {
  emit('upload', option.fileItem.file as File)
  option.onSuccess?.({})
  return { abort() {} }
}

function statusColor(status: DocumentStatus) {
  if (status === 'READY') return 'green'
  if (status === 'FAILED') return 'red'
  return 'blue'
}
</script>

<style scoped>
.document-list {
  padding: 18px;
}

header {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 14px;
}

h2 {
  margin: 0;
}

p {
  margin: 4px 0 0;
  color: var(--agent-muted);
}
</style>
