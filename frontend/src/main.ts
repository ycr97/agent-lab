import { createApp } from 'vue'
import '@arco-design/web-vue/dist/arco.css'
import '@/shared/styles/tokens.css'
import App from '@/app/App.vue'
import { router } from '@/app/router'
import { installProviders } from '@/app/providers'

const app = createApp(App)
installProviders(app)
app.use(router)
app.mount('#app')
