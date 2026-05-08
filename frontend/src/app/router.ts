import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'

const routes: RouteRecordRaw[] = [
  { path: '/', redirect: '/chat' },
  {
    path: '/chat',
    name: 'chat',
    component: () => import('@/modules/chat/ChatView.vue'),
    meta: { label: 'Chat', requiresAuth: false, permission: 'chat:read' }
  },
  {
    path: '/knowledge',
    name: 'knowledge',
    component: () => import('@/modules/knowledge/KnowledgeView.vue'),
    meta: { label: 'Knowledge', requiresAuth: false, permission: 'knowledge:read' }
  },
  {
    path: '/runs',
    name: 'runs',
    component: () => import('@/modules/runs/RunsView.vue'),
    meta: { label: 'Runs', requiresAuth: false, permission: 'runtime:read' }
  },
  {
    path: '/settings',
    name: 'settings',
    component: () => import('@/modules/settings/SettingsView.vue'),
    meta: { label: 'Settings', requiresAuth: false, permission: 'settings:read' }
  }
]

export const router = createRouter({
  history: createWebHistory(),
  routes
})
