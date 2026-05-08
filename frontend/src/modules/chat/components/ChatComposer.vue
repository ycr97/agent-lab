<template>
  <form class="composer" @submit.prevent="handleSubmit">
    <a-textarea
      v-model="text"
      placeholder="输入问题，基于当前知识库提问..."
      :disabled="disabled"
      :auto-size="{ minRows: 2, maxRows: 6 }"
    />
    <a-button v-if="streaming" status="danger" @click="$emit('stop')">停止</a-button>
    <a-button v-else type="primary" html-type="submit" :disabled="disabled || !text.trim()">发送</a-button>
  </form>
</template>

<script setup lang="ts">
import { ref } from 'vue'

defineProps<{ disabled: boolean; streaming: boolean }>()
const emit = defineEmits<{ submit: [message: string]; stop: [] }>()
const text = ref('')

function handleSubmit() {
  const value = text.value.trim()
  if (!value) return
  emit('submit', value)
  text.value = ''
}
</script>

<style scoped>
.composer {
  border-top: 1px solid var(--agent-line);
  padding: 14px 18px;
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  gap: 12px;
  background: white;
}
</style>
