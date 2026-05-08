<template>
  <WorkbenchLayout>
    <template #context>
      <DocumentList
        :documents="documents.items"
        :loading="documents.loading"
        @refresh="documents.load"
        @upload="documents.upload"
        @retry="documents.retry"
      />
    </template>
    <DocumentDetail :detail="documents.selected" />
  </WorkbenchLayout>
</template>

<script setup lang="ts">
import { onMounted } from 'vue'
import WorkbenchLayout from '@/layouts/WorkbenchLayout.vue'
import { useDocumentsStore } from '@/shared/stores/documents'
import DocumentDetail from './components/DocumentDetail.vue'
import DocumentList from './components/DocumentList.vue'

const documents = useDocumentsStore()

onMounted(() => {
  void documents.load()
})
</script>
