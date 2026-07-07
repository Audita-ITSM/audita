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
import ChangeRequestDetailPage from "~/pages/change-requests/[id].vue";

const addWatchers = vi.fn();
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

  addWatchers.mockReset();
  searchApproverCandidates.mockReset();

  vi.stubGlobal("definePageMeta", vi.fn());
  vi.stubGlobal("useHead", vi.fn());
  vi.stubGlobal("useRoute", () => ({
    params: { id: "cr-1" },
    query: {},
  }));

  vi.stubGlobal(
    "formatDateTimeInTenantTimezone",
    (value: string | null) => value ?? "-",
  );

  vi.stubGlobal(
    "resolveApiErrorMessage",
    (_error: unknown, fallback: string) => fallback,
  );

  vi.stubGlobal("useToast", () => ({
    error: vi.fn(),
  }));

  vi.stubGlobal("useAuthStore", () => ({
    userId: "actor-1",
    role: "Admin",
    isAdmin: true,
    isSuperAdmin: false,
    hasPermission: () => true,
  }));

  vi.stubGlobal("useApi", () => vi.fn().mockResolvedValue([]));

  vi.stubGlobal("useChangeRequests", () => ({
    get: vi.fn().mockResolvedValue({
      id: "cr-1",
      displayId: "CR-0001",
      title: "Test Request",
      description: "<p>Description</p>",
      priority: "MEDIUM",
      riskLevel: "MEDIUM",
      category: "Infrastructure",
      status: "DRAFT",
      approvalType: "LINEAR",
      approvalStatus: "PENDING",
      completionStatus: "IN_PROGRESS",
      approvalLocked: false,
      workflowMode: "APPROVAL_ONLY",
      requestDepartmentId: null,
      destinationDepartmentId: null,
      requestGroupId: null,
      destinationGroupId: null,
      scheduledStart: null,
      scheduledEnd: null,
      affectedSystems: [],
      slaDeadline: null,
      slaBreached: false,
      createdBy: "actor-1",
      createdByEmail: "actor@example.com",
      createdByFullName: "Actor",
      createdAt: "2026-01-01T00:00:00Z",
      updatedAt: "2026-01-01T00:00:00Z",
    }),
    update: vi.fn(),
    submit: vi.fn(),
    cancel: vi.fn(),
    approve: vi.fn(),
    reject: vi.fn(),
    listApprovers: vi.fn().mockResolvedValue([]),
    addApprover: vi.fn(),
    addApproverGroup: vi.fn(),
    removeApprover: vi.fn(),
    reorderApprovers: vi.fn(),
    searchApproverCandidates,
    listCustomFields: vi.fn().mockResolvedValue([]),
    saveCustomFields: vi.fn().mockResolvedValue([]),
    listAttachments: vi.fn().mockResolvedValue([]),
    uploadAttachment: vi.fn(),
    downloadAttachment: vi.fn(),
    listActivity: vi.fn().mockResolvedValue([]),
    listComments: vi.fn().mockResolvedValue([]),
    postComment: vi.fn(),
    listActiveGroups: vi.fn().mockResolvedValue([]),
    getLinkedRequests: vi.fn().mockResolvedValue([]),
    upsertLinks: vi.fn(),
    markComplete: vi.fn(),
    getDeployment: vi.fn().mockResolvedValue({ status: "PENDING" }),
    listWatchers: vi.fn().mockResolvedValue([]),
    addWatchers,
    removeWatcher: vi.fn(),
    promoteWatcher: vi.fn(),
    demoteApprover: vi.fn(),
  }));
});

describe("CR detail watcher UI", () => {
  it("renders group candidates and sends split user/group watcher payload", async () => {
    searchApproverCandidates.mockResolvedValue([
      {
        id: "user-2",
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

    addWatchers.mockResolvedValue([]);

    const wrapper = mount(ChangeRequestDetailPage, {
      global: {
        mocks: {
          formatDateTimeInTenantTimezone: (value: string | null) =>
            value ?? "-",
        },
        stubs: {
          CrStatusBadge: true,
          CrPriorityBadge: true,
          CrCompletionStatusControl: true,
          CrRequestOverviewPanel: true,
          CrUatPanel: true,
          CrDeploymentPanel: true,
          CrActivityTimeline: true,
          CrCommentsPanel: true,
          CrRequestLinkPicker: true,
          SharedRichTextToolbar: true,
          SharedAppModal: true,
          SharedFieldSkeleton: true,
          FlatPickr: true,
          NuxtLink: true,
        },
      },
    });

    await flushPromises();

    const approversTab = wrapper
      .findAll("button")
      .find((button) => button.text().includes("Approvers"));
    expect(approversTab).toBeTruthy();

    await approversTab!.trigger("click");
    await flushPromises();

    const openWatcherButton = wrapper
      .findAll("button")
      .find((button) => button.text().includes("Add Watcher"));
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

    expect(addWatchers).toHaveBeenCalledWith("cr-1", ["user-2"], ["group-1"]);
  });
});
