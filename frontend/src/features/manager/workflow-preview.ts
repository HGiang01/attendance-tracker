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
  forward: boolean
  approver: (typeof approvers)[number]
}

export function defaultStep(): WorkflowStep {
  return { operator: "lte", value: "1", forward: false, approver: "manager" }
}

function sampleSteps(reason: string): WorkflowStep[] {
  const first = defaultStep()
  const next: WorkflowStep = {
    ...first,
    operator: "gt",
    forward: true,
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
        { ...first, operator: "gte", forward: true },
        { ...next, value: "2" },
      ]
    case "sameDay":
      return [
        { ...first, value: "3", forward: true },
        { ...next, value: "3" },
      ]
    case "survey":
      return [{ ...first, value: "5" }]
    case "weekday":
      return [
        { ...first, value: "4", forward: true },
        { ...next, value: "4" },
      ]
    default:
      return [first]
  }
}

export function loadPreview(reason: string): WorkflowStep[] {
  try {
    const saved = sessionStorage.getItem("workflow-preview:" + reason)
    if (saved) return JSON.parse(saved)
  } catch {
    // Keep the editor usable when browser storage is unavailable.
  }
  return sampleSteps(reason)
}
