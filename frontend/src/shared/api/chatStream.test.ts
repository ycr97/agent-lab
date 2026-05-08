import { describe, expect, it } from 'vitest'
import { parseSseFrame } from './chatStream'

describe('parseSseFrame', () => {
  it('parses named json events', () => {
    const event = parseSseFrame('event: token\ndata: {"content":"hello"}\n\n')

    expect(event).toEqual({ type: 'token', data: { content: 'hello' } })
  })
})
