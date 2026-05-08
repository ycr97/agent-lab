import { defineStore } from 'pinia'
import { ref } from 'vue'
import { conversationsApi } from '@/shared/api/client'
import { streamChat } from '@/shared/api/chatStream'
import type { ChatMessage, Citation, Conversation } from '@/shared/api/types'

export type ChatStatus = 'idle' | 'creating_conversation' | 'retrieving' | 'streaming' | 'completed' | 'failed' | 'cancelled'

export const useChatStore = defineStore('chat', () => {
  const conversations = ref<Conversation[]>([])
  const currentConversation = ref<Conversation | null>(null)
  const messages = ref<ChatMessage[]>([])
  const citations = ref<Citation[]>([])
  const status = ref<ChatStatus>('idle')
  const controller = ref<AbortController | null>(null)

  async function ensureConversation() {
    if (currentConversation.value) return currentConversation.value
    status.value = 'creating_conversation'
    currentConversation.value = await conversationsApi.create()
    return currentConversation.value
  }

  async function send(message: string) {
    const conversation = await ensureConversation()
    const userMessage: ChatMessage = {
      id: crypto.randomUUID(),
      conversationId: conversation.id,
      role: 'USER',
      content: message,
      citations: [],
      createdAt: new Date().toISOString()
    }
    const assistantMessage: ChatMessage = {
      id: crypto.randomUUID(),
      conversationId: conversation.id,
      role: 'ASSISTANT',
      content: '',
      citations: [],
      createdAt: new Date().toISOString()
    }
    messages.value.push(userMessage, assistantMessage)
    controller.value = new AbortController()

    try {
      await streamChat(conversation.id, message, {
        signal: controller.value.signal,
        onEvent(event) {
          if (event.type === 'retrieval_started') status.value = 'retrieving'
          if (event.type === 'retrieval_completed') citations.value = event.data.citations
          if (event.type === 'token') {
            status.value = 'streaming'
            assistantMessage.content += event.data.content
          }
          if (event.type === 'completed') {
            assistantMessage.id = event.data.messageId
            assistantMessage.citations = event.data.citations
            citations.value = event.data.citations
            status.value = 'completed'
          }
          if (event.type === 'error') status.value = 'failed'
        }
      })
    } catch (error) {
      status.value = controller.value.signal.aborted ? 'cancelled' : 'failed'
      throw error
    } finally {
      controller.value = null
    }
  }

  function stop() {
    controller.value?.abort()
    status.value = 'cancelled'
  }

  return { conversations, currentConversation, messages, citations, status, ensureConversation, send, stop }
})
