<template>
  <div class="workbench">
    <aside class="global-nav">
      <div class="brand">A</div>
      <nav class="nav-items">
        <router-link v-for="item in navItems" :key="item.to" :to="item.to" class="nav-item">
          <component :is="item.icon" />
          <span>{{ item.label }}</span>
        </router-link>
      </nav>
    </aside>

    <aside class="context-panel">
      <slot name="context" />
    </aside>

    <main class="main-panel">
      <slot />
    </main>
  </div>
</template>

<script setup lang="ts">
import { IconBook, IconMessage, IconSettings, IconThunderbolt } from '@arco-design/web-vue/es/icon'

const navItems = [
  { to: '/chat', label: 'Chat', icon: IconMessage },
  { to: '/knowledge', label: 'Knowledge', icon: IconBook },
  { to: '/runs', label: 'Runs', icon: IconThunderbolt },
  { to: '/settings', label: 'Settings', icon: IconSettings }
]
</script>

<style scoped>
.workbench {
  min-height: 100vh;
  display: grid;
  grid-template-columns: 76px minmax(280px, 340px) minmax(0, 1fr);
  background: var(--agent-bg);
}

.global-nav {
  background: var(--agent-sidebar);
  color: #d0d5dd;
  padding: 14px 10px;
  display: grid;
  grid-template-rows: auto 1fr;
  gap: 18px;
}

.brand {
  height: 40px;
  border-radius: 10px;
  background: var(--agent-accent);
  color: white;
  display: grid;
  place-items: center;
  font-weight: 800;
}

.nav-items {
  display: grid;
  align-content: start;
  gap: 10px;
}

.nav-item {
  color: inherit;
  text-decoration: none;
  border-radius: 10px;
  padding: 8px 4px;
  display: grid;
  gap: 4px;
  justify-items: center;
  font-size: 11px;
}

.nav-item.router-link-active {
  background: #1d2939;
  color: white;
}

.context-panel {
  min-width: 0;
  border-right: 1px solid var(--agent-line);
  background: var(--agent-panel);
}

.main-panel {
  min-width: 0;
  min-height: 100vh;
}

@media (max-width: 920px) {
  .workbench {
    grid-template-columns: 64px minmax(0, 1fr);
  }

  .context-panel {
    display: none;
  }
}
</style>
