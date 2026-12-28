import type { Form } from "@/lib/form-categories"

export type Decision = {
  level: number
  approver: string
  status: "PENDING" | "APPROVED" | "REJECTED"
}

const prefixes: Record<Form["type"], string> = {
  LEAVE: "NP",
  LATE_EARLY: "DM",
  ATTENDANCE_ADJUSTMENT: "CN",
  BUSINESS_TRIP: "CT",
  FIELD: "NN",
  OVERTIME: "OT",
}

// The schema has no request number, so both sides see the end of the request ID.
export function requestCode(type: Form["type"], id: string) {
  return `${prefixes[type]}-${id.slice(-6).toUpperCase()}`
}

export function currentLevel(approvals: Decision[]) {
  return Math.min(
    ...approvals
      .filter(({ status }) => status === "PENDING")
      .map(({ level }) => level)
  )
}

export const approvedStyle = "bg-emerald-700 text-white"
export const rejectedStyle = "bg-red-700 text-white"

export function waitingStyle(level: number) {
  return level === 1
    ? "bg-amber-700 text-white"
    : "bg-primary text-primary-foreground"
}

export function vietnamDate(value: string) {
  return new Date(value).toLocaleDateString("en-GB", {
    timeZone: "Asia/Ho_Chi_Minh",
  })
}

function vietnamClock(value: string) {
  return new Date(value).toLocaleTimeString("en-GB", {
    timeZone: "Asia/Ho_Chi_Minh",
    hour: "2-digit",
    minute: "2-digit",
  })
}

export function requestPeriod(startAt: string, endAt: string) {
  const start = vietnamDate(startAt)
  // Whole-day requests end at midnight after their last day.
  const wholeDays =
    vietnamClock(startAt) === "00:00" && vietnamClock(endAt) === "00:00"
  const end = vietnamDate(
    wholeDays ? new Date(Date.parse(endAt) - 1).toISOString() : endAt
  )
  if (wholeDays && start === end) return start
  return start === end
    ? `${start} • ${vietnamClock(startAt)}–${vietnamClock(endAt)}`
    : `${start} – ${end}`
}
