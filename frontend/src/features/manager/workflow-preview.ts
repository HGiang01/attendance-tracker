export const workflowTypes = [
  {
    key: "leave",
    unit: "days",
    reasons: ["annual", "sick", "personal", "unpaid"],
  },
  { key: "lateEarly", unit: "times", reasons: ["late", "early", "outside"] },
  { key: "correction", unit: "days", reasons: ["checkIn", "checkOut", "gps"] },
  { key: "travel", unit: "days", reasons: ["sameDay", "multiDay", "away"] },
  { key: "field", unit: "days", reasons: ["survey", "maintenance"] },
  {
    key: "overtime",
    unit: "hours",
    reasons: ["weekday", "weekend", "holiday"],
  },
] as const

export const operators = { lte: "≤", lt: "<", eq: "=", gt: ">", gte: "≥" }
export const approvers = ["manager", "hr", "deputy", "chairman"] as const

export type WorkflowType = (typeof workflowTypes)[number]
export type WorkflowStep = {
  operator: keyof typeof operators
  value: string
  ruleType: "time" | "count"
  approver: (typeof approvers)[number]
}

export function defaultStep(
  ruleType: WorkflowStep["ruleType"] = "time"
): WorkflowStep {
  return { operator: "lte", value: "1", ruleType, approver: "manager" }
}

function sampleSteps(reason: string): WorkflowStep[] {
  const first = defaultStep(
    ["late", "early", "outside"].includes(reason) ? "count" : "time"
  )
  const next: WorkflowStep = {
    ...first,
    operator: "gt",
    approver: "chairman",
  }
  switch (reason) {
    case "annual":
      return [first, next]
    case "sick":
      return [
        { ...first, value: "2" },
        { ...next, value: "2", approver: "hr" },
      ]
    case "late":
      return [{ ...first, value: "3" }]
    case "checkIn":
      return [
        { ...first, operator: "gte" },
        { ...next, ruleType: "count", value: "2" },
      ]
    case "sameDay":
      return [
        { ...first, value: "3" },
        { ...next, value: "3" },
      ]
    case "survey":
      return [{ ...first, value: "5" }]
    case "weekday":
      return [
        { ...first, value: "4" },
        { ...next, value: "4" },
      ]
    default:
      return [first]
  }
}

export function loadPreview(reason: string): WorkflowStep[] {
  try {
    const saved = sessionStorage.getItem("workflow-preview:" + reason)
    if (saved) {
      const steps: WorkflowStep[] = JSON.parse(saved)
      // Older local drafts used a forwarding toggle instead of a rule type.
      const fallback = sampleSteps(reason)[0].ruleType
      if (steps.length)
        return steps.map(({ operator, value, approver, ruleType }) => ({
          operator,
          value,
          approver,
          ruleType: ruleType ?? fallback,
        }))
    }
  } catch {
    // Keep the editor usable when browser storage is unavailable.
  }
  return sampleSteps(reason)
}

export function ruleUnit(type: WorkflowType, step: WorkflowStep) {
  if (step.ruleType === "count") return "times"
  return type.key === "lateEarly" ? "minutes" : type.unit
}
