<template>
  <aside class="citations">
    <h3>引用来源</h3>
    <a-empty v-if="citations.length === 0" description="暂无引用" />
    <a-list v-else :bordered="false">
      <a-list-item v-for="citation in citations" :key="citation.chunkId">
        <a-list-item-meta :title="citation.filename" :description="citation.snippet" />
        <template #actions>
          <a-tag>{{ citation.score.toFixed(2) }}</a-tag>
        </template>
      </a-list-item>
    </a-list>
  </aside>
</template>

<script setup lang="ts">
import type { Citation } from '@/shared/api/types'

defineProps<{ citations: Citation[] }>()
</script>

<style scoped>
.citations {
  border-left: 1px solid var(--agent-line);
  background: white;
  padding: 18px;
  min-width: 280px;
  overflow: auto;
}
</style>
