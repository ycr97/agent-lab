export type DocumentStatus = 'PENDING' | 'INDEXING' | 'READY' | 'FAILED'

export type Citation = {
  documentId: string
  filename: string
  chunkId: string
  snippet: string
  score: number
}

export type DocumentItem = {
  id: string
  filename: string
  contentType: string
  fileSize: number
  status: DocumentStatus
  errorMessage: string | null
  createdAt: string
  updatedAt: string
}

export type DocumentChunk = {
  id: string
  documentId: string
  chunkIndex: number
  content: string
  tokenCount: number
  metadata: Record<string, unknown>
  createdAt: string
}

export type DocumentDetail = {
  document: DocumentItem
  chunks: DocumentChunk[]
}

export type Conversation = {
  id: string
  title: string
  createdAt: string
  updatedAt: string
}

export type ChatMessage = {
  id: string
  conversationId: string
  role: 'USER' | 'ASSISTANT' | 'SYSTEM'
  content: string
  citations: Citation[]
  createdAt: string
}

export type ConversationDetail = {
  conversation: Conversation
  messages: ChatMessage[]
}

export type RuntimeStatus = {
  status: string
  components: Record<string, string>
  checkedAt: string
}

export type RuntimeSettings = {
  chunkSize: number
  chunkOverlap: number
  topK: number
  historyWindow: number
  embeddingDimensions: number
}

export type ApiErrorPayload = {
  code: string
  message: string
  timestamp: string
}
