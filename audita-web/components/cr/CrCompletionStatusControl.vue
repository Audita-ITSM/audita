<template>
  <div class="flex items-center gap-3">
    <CrCompletionStatusBadge :status="completionStatus || 'IN_PROGRESS'" />
    <button
      type="button"
      v-if="
        canMarkComplete &&
        auth.hasPermission('cr.manage_participants') &&
        (props.isCreator || auth.isAdmin || auth.isSuperAdmin)
      "
      class="btn-primary btn-sm"
      @click="$emit('completed')"
    >
      Mark Complete
    </button>
  </div>
</template>

<script setup lang="ts">
import { computed } from "vue";
import type { CompletionStatus } from "~/types";

const props = defineProps<{
  requestId: string;
  completionStatus: CompletionStatus | null;
  approvalStatus: string | null;
  isCreator: boolean;
}>();

defineEmits<{
  completed: [];
}>();

const auth = useAuthStore();

const canMarkComplete = computed(() => {
  if (props.completionStatus === "COMPLETED") return false;
  if (props.approvalStatus !== "APPROVED") return false;
  return true;
});
</script>
