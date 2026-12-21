import { lazy } from "react"

export { AttendanceCalendar } from "./components/attendance-calendar"
export { OfficeAttendance } from "./components/office-attendance"

export const AttendanceMonthSummary = lazy(
  () => import("./components/attendance-month-summary")
)
