import { describe, expect, it } from "vitest";
import { buildActivitySummary } from "~/composables/activitySummary";
import type { ActivityEntry } from "~/types";

function entry(
  actionType: string,
  payload: Record<string, unknown>,
): ActivityEntry {
  return {
    id: "evt-1",
    actorId: null,
    actorEmail: null,
    actorFullName: null,
    actionType,
    payload,
    createdAt: new Date().toISOString(),
  };
}

describe("buildActivitySummary", () => {
  it("prefers explicit reason payload", () => {
    const result = buildActivitySummary(
      entry("CR_APPROVER_ADDED", { reason: "Manual override" }),
    );

    expect(result).toBe("Manual override");
  });

  it("formats approver-added actions", () => {
    const result = buildActivitySummary(entry("CR_APPROVER_ADDED", {}));

    expect(result).toBe("Added approver.");
  });

  it("formats group add with count", () => {
    const result = buildActivitySummary(
      entry("CR_APPROVER_GROUP_ADDED", { count: 2 }),
    );

    expect(result).toBe("Added 2 approvers from group.");
  });

  it("formats requirement change to optional", () => {
    const result = buildActivitySummary(
      entry("CR_APPROVER_REQUIREMENT_CHANGED", { isRequired: false }),
    );

    expect(result).toBe("Marked approver as optional.");
  });

  it("formats reorder count", () => {
    const result = buildActivitySummary(
      entry("CR_APPROVERS_REORDERED", { count: 1 }),
    );

    expect(result).toBe("Reordered 1 approver.");
  });

  it("returns null for unsupported action with no known payload", () => {
    const result = buildActivitySummary(entry("CR_UPDATED", {}));

    expect(result).toBeNull();
  });

  it("formats UAT_CREATED with reason", () => {
    const result = buildActivitySummary(
      entry("UAT_CREATED", { reason: "UAT plan initiated" }),
    );

    expect(result).toBe("UAT plan initiated");
  });

  it("formats UAT_PROMOTED with reason", () => {
    const result = buildActivitySummary(
      entry("UAT_PROMOTED", {
        reason: "UAT passed, promoting to deployment",
      }),
    );

    expect(result).toBe("UAT passed, promoting to deployment");
  });

  it("formats DEPLOYMENT_CREATED with reason", () => {
    const result = buildActivitySummary(
      entry("DEPLOYMENT_CREATED", {
        reason: "Deployment initiated after UAT promotion",
      }),
    );

    expect(result).toBe("Deployment initiated after UAT promotion");
  });

  it("formats CR_COMPLETED with reason", () => {
    const result = buildActivitySummary(
      entry("CR_COMPLETED", { reason: "All steps verified" }),
    );

    expect(result).toBe("All steps verified");
  });

  it("returns null for UAT_CREATED without reason or known payload shape", () => {
    const result = buildActivitySummary(entry("UAT_CREATED", {}));

    expect(result).toBeNull();
  });

  it("returns null for DEPLOYMENT_CREATED without reason", () => {
    const result = buildActivitySummary(entry("DEPLOYMENT_CREATED", {}));

    expect(result).toBeNull();
  });

  it("formats CR_LINKED with reason", () => {
    const result = buildActivitySummary(
      entry("CR_LINKED", { reason: "Linked to related request" }),
    );

    expect(result).toBe("Linked to related request");
  });
});
