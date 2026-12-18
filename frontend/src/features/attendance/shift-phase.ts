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
  slot: number | null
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
  punches: (string | null)[]
) {
  const now = seconds(clock)
  const field = mode === "FIELD"
  const milestones: Milestone[] = [
    { at: seconds(shift.start), label: "shiftStart", slot: 0 },
  ]
  if (shift.breakStartTime && shift.breakEndTime) {
    milestones.push(
      {
        at: seconds(shift.breakStartTime),
        label: "lunchStart",
        slot: field ? 1 : null,
      },
      {
        at: seconds(shift.breakEndTime),
        label: "lunchEnd",
        slot: field ? 2 : null,
      }
    )
  }
  milestones.push({
    at: seconds(shift.end),
    label: "shiftEnd",
    slot: field ? 3 : 1,
  })

  const grades = punches.map((punch, index) => {
    const milestone = milestones.find((item) => item.slot === index)
    if (!milestone) return null
    const delta = (punch ? seconds(punch) : now) - milestone.at
    return !punch && delta < -windowSeconds ? null : timing(delta)
  })

  // The next milestone takes over exactly 30 minutes before its scheduled time.
  const active = milestones.findLast((item) => now >= item.at - windowSeconds)
  if (!active) return { label: "beforeShift" as const, grade: null, grades }
  if (active.slot === null) {
    const before = now < active.at
    const label =
      active.label === "lunchStart"
        ? before
          ? "breakSoon"
          : "onBreak"
        : before
          ? "resumeSoon"
          : "working"
    return { label, grade: null, grades } as const
  }
  return { label: active.label, grade: grades[active.slot], grades } as const
}
