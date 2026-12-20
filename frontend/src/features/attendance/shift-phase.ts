import type { WorkMode } from "./office-status"

export type ShiftTimes = {
  start: string
  end: string
  breakStartTime?: string | null
  breakEndTime?: string | null
}

function seconds(time: string) {
  const [hours, minutes, second = 0] = time.split(":").map(Number)
  return hours * 3600 + minutes * 60 + second
}

const windowSeconds = 30 * 60
type Milestone = {
  at: number
  label: "shiftStart" | "lunchStart" | "lunchEnd" | "shiftEnd"
  scheduleIndex: number | null
}

function timing(delta: number) {
  if (delta < -windowSeconds) return "early"
  if (delta <= 0) return "onTime"
  return delta <= windowSeconds ? "late" : "overdue"
}

export type Timing = ReturnType<typeof timing>

// All times are Vietnam wall-clock times. A recorded punch keeps its original grade.
export function shiftPhase(
  shift: ShiftTimes,
  clock: string,
  mode: WorkMode,
  punches: (string | null)[],
  statuses?: string[]
) {
  const now = seconds(clock)
  const field = mode === "FIELD"
  const milestones: Milestone[] = [
    { at: seconds(shift.start), label: "shiftStart", scheduleIndex: 0 },
  ]
  if (shift.breakStartTime && shift.breakEndTime) {
    milestones.push(
      {
        at: seconds(shift.breakStartTime),
        label: "lunchStart",
        scheduleIndex: field ? 1 : null,
      },
      {
        at: seconds(shift.breakEndTime),
        label: "lunchEnd",
        scheduleIndex: field ? 2 : null,
      }
    )
  }
  milestones.push({
    at: seconds(shift.end),
    label: "shiftEnd",
    scheduleIndex: field ? 3 : 1,
  })

  const opensAt = (milestone: Milestone) =>
    mode === "OFFICE" && milestone.label === "shiftEnd"
      ? milestone.at
      : milestone.at - windowSeconds

  const grades = punches.map((punch, index) => {
    const milestone = milestones.find((item) => item.scheduleIndex === index)
    if (!milestone) return null
    if (mode === "OFFICE") {
      if (statuses?.[index] === "ON_TIME") return "onTime" as const
      if (statuses?.[index] === "EARLY") return "early" as const
      if (statuses?.[index] === "LATE") return "late" as const
      if (statuses?.[index] === "MISSED") return "missed" as const
    }
    const delta = (punch ? seconds(punch) : now) - milestone.at
    if (mode === "OFFICE" && milestone.label === "shiftEnd" && delta >= 0) {
      return delta <= windowSeconds ? "onTime" as const : "late" as const
    }
    return !punch && now < opensAt(milestone) ? null : timing(delta)
  })

  const activeMilestone = milestones.findLast((item) => now >= opensAt(item))
  if (!activeMilestone)
    return { label: "beforeShift" as const, grade: null, grades }
  if (activeMilestone.scheduleIndex === null) {
    const before = now < activeMilestone.at
    const label =
      activeMilestone.label === "lunchStart"
        ? before
          ? "breakSoon"
          : "onBreak"
        : before
          ? "resumeSoon"
          : "working"
    return { label, grade: null, grades } as const
  }
  return {
    label: activeMilestone.label,
    grade: grades[activeMilestone.scheduleIndex],
    grades,
  } as const
}
