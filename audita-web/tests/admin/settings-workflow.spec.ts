/** @vitest-environment jsdom */

import { describe, expect, it } from "vitest";
import { mount } from "@vue/test-utils";
import SettingsWorkflow from "~/components/admin/SettingsWorkflow.vue";

describe("Admin Settings Workflow", () => {
  it("renders the component without error", () => {
    const wrapper = mount(SettingsWorkflow, {
      props: {
        modelValue: {
          requireDefaultApprovers: true,
        },
      },
    });

    expect(wrapper.exists()).toBe(true);
  });
});
