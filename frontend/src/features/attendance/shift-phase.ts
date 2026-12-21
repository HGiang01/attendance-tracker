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

type Milestone = {
  at: number
  label: "shiftStart" | "lunchStart" | "lunchEnd" | "shiftEnd"
  scheduleIndex: number | null
}

function timing(delta: number, windowSeconds: number) {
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
  statuses?: string[],
  windowMinutes = 30
) {
  const windowSeconds = windowMinutes * 60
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

  const grades = punches.map<Timing | "missed" | null>((punch, index) => {
    const milestone = milestones.find((item) => item.scheduleIndex === index)
    if (!milestone) return null
    if (mode === "OFFICE") {
      if (statuses?.[index] === "ON_TIME") return "onTime" as const
      if (statuses?.[index] === "EARLY") return "early" as const
      if (statuses?.[index] === "LATE") return "late" as const
      if (statuses?.[index] === "MISSED") return "missed" as const
    }
    const delta = (punch ? seconds(punch) : now) - milestone.at
    if (mode === "OFFICE") {
      if (milestone.label === "shiftStart") {
        if (!punch && (delta < -2 * windowSeconds || now >= seconds(shift.end)))
          return null
        if (delta < -windowSeconds) return "early" as const
        return delta <= 0 ? "onTime" as const : "late" as const
      }
      if (delta >= 0) {
        return delta <= windowSeconds ? "onTime" as const : "late" as const
      }
    }
    return !punch && now < opensAt(milestone)
      ? null
      : timing(delta, windowSeconds)
  })

  const activeMilestone = milestones.findLast((item) => now >= opensAt(item))
  if (!activeMilestone)
    return {
      label: "beforeShift" as const,
      grade: mode === "OFFICE" ? grades[0] : null,
      grades,
    } as const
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
