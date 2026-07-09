/** @vitest-environment jsdom */

import { describe, expect, it } from "vitest";
import { mount } from "@vue/test-utils";
import SettingsWorkflow from "~/components/admin/SettingsWorkflow.vue";

describe("Admin Settings Workflow", () => {
  it("renders the selected approval type from model value", () => {
    const wrapper = mount(SettingsWorkflow, {
      props: {
        modelValue: {
          approvalTypeDefault: "NON_LINEAR",
          requireDefaultApprovers: true,
        },
      },
    });

    const select = wrapper.get("#approval-type-default");
    expect((select.element as HTMLSelectElement).value).toBe("NON_LINEAR");
  });

  it("emits update:approvalTypeDefault with enum value when changed", async () => {
    const wrapper = mount(SettingsWorkflow, {
      props: {
        modelValue: {
          approvalTypeDefault: "LINEAR",
          requireDefaultApprovers: true,
        },
      },
    });

    const select = wrapper.get("#approval-type-default");
    await select.setValue("NON_LINEAR");

    expect(wrapper.emitted("update:approvalTypeDefault")).toEqual([
      ["NON_LINEAR"],
    ]);
  });
});
