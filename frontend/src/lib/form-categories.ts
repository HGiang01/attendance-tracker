export const formCategories = [
  { key: "leave", code: "LEAVE" },
  { key: "lateEarly", code: "LATE_EARLY" },
  { key: "correction", code: "ATTENDANCE_ADJUSTMENT" },
  { key: "travel", code: "BUSINESS_TRIP" },
  { key: "field", code: "FIELD" },
  { key: "overtime", code: "OVERTIME" },
] as const

export type Form = {
  id: string
  code: string
  name: string
  subName: string
  configured: boolean
  workflowName: string | null
}
