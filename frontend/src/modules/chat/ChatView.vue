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

    <section class="chat-shell">
      <header class="chat-header">
        <div>
          <h1>RAG Chat</h1>
          <p>基于当前知识库进行流式问答。</p>
        </div>
        <a-tag>{{ chat.status }}</a-tag>
      </header>
      <div class="chat-body">
        <MessageList :messages="chat.messages" />
        <CitationPanel :citations="chat.citations" />
      </div>
      <ChatComposer
        :disabled="chat.status === 'creating_conversation'"
        :streaming="chat.status === 'retrieving' || chat.status === 'streaming'"
        @submit="chat.send"
        @stop="chat.stop"
      />
    </section>
  </WorkbenchLayout>
</template>

<script setup lang="ts">
import { onMounted } from 'vue'
import WorkbenchLayout from '@/layouts/WorkbenchLayout.vue'
import { useChatStore } from '@/shared/stores/chat'
import { useDocumentsStore } from '@/shared/stores/documents'
import ChatComposer from './components/ChatComposer.vue'
import CitationPanel from './components/CitationPanel.vue'
import MessageList from './components/MessageList.vue'
import DocumentList from '@/modules/knowledge/components/DocumentList.vue'

const chat = useChatStore()
const documents = useDocumentsStore()

onMounted(() => {
  void documents.load()
})
</script>

<style scoped>
.chat-shell {
  min-height: 100vh;
  display: grid;
  grid-template-rows: auto minmax(0, 1fr) auto;
}

.chat-header {
  height: 72px;
  padding: 16px 22px;
  background: rgba(255, 255, 255, 0.92);
  border-bottom: 1px solid var(--agent-line);
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.chat-header h1 {
  margin: 0;
  font-size: 20px;
}

.chat-header p {
  margin: 4px 0 0;
  color: var(--agent-muted);
}

.chat-body {
  min-height: 0;
  display: grid;
  grid-template-columns: minmax(0, 1fr) 320px;
}
</style>
