export const formCategories = [
  { key: "leave", type: "LEAVE" },
  { key: "lateEarly", type: "LATE_EARLY" },
  { key: "correction", type: "ATTENDANCE_ADJUSTMENT" },
  { key: "travel", type: "BUSINESS_TRIP" },
  { key: "field", type: "FIELD" },
  { key: "overtime", type: "OVERTIME" },
] as const

export type Form = {
  id: string
  type: (typeof formCategories)[number]["type"]
  name: string
  configured: boolean
}

export function formTypeKey(type: Form["type"]) {
  return formCategories.find((item) => item.type === type)!.key
}
