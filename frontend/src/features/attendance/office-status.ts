const punchTime = new Intl.DateTimeFormat("en-GB", {
  timeZone: "Asia/Ho_Chi_Minh",
  hour: "2-digit",
  minute: "2-digit",
  second: "2-digit",
})

export type WorkMode = "OFFICE" | "BUSINESS_TRIP" | "FIELD" | "OVERTIME"

export type Schedule = {
  workMode: WorkMode
  scheduledTime: string
  // Includes approved absences. Null when they cover the whole punch pair.
  expectedTime: string | null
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
  const expected = (slot: Schedule) =>
    Date.parse(slot.expectedTime ?? slot.scheduledTime)
  const isOpen = (slot: Schedule) => {
    if (slot.eventType === "CHECK_IN")
      return time >= Date.parse(slot.scheduledTime) - windowMs
    return time >= expected(slot) - (slot.workMode === "OFFICE" ? 0 : windowMs)
  }
  const isRecordable = (slot?: Schedule) =>
    slot?.status === "WAITING" &&
    !slot.event &&
    isOpen(slot) &&
    (slot.eventType === "CHECK_OUT" || time <= expected(slot) + windowMs)
  // Match the server's latest open milestone, even if an earlier punch was missed.
  const latest = (slots: Schedule[]) =>
    slots.findLast((slot) => isOpen(slot)) ?? slots[0]

  const required = schedules.filter((slot) => slot.expectedTime !== null)
  const regular = required.filter((slot) => slot.workMode !== "OVERTIME")
  const overtime = latest(
    required.filter((slot) => slot.workMode === "OVERTIME")
  )
  let active = latest(regular)
  if (
    overtime &&
    !isRecordable(active) &&
    (isRecordable(overtime) || !regular.length || regular.at(-1)?.event)
  )
    active = overtime

  return {
    punchTimes,
    activeScheduleIndex: Math.max(0, schedules.indexOf(active)),
    canRecord: isRecordable(active),
    finished: !required.length || !!required.at(-1)?.event,
  }
}
