/** @vitest-environment jsdom */

import { describe, expect, it, vi, beforeEach } from "vitest";
import { flushPromises, mount } from "@vue/test-utils";
import {
  computed,
  nextTick,
  onBeforeUnmount,
  onMounted,
  reactive,
  ref,
  watch,
} from "vue";
import CrUatPanel from "~/components/cr/CrUatPanel.vue";

const addUatWatchers = vi.fn();
const searchApproverCandidates = vi.fn();

vi.mock("@tiptap/vue-3", () => ({
  EditorContent: {
    name: "EditorContent",
    template: "<div data-test='editor-content' />",
  },
  useEditor: () => ({
    value: {
      commands: {
        setContent: vi.fn(),
        clearContent: vi.fn(),
      },
      getHTML: () => "<p>test</p>",
      getText: () => "test",
    },
  }),
}));

vi.mock("~/composables/richText", () => ({
  buildRichTextExtensions: () => [],
  normalizeRichTextHtml: (html: string) => html,
}));

vi.mock("~/composables/useMentions", () => ({
  buildMentionExtension: () => ({}),
}));

beforeEach(() => {
  vi.stubGlobal("ref", ref);
  vi.stubGlobal("computed", computed);
  vi.stubGlobal("reactive", reactive);
  vi.stubGlobal("watch", watch);
  vi.stubGlobal("onMounted", onMounted);
  vi.stubGlobal("onBeforeUnmount", onBeforeUnmount);
  vi.stubGlobal("nextTick", nextTick);

  addUatWatchers.mockReset();
  searchApproverCandidates.mockReset();

  vi.stubGlobal("useToast", () => ({
    error: vi.fn(),
  }));

  vi.stubGlobal("useAuthStore", () => ({
    userId: "actor-1",
    hasPermission: () => true,
    isAdmin: true,
    isSuperAdmin: false,
  }));

  vi.stubGlobal(
    "formatDateTimeInTenantTimezone",
    (value: string | null) => value ?? "-",
  );

  vi.stubGlobal(
    "resolveApiErrorMessage",
    (_error: unknown, fallback: string) => fallback,
  );

  vi.stubGlobal("useChangeRequests", () => ({
    getUat: vi.fn().mockResolvedValue({
      id: "uat-1",
      title: "UAT Plan",
      details: "<p>details</p>",
      status: "IN_PROGRESS",
      readOnly: false,
      requesterSignedOff: false,
      approvers: [],
      createdBy: "actor-1",
      createdByFullName: "Actor",
      createdAt: "2026-01-01T00:00:00Z",
      updatedAt: "2026-01-01T00:00:00Z",
      promotedAt: null,
    }),
    createUat: vi.fn(),
    updateUat: vi.fn(),
    addUatApprover: vi.fn(),
    listUatApprovers: vi.fn().mockResolvedValue([]),
    promoteUat: vi.fn(),
    searchApproverCandidates,
    listUatComments: vi.fn().mockResolvedValue([]),
    postUatComment: vi.fn(),
    approveUat: vi.fn(),
    rejectUat: vi.fn(),
    listUatWatchers: vi.fn().mockResolvedValue([]),
    addUatWatchers,
    removeUatWatcher: vi.fn(),
    promoteUatWatcher: vi.fn(),
    demoteUatApprover: vi.fn(),
  }));
});

describe("CrUatPanel watcher UI", () => {
  it("renders group candidates and sends split user/group watcher payload", async () => {
    searchApproverCandidates.mockResolvedValue([
      {
        id: "user-1",
        kind: "USER",
        label: "Watcher User",
        secondary: "watcher@example.com",
        role: "Requester",
      },
      {
        id: "group-1",
        kind: "GROUP",
        label: "Ops Watchers",
        secondary: "Team",
        role: null,
      },
    ]);

    addUatWatchers.mockResolvedValue([]);

    const wrapper = mount(CrUatPanel, {
      props: {
        requestId: "cr-1",
        requestStatus: "APPROVED",
        approvalStatus: "APPROVED",
        workflowMode: "DELIVERY_PIPELINE",
      },
      global: {
        mocks: {
          formatDateTimeInTenantTimezone: (value: string | null) =>
            value ?? "-",
        },
        stubs: {
          SharedRichTextToolbar: true,
          SharedAppModal: true,
        },
      },
    });

    await flushPromises();

    const openWatcherButton = wrapper
      .findAll("button")
      .find((button) => button.text().includes("Add UAT Watcher"));
    expect(openWatcherButton).toBeTruthy();
    await openWatcherButton!.trigger("click");
    await flushPromises();

    expect(wrapper.text()).toContain("Watcher User");
    expect(wrapper.text()).toContain("Ops Watchers");

    const checkboxes = wrapper.findAll("input[type='checkbox']");
    expect(checkboxes.length).toBeGreaterThanOrEqual(2);

    await checkboxes[0]!.setValue(true);
    await checkboxes[1]!.setValue(true);

    const addButton = wrapper
      .findAll("button")
      .find((button) => button.text().includes("Add 2"));
    expect(addButton).toBeTruthy();

    await addButton!.trigger("click");
    await flushPromises();

    expect(addUatWatchers).toHaveBeenCalledWith(
      "cr-1",
      ["user-1"],
      ["group-1"],
    );
  });
});
