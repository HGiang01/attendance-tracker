import { useMutation, useQueryClient } from "@tanstack/react-query"
import { api } from "@/lib/axios"
import {
  attendanceSettingsOptions,
  type AttendanceSettings,
} from "@/lib/use-attendance-settings"

export function useUpdateSettings() {
  const client = useQueryClient()
  return useMutation({
    mutationFn: async (settings: AttendanceSettings) =>
      (
        await api.put<AttendanceSettings>(
          "/admin/attendance-settings",
          settings
        )
      ).data,
    retry: false,
    onSuccess: (saved) =>
      client.setQueryData(attendanceSettingsOptions.queryKey, saved),
  })
}
