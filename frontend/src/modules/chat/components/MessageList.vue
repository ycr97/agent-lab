<template>
  <div class="messages">
    <article v-for="message in messages" :key="message.id" class="message" :class="message.role.toLowerCase()">
      <div class="role">{{ message.role }}</div>
      <div class="content">{{ message.content || '...' }}</div>
    </article>
  </div>
</template>

<script setup lang="ts">
import type { ChatMessage } from '@/shared/api/types'

defineProps<{ messages: ChatMessage[] }>()
</script>

<style scoped>
.messages {
  min-height: 0;
  overflow: auto;
  padding: 22px;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.message {
  max-width: min(760px, 84%);
  border: 1px solid var(--agent-line);
  border-radius: 12px;
  padding: 12px 14px;
  background: white;
}

.message.user {
  align-self: flex-end;
  background: #eef4ff;
  border-color: #b9cdfd;
}

.role {
  color: var(--agent-muted);
  font-size: 12px;
  font-weight: 760;
  margin-bottom: 6px;
}

.content {
  line-height: 1.6;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}
</style>
