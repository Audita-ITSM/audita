<script setup lang="ts">
const props = withDefaults(
  defineProps<{
    open: boolean;
    action: "approve" | "reject" | "cancel";
    busy?: boolean;
  }>(),
  { busy: false },
);

const emit = defineEmits<{
  close: [];
  confirm: [comment: string];
}>();

const comment = ref("");

const actionLabel = computed(() => {
  if (props.action === "approve") return "Approve";
  if (props.action === "reject") return "Reject";
  return "Cancel";
});

const actionDescription = computed(() => {
  if (props.action === "approve") {
    return "Confirm your approval. You can optionally leave a comment for the requester.";
  }
  if (props.action === "reject") {
    return "Confirm your rejection. You can optionally explain your decision.";
  }
  return "Confirm cancelling this request. You can optionally leave a note for the request participants.";
});

function close() {
  if (props.busy) return;
  comment.value = "";
  emit("close");
}

function confirm() {
  emit("confirm", comment.value.trim());
}

watch(
  () => props.open,
  (open) => {
    if (!open) comment.value = "";
  },
);
</script>

<template>
  <SharedAppModal
    :open="open"
    :title="`${actionLabel} Request`"
    size="sm"
    :close-on-backdrop="!busy"
    @close="close"
  >
    <div class="space-y-4">
      <p class="text-sm leading-6 text-muted">{{ actionDescription }}</p>
      <div>
        <label for="decision-comment" class="field-label">
          Comment
          <span class="font-normal normal-case tracking-normal"
            >(optional)</span
          >
        </label>
        <textarea
          id="decision-comment"
          v-model="comment"
          class="input mt-1"
          rows="4"
          maxlength="2000"
          :disabled="busy"
          placeholder="Add context for the request activity…"
        />
        <p class="field-hint">{{ comment.length }}/2000</p>
      </div>
    </div>

    <template #footer>
      <button
        type="button"
        class="btn-ghost btn-md"
        :disabled="busy"
        @click="close"
      >
        Keep Request
      </button>
      <button
        type="button"
        :class="
          action === 'reject' || action === 'cancel'
            ? 'btn-danger'
            : 'btn-primary'
        "
        class="btn-md"
        :disabled="busy"
        @click="confirm"
      >
        {{ busy ? "Saving…" : `Confirm ${actionLabel}` }}
      </button>
    </template>
  </SharedAppModal>
</template>
