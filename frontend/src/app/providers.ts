import ArcoVue from '@arco-design/web-vue'
import ArcoVueIcon from '@arco-design/web-vue/es/icon'
import { createPinia } from 'pinia'
import type { App } from 'vue'

export function installProviders(app: App<Element>) {
  app.use(createPinia())
  app.use(ArcoVue)
  app.use(ArcoVueIcon)
}
