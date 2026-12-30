import { queryOptions, useQuery } from "@tanstack/react-query"
import { api } from "@/lib/axios"

export type AttendanceSettings = {
  officeRadiusMeters: number
  graceWindowMinutes: number
  punchWindowMinutes: number
}

export const attendanceSettingsOptions = queryOptions({
  queryKey: ["attendance-settings"],
  queryFn: async ({ signal }) =>
    (await api.get<AttendanceSettings>("/attendance/settings", { signal }))
      .data,
})

export function useAttendanceSettings() {
  return useQuery(attendanceSettingsOptions)
}
