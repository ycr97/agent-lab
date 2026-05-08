import type { Citation } from './types'

export type ChatStreamEvent =
  | { type: 'retrieval_started'; data: Record<string, never> }
  | { type: 'retrieval_completed'; data: { citations: Citation[] } }
  | { type: 'token'; data: { content: string } }
  | { type: 'completed'; data: { messageId: string; citations: Citation[] } }
  | { type: 'error'; data: { code: string; message: string } }

export function parseSseFrame(frame: string): ChatStreamEvent | null {
  const eventLine = frame.split('\n').find((line) => line.startsWith('event:'))
  const dataLine = frame.split('\n').find((line) => line.startsWith('data:'))
  if (!eventLine || !dataLine) return null

  const type = eventLine.slice('event:'.length).trim() as ChatStreamEvent['type']
  const rawData = dataLine.slice('data:'.length).trim()
  const data = rawData ? JSON.parse(rawData) : {}
  return { type, data } as ChatStreamEvent
}

export async function streamChat(
  conversationId: string,
  message: string,
  handlers: {
    signal?: AbortSignal
    onEvent: (event: ChatStreamEvent) => void
  }
) {
  const response = await fetch(`/api/conversations/${conversationId}/stream`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ message }),
    signal: handlers.signal
  })
  if (!response.ok || !response.body) {
    throw new Error(`Stream failed: ${response.status}`)
  }

  const reader = response.body.getReader()
  const decoder = new TextDecoder()
  let buffer = ''

  while (true) {
    const { value, done } = await reader.read()
    if (done) break
    buffer += decoder.decode(value, { stream: true })
    const frames = buffer.split('\n\n')
    buffer = frames.pop() ?? ''
    for (const frame of frames) {
      const event = parseSseFrame(frame)
      if (event) handlers.onEvent(event)
    }
  }
}
