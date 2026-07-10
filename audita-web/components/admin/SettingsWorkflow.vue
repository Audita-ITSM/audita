<template>
  <section class="card p-5 shadow-card-hover">
    <h2 class="text-lg font-semibold">Workflow Defaults</h2>
    <div class="mt-4 grid grid-cols-1 gap-4 md:grid-cols-2">
      <div>
        <label class="field-label" for="approval-type-default"
          >Default Approval Type</label
        >
        <select
          id="approval-type-default"
          :value="modelValue.approvalTypeDefault"
          class="input"
          @change="onApprovalTypeChange"
        >
          <option value="LINEAR">Linear</option>
          <option value="NON_LINEAR">Non-linear</option>
        </select>
      </div>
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
type ApprovalType = "LINEAR" | "NON_LINEAR";

defineProps<{
  modelValue: {
    approvalTypeDefault: ApprovalType;
    requireDefaultApprovers: boolean;
  };
}>();

const emit = defineEmits<{
  "update:approvalTypeDefault": [value: ApprovalType];
}>();

function onApprovalTypeChange(event: Event) {
  const nextValue = (event.target as HTMLSelectElement).value as ApprovalType;
  emit("update:approvalTypeDefault", nextValue);
}
</script>
