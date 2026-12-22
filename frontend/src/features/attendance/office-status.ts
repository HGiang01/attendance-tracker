const punchTime = new Intl.DateTimeFormat("en-GB", {
  timeZone: "Asia/Ho_Chi_Minh",
  hour: "2-digit",
  minute: "2-digit",
  second: "2-digit",
})

export type WorkMode = "OFFICE" | "BUSINESS_TRIP" | "FIELD"

export type Schedule = {
  workMode: WorkMode
  scheduledTime: string
  eventType: "CHECK_IN" | "CHECK_OUT"
  status: "WAITING" | "DEDICATED" | "EARLY" | "LATE" | "MISSED"
  event: { time: string; photoUrl?: string | null } | null
}

export function officeStatus(
  schedules: Schedule[],
  now: Date,
  windowMinutes = 30
) {
  const punchTimes = schedules.map(({ event }) =>
    event ? punchTime.format(new Date(event.time)) : null
  )
  const windowMs = windowMinutes * 60_000
  const time = now.getTime()
  // Match the server's latest open milestone, even if an earlier punch was missed.
  let activeScheduleIndex = 0
  for (let index = 1; index < schedules.length; index++) {
    const slot = schedules[index]
    const offset = slot.workMode === "OFFICE" ? 0 : windowMs
    if (time >= Date.parse(slot.scheduledTime) - offset)
      activeScheduleIndex = index
  }

  const active = schedules[activeScheduleIndex]
  const canRecord =
    active?.status === "WAITING" &&
    !active.event &&
    (active.eventType === "CHECK_OUT" ||
      Math.abs(time - Date.parse(active.scheduledTime)) <= windowMs)
  return { punchTimes, activeScheduleIndex, canRecord }
}
