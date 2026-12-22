import type { SummaryDay } from "./api/use-attendance-month"
import type { Schedule } from "./office-status"

import type { Timing } from "./shift-phase"

export const attendanceColors = {
  earlyArrivalHours: "var(--color-cyan-500)",
  lateArrivalHours: "var(--color-orange-500)",
  regularHours: "var(--sidebar-primary)",
  breakHours: "var(--color-gray-400)",
  earlyDepartureHours: "var(--color-yellow-400)",
  dedicatedHours: "var(--color-pink-400)",
  lateDepartureHours: "var(--color-violet-500)",
  overtimeHours: "var(--color-emerald-500)",
} satisfies Record<SummaryDay["ranges"][number]["category"], string>

const punchCategories = {
  CHECK_IN: { EARLY: "earlyArrivalHours", LATE: "lateArrivalHours" },
  CHECK_OUT: { EARLY: "earlyDepartureHours", LATE: "lateDepartureHours" },
} as const

const otherGrades = {
  WAITING: { label: "calendar.waiting", color: "var(--muted-foreground)" },
  DEDICATED: {
    label: "summary.dedicatedHours",
    color: attendanceColors.dedicatedHours,
  },
  MISSED: { label: "missed", color: "var(--destructive)" },
} as const

export function punchGrade({
  eventType,
  status,
}: Pick<Schedule, "eventType" | "status">) {
  if (status === "EARLY" || status === "LATE") {
    const category = punchCategories[eventType][status]
    return {
      label: `summary.${category}` as const,
      color: attendanceColors[category],
    }
  }
  return otherGrades[status]
}

const timingStatus = {
  early: "EARLY",
  late: "LATE",
  dedicated: "DEDICATED",
  missed: "MISSED",
} as const

export function timingGrade(
  eventType: Schedule["eventType"],
  timing: Timing | null
) {
  return timing ? punchGrade({ eventType, status: timingStatus[timing] }) : null
}
