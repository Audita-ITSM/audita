/** @vitest-environment jsdom */

import { flushPromises, mount } from "@vue/test-utils";
import { computed, onMounted, reactive, ref } from "vue";
import { beforeEach, describe, expect, it, vi } from "vitest";
import AdminSettingsPage from "~/pages/admin/settings/index.vue";

describe("admin settings save feedback", () => {
  const toastSuccess = vi.fn();
  const toastError = vi.fn();

  type SettingsPayload = {
    profile: {
      name: string;
      slug: string;
      primaryContactEmail: string;
      timezone: string;
      status: string;
    };
    workflowDefaults: Record<string, unknown>;
    slaDefaults: Record<string, unknown>;
    autoApproverDefaults: Record<string, unknown>;
    autoWatcherDefaults: Record<string, unknown>;
    auditDefaults: Record<string, unknown>;
    [key: string]: unknown;
  };
  type SettingsPatchBody = {
    profile: {
      name: string;
      primaryContactEmail: string;
      timezone: string;
    };
    workflowDefaults: Record<string, unknown>;
    slaDefaults: Record<string, unknown>;
    autoApproverDefaults: Record<string, unknown>;
    autoWatcherDefaults: Record<string, unknown>;
    auditDefaults: Record<string, unknown>;
  };

  let settingsResponse: SettingsPayload;
  let apiMock: ReturnType<typeof vi.fn>;
  let failNextPatch = false;

  beforeEach(() => {
    toastSuccess.mockReset();
    toastError.mockReset();
    failNextPatch = false;

    settingsResponse = {
      profile: {
        name: "Audita",
        slug: "audita",
        primaryContactEmail: "admin@audita.test",
        timezone: "UTC",
        status: "ACTIVE",
      },
      featureFlags: {
        policyBreachDigests: false,
        automatedReminders: false,
        conditionalEscalation: false,
      },
      securityDefaults: {
        sessionTimeoutMinutes: 15,
        mfaPolicy: "Not configured",
        passwordPolicy: "Minimum 12 chars",
      },
      workflowDefaults: {
        approvalTypeDefault: "LINEAR",
        requireDefaultApprovers: true,
      },
      slaDefaults: {
        lowHours: 72,
        mediumHours: 48,
        highHours: 24,
        criticalHours: 8,
        warningBeforeHours: 1,
      },
      autoApproverDefaults: {
        userIds: [],
        groupIds: [],
      },
      autoWatcherDefaults: {
        userIds: [],
        groupIds: [],
      },
      auditDefaults: {
        exportLinkExpiryHours: 24,
      },
      sampleDataImported: false,
    };

    apiMock = vi.fn(
      async (
        path: string,
        options?: { method?: string; body?: Record<string, unknown> },
      ) => {
        if (
          path === "/api/v1/settings" &&
          (!options?.method || options.method === "GET")
        ) {
          return settingsResponse;
        }

        if (path === "/api/v1/settings" && options?.method === "PATCH") {
          if (failNextPatch) {
            failNextPatch = false;
            throw new Error("PATCH_FAILED");
          }
          const body = options.body as SettingsPatchBody | undefined;
          if (!body) {
            throw new Error("PATCH_BODY_MISSING");
          }

          settingsResponse = {
            ...settingsResponse,
            profile: {
              ...settingsResponse.profile,
              name: body.profile.name,
              primaryContactEmail: body.profile.primaryContactEmail,
              timezone: body.profile.timezone,
            },
            workflowDefaults: {
              ...settingsResponse.workflowDefaults,
              ...body.workflowDefaults,
            },
            slaDefaults: {
              ...settingsResponse.slaDefaults,
              ...body.slaDefaults,
            },
            autoApproverDefaults: body.autoApproverDefaults,
            autoWatcherDefaults: body.autoWatcherDefaults,
            auditDefaults: body.auditDefaults,
          };
          return settingsResponse;
        }

        if (path === "/api/v1/admin/custom-fields") {
          return [];
        }

        throw new Error(`Unexpected API path in test: ${path}`);
      },
    );

    vi.stubGlobal("definePageMeta", vi.fn());
    vi.stubGlobal("useHead", vi.fn());
    vi.stubGlobal("ref", ref);
    vi.stubGlobal("computed", computed);
    vi.stubGlobal("reactive", reactive);
    vi.stubGlobal("onMounted", onMounted);

    vi.stubGlobal("useApi", () => apiMock);
    vi.stubGlobal("useToast", () => ({
      success: toastSuccess,
      error: toastError,
    }));
    vi.stubGlobal("useChangeRequests", () => ({
      searchApproverCandidates: vi.fn().mockResolvedValue([]),
    }));
    vi.stubGlobal("useSampleData", () => ({
      sampleDataImported: ref(false),
      sampleDataLoading: ref(false),
      importSampleData: vi.fn(),
      removeSampleData: vi.fn(),
      setSampleDataImported: vi.fn(),
    }));

    vi.stubGlobal("getIanaTimezones", () => ["UTC", "Africa/Lagos"]);
    vi.stubGlobal("normalizeTimezone", (value: string) => value || "UTC");
    vi.stubGlobal("setTenantTimezone", vi.fn());
    vi.stubGlobal(
      "resolveApiErrorMessage",
      (_error: unknown, fallback: string) => fallback,
    );
  });

  it("shows success toast after successful settings save", async () => {
    const wrapper = mount(AdminSettingsPage, {
      shallow: true,
      global: {
        stubs: {
          NuxtLink: true,
        },
      },
    });

    await flushPromises();

    const orgNameInput = wrapper.get("#org-name");
    await orgNameInput.setValue("Audita Updated");

    const saveButton = wrapper
      .findAll("button")
      .find((button) => button.text().includes("Save Changes"));

    expect(saveButton).toBeTruthy();
    await saveButton!.trigger("click");
    await flushPromises();

    expect(apiMock).toHaveBeenCalledWith(
      "/api/v1/settings",
      expect.objectContaining({ method: "PATCH" }),
    );
    expect(toastSuccess).toHaveBeenCalledWith("Settings saved successfully.");
    expect(toastError).not.toHaveBeenCalled();
  });

  it("shows error toast and no success toast when settings save fails", async () => {
    failNextPatch = true;

    const wrapper = mount(AdminSettingsPage, {
      shallow: true,
      global: {
        stubs: {
          NuxtLink: true,
        },
      },
    });

    await flushPromises();

    const orgNameInput = wrapper.get("#org-name");
    await orgNameInput.setValue("Audita Updated Again");

    const saveButton = wrapper
      .findAll("button")
      .find((button) => button.text().includes("Save Changes"));

    expect(saveButton).toBeTruthy();
    await saveButton!.trigger("click");
    await flushPromises();

    expect(toastError).toHaveBeenCalledWith(
      "Failed to save organization settings.",
    );
    expect(toastSuccess).not.toHaveBeenCalled();
  });
});
