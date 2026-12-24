import { api } from "@/lib/axios"

export type DurationUnit = "hours" | "minutes" | "days"
const workflowDayHours = 24

export type WorkflowStep = {
  stepType: "COUNT" | "DURATION" | "LEVEL"
  compareOperator: string | null
  threshold: number | string | null
  approvalLevel: number
  durationUnit?: DurationUnit
}
export type WorkflowConfig = {
  workflowId: string | null
  name: string
  rules: WorkflowStep[]
}

function minutesFromHours(hours: number) {
  const minutes = hours * 60
  const whole = Math.round(minutes)
  // Restore whole minutes after the database rounded hours to six decimals.
  return Number((whole / 60).toFixed(6)) === hours
    ? whole
    : Number(minutes.toFixed(6))
}

export function toHours(value: number, unit: DurationUnit = "hours") {
  if (unit === "minutes") return Number((value / 60).toFixed(6))
  if (unit === "days") return Number((value * workflowDayHours).toFixed(6))
  return value
}

export function fromHours(hours: number, unit: DurationUnit) {
  if (unit === "minutes") return minutesFromHours(hours)
  if (unit === "days") return Number((hours / workflowDayHours).toFixed(9))
  return hours
}

function toStoredRule({ durationUnit, ...rule }: WorkflowStep) {
  if (rule.stepType !== "DURATION") return rule
  const value = Number(String(rule.threshold).replace(",", "."))
  return {
    ...rule,
    threshold: toHours(value, durationUnit),
  }
}

function toEditableRule(rule: WorkflowStep): WorkflowStep {
  if (rule.stepType !== "DURATION") return rule
  const hours = Number(rule.threshold)
  if (hours > 0 && hours % workflowDayHours === 0) {
    return {
      ...rule,
      threshold: fromHours(hours, "days"),
      durationUnit: "days",
    }
  }
  const minutes = minutesFromHours(hours)
  if (hours > 0 && hours < 1 && Number.isInteger(minutes)) {
    return { ...rule, threshold: minutes, durationUnit: "minutes" }
  }
  return { ...rule, durationUnit: "hours" }
}

export async function workflowConfig(id: string, draft?: WorkflowConfig) {
  const url = "/workflows/" + id
  const { data } = draft
    ? await api.put<WorkflowConfig>(url, {
        ...draft,
        rules: draft.rules.map(toStoredRule),
      })
    : await api.get<WorkflowConfig>(url)
  return { ...data, rules: data.rules.map(toEditableRule) }
}
