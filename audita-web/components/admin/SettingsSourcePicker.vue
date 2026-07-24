<script setup lang="ts">
export interface SourceOption {
  id: string;
  label: string;
  secondary?: string | null;
}

const props = defineProps<{
  title: string;
  description: string;
  userInputId: string;
  groupInputId: string;
  userQuery: string;
  groupQuery: string;
  userResults: SourceOption[];
  groupResults: SourceOption[];
  selectedUsers: string[];
  selectedGroups: string[];
  userLabels: Record<string, string>;
  groupLabels: Record<string, string>;
}>();

const emit = defineEmits<{
  "update:userQuery": [value: string];
  "update:groupQuery": [value: string];
  selectUser: [option: SourceOption];
  selectGroup: [option: SourceOption];
  removeUser: [id: string];
  removeGroup: [id: string];
}>();

function updateUserQuery(event: Event) {
  emit("update:userQuery", (event.target as HTMLInputElement).value);
}

function updateGroupQuery(event: Event) {
  emit("update:groupQuery", (event.target as HTMLInputElement).value);
}
</script>

<template>
  <section class="card p-5 shadow-card-hover space-y-4">
    <div>
      <h2 class="text-lg font-semibold">{{ title }}</h2>
      <p class="mt-1 text-sm text-muted">{{ description }}</p>
    </div>

    <div class="grid grid-cols-1 gap-5 md:grid-cols-2">
      <div class="space-y-2">
        <label class="field-label" :for="userInputId">Users</label>
        <input
          :id="userInputId"
          :value="userQuery"
          type="search"
          class="input"
          placeholder="Search by name or email"
          autocomplete="off"
          @input="updateUserQuery"
        />
        <div
          v-if="userResults.length"
          class="max-h-40 overflow-auto rounded-lg border border-border dark:border-[var(--c-border)]"
        >
          <button
            v-for="option in userResults"
            :key="option.id"
            type="button"
            class="w-full border-b border-border/60 px-3 py-2 text-left text-sm last:border-b-0 hover:bg-surface-container-low dark:border-[var(--c-border)]/60 dark:hover:bg-[var(--c-surface)]"
            @click="emit('selectUser', option)"
          >
            <p class="font-medium">{{ option.label }}</p>
            <p v-if="option.secondary" class="text-xs text-muted">
              {{ option.secondary }}
            </p>
          </button>
        </div>
        <div v-if="selectedUsers.length" class="flex flex-wrap gap-2">
          <span
            v-for="id in selectedUsers"
            :key="id"
            class="inline-flex max-w-full items-center gap-1 rounded-full bg-primary/10 px-3 py-1 text-xs text-primary"
          >
            <span class="truncate">{{ userLabels[id] ?? id }}</span>
            <button
              type="button"
              class="shrink-0 rounded-full px-1 text-primary/70 hover:bg-primary/10 hover:text-primary"
              :aria-label="`Remove ${userLabels[id] ?? id}`"
              @click="emit('removeUser', id)"
            >
              x
            </button>
          </span>
        </div>
      </div>

      <div class="space-y-2">
        <label class="field-label" :for="groupInputId">Groups</label>
        <input
          :id="groupInputId"
          :value="groupQuery"
          type="search"
          class="input"
          placeholder="Search by group name"
          autocomplete="off"
          @input="updateGroupQuery"
        />
        <div
          v-if="groupResults.length"
          class="max-h-40 overflow-auto rounded-lg border border-border dark:border-[var(--c-border)]"
        >
          <button
            v-for="option in groupResults"
            :key="option.id"
            type="button"
            class="w-full border-b border-border/60 px-3 py-2 text-left text-sm last:border-b-0 hover:bg-surface-container-low dark:border-[var(--c-border)]/60 dark:hover:bg-[var(--c-surface)]"
            @click="emit('selectGroup', option)"
          >
            <p class="font-medium">{{ option.label }}</p>
            <p v-if="option.secondary" class="text-xs text-muted">
              {{ option.secondary }}
            </p>
          </button>
        </div>
        <div v-if="selectedGroups.length" class="flex flex-wrap gap-2">
          <span
            v-for="id in selectedGroups"
            :key="id"
            class="inline-flex max-w-full items-center gap-1 rounded-full bg-secondary/20 px-3 py-1 text-xs text-on-surface"
          >
            <span class="truncate">{{ groupLabels[id] ?? id }}</span>
            <button
              type="button"
              class="shrink-0 rounded-full px-1 text-muted hover:bg-black/5 hover:text-on-surface"
              :aria-label="`Remove ${groupLabels[id] ?? id}`"
              @click="emit('removeGroup', id)"
            >
              x
            </button>
          </span>
        </div>
      </div>
    </div>
  </section>
</template>
