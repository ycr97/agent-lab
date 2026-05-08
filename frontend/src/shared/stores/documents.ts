import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import { documentsApi } from '@/shared/api/client'
import type { DocumentDetail, DocumentItem } from '@/shared/api/types'

export const useDocumentsStore = defineStore('documents', () => {
  const items = ref<DocumentItem[]>([])
  const selected = ref<DocumentDetail | null>(null)
  const loading = ref(false)

  const readyDocuments = computed(() => items.value.filter((item) => item.status === 'READY'))

  async function load() {
    loading.value = true
    try {
      items.value = await documentsApi.list()
    } finally {
      loading.value = false
    }
  }

  async function upload(file: File) {
    const document = await documentsApi.upload(file)
    items.value = [document, ...items.value.filter((item) => item.id !== document.id)]
    return document
  }

  async function loadDetail(id: string) {
    selected.value = await documentsApi.get(id)
    return selected.value
  }

  async function retry(id: string) {
    const document = await documentsApi.retry(id)
    items.value = items.value.map((item) => item.id === id ? document : item)
  }

  async function remove(id: string) {
    await documentsApi.delete(id)
    items.value = items.value.filter((item) => item.id !== id)
    if (selected.value?.document.id === id) selected.value = null
  }

  return { items, selected, loading, readyDocuments, load, upload, loadDetail, retry, remove }
})
