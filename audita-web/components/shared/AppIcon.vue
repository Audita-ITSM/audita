<template>
  <i
    class="ti"
    :class="`ti-${name}`"
    :style="{ fontSize: size, strokeWidth }"
    :aria-hidden="decorative ? 'true' : undefined"
    :role="decorative ? undefined : 'img'"
    :aria-label="decorative ? undefined : label"
  />
</template>

<script setup lang="ts">
/**
 * AppIcon — consistent Tabler Icons webfont wrapper.
 * Usage: <AppIcon name="check" size="1.25rem" />
 */
withDefaults(
  defineProps<{
    name: string;
    size?: string;
    strokeWidth?: string;
    label?: string;
    decorative?: boolean;
  }>(),
  {
    size: "1.25rem",
    strokeWidth: "2",
    label: undefined,
    decorative: true,
  },
);
</script>

<style scoped>
.ti {
  display: inline-block;
  line-height: 1;
  vertical-align: middle;
}
</style>
