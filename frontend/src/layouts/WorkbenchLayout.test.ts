import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import WorkbenchLayout from './WorkbenchLayout.vue'

describe('WorkbenchLayout', () => {
  it('renders global navigation and slots', () => {
    const wrapper = mount(WorkbenchLayout, {
      global: {
        stubs: ['router-link']
      },
      slots: {
        context: '<div data-test="context">Context</div>',
        default: '<div data-test="main">Main</div>'
      }
    })

    expect(wrapper.text()).toContain('A')
    expect(wrapper.find('[data-test="context"]').exists()).toBe(true)
    expect(wrapper.find('[data-test="main"]').exists()).toBe(true)
  })
})
