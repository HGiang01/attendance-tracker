type EventTime = { seq: number; time: string }
const punchTime = new Intl.DateTimeFormat("en-GB", {
  timeZone: "Asia/Ho_Chi_Minh",
  hour: "2-digit",
  minute: "2-digit",
  second: "2-digit",
})

export type WorkMode = "OFFICE" | "BUSINESS_TRIP" | "FIELD"

export function slotCount(mode: WorkMode) {
  return mode === "FIELD" ? 4 : 2
}

export function officeStatus(events: EventTime[], mode: WorkMode = "OFFICE") {
  const slots = Array.from({ length: slotCount(mode) }, (_, index) => {
    const event = events.find((item) => item.seq === index + 1)
    return event ? punchTime.format(new Date(event.time)) : null
  })
  const last = slots.findLastIndex((value) => value !== null)
  return {
    slots,
    seq: last + 1 >= slots.length ? null : last + 2,
  } as const
}
