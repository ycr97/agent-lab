import { defineStore } from 'pinia'
import { ref } from 'vue'
import { runtimeApi } from '@/shared/api/client'
import type { RuntimeSettings, RuntimeStatus } from '@/shared/api/types'

export const useRuntimeStore = defineStore('runtime', () => {
  const status = ref<RuntimeStatus | null>(null)
  const settings = ref<RuntimeSettings | null>(null)

  async function load() {
    const [nextStatus, nextSettings] = await Promise.all([
      runtimeApi.status(),
      runtimeApi.settings()
    ])
    status.value = nextStatus
    settings.value = nextSettings
  }

  return { status, settings, load }
})
