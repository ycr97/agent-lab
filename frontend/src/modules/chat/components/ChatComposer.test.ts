import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import ChatComposer from './ChatComposer.vue'

describe('ChatComposer', () => {
  it('emits submit with trimmed text', async () => {
    const wrapper = mount(ChatComposer, {
      props: { disabled: false, streaming: false },
      global: {
        stubs: {
          'a-textarea': {
            template: '<textarea v-bind="$attrs" :value="modelValue" @input="$emit(\'update:modelValue\', $event.target.value)" />',
            props: ['modelValue', 'disabled', 'autoSize'],
            emits: ['update:modelValue']
          },
          'a-button': { template: '<button v-bind="$attrs"><slot /></button>', props: ['type', 'htmlType', 'disabled', 'status'] }
        }
      }
    })

    await wrapper.find('textarea').setValue('  hello  ')
    await wrapper.find('form').trigger('submit.prevent')

    expect(wrapper.emitted('submit')?.[0]).toEqual(['hello'])
  })

  it('emits stop while streaming', async () => {
    const wrapper = mount(ChatComposer, {
      props: { disabled: false, streaming: true },
      global: {
        stubs: {
          'a-textarea': { template: '<textarea />', props: ['modelValue', 'disabled', 'autoSize'] },
          'a-button': { template: '<button v-bind="$attrs"><slot /></button>', props: ['type', 'htmlType', 'disabled', 'status'] }
        }
      }
    })

    await wrapper.find('button').trigger('click')

    expect(wrapper.emitted('stop')).toHaveLength(1)
  })
})
