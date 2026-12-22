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

export type Timing = "early" | "late" | "dedicated" | "missed"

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

  const grades = punches.map<Timing | null>((punch, index) => {
    const milestone = milestones.find((item) => item.scheduleIndex === index)
    if (!milestone) return null
    switch (statuses?.[index]) {
      case "EARLY":
        return "early"
      case "LATE":
        return "late"
      case "DEDICATED":
        return "dedicated"
      case "MISSED":
        return "missed"
    }
    if (!punch && now < opensAt(milestone)) return null
    const delta = (punch ? seconds(punch) : now) - milestone.at
    if (milestone.label === "shiftStart" || milestone.label === "lunchEnd") {
      if (!punch && delta > windowSeconds) return "missed"
      return delta <= 0 ? "early" : "late"
    }
    if (delta < 0) return "early"
    return delta <= windowSeconds ? "dedicated" : "late"
  })

  return {
    label: currentShiftLabel(shift, now, windowSeconds),
    grades,
  } as const
}

function currentShiftLabel(
  shift: ShiftTimes,
  now: number,
  windowSeconds: number
) {
  const start = seconds(shift.start)
  const end = seconds(shift.end)
  if (now < start - windowSeconds) return "beforeShift"
  if (now < start) return "earlyCheckIn"
  if (now > end + windowSeconds) return "afterShift"
  if (now >= end) return "checkOutWindow"
  if (shift.breakStartTime && shift.breakEndTime) {
    const lunch = seconds(shift.breakStartTime)
    const resume = seconds(shift.breakEndTime)
    if (now >= lunch && now < resume) return "onBreak"
  }
  if (now <= start + windowSeconds) return "checkInWindow"
  if (now >= end - windowSeconds) return "endingSoon"
  return "working"
}
