export type ApprovalTypeValue = "LINEAR" | "NON_LINEAR";
export type WorkflowModeValue = "APPROVAL_ONLY" | "DELIVERY_PIPELINE";

const approvalTypeLabels: Record<ApprovalTypeValue, string> = {
  LINEAR: "Linear",
  NON_LINEAR: "Freeform",
};

const workflowModeLabels: Record<WorkflowModeValue, string> = {
  APPROVAL_ONLY: "Approval Only",
  DELIVERY_PIPELINE: "Delivery Pipeline",
};

export function approvalTypeLabel(value: ApprovalTypeValue | null | undefined) {
  return value ? approvalTypeLabels[value] : "—";
}

export function workflowModeLabel(value: WorkflowModeValue | null | undefined) {
  return value ? workflowModeLabels[value] : "—";
}

export function enumLabel(value: string | null | undefined) {
  if (!value) {
    return "—";
  }
  return value
    .toLowerCase()
    .split("_")
    .map((part) => part.charAt(0).toUpperCase() + part.slice(1))
    .join(" ");
}
