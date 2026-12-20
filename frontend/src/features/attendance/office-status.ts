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
  status: "WAITING" | "ON_TIME" | "EARLY" | "LATE" | "MISSED"
  event: { time: string } | null
}

export function officeStatus(schedules: Schedule[], now: Date) {
  const punchTimes = schedules.map(({ event }) =>
    event ? punchTime.format(new Date(event.time)) : null
  )
  const lastScheduleIndex = schedules.length - 1
  const isCheckOutTime =
    lastScheduleIndex > 0 &&
    now.getTime() >= Date.parse(schedules[lastScheduleIndex].scheduledTime)
  const activeScheduleIndex =
    schedules[0]?.workMode === "OFFICE"
      ? isCheckOutTime
        ? lastScheduleIndex
        : 0
      : schedules.findIndex((schedule) => schedule.status === "WAITING")
  const canRecord =
    schedules[activeScheduleIndex]?.status === "WAITING" &&
    !schedules[activeScheduleIndex].event
  return { punchTimes, activeScheduleIndex, canRecord }
}
