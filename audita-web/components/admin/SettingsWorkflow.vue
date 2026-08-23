<template>
  <section class="card p-5 shadow-card-hover">
    <h2 class="text-lg font-semibold">Workflow Defaults</h2>
    <div class="mt-4 grid grid-cols-1 gap-4 md:grid-cols-2">
      <div
        class="rounded-lg border border-border/70 bg-surface-container-low p-3 text-sm text-muted dark:border-[var(--c-border)] dark:bg-[var(--c-surface)]/50"
      >
        Configured default approver users and groups are always auto-added to
        new change requests.
      </div>
    </div>
  </section>
</template>

<script setup lang="ts">
defineProps<{
  modelValue: {
    requireDefaultApprovers: boolean;
  };
}>();
</script>
