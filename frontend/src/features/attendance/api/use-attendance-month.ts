import { useQuery } from "@tanstack/react-query"
import { api } from "@/lib/axios"
import type { DayStatus } from "./use-office-day"
import type { WorkMode } from "../office-status"

export type DaySummary = {
  date: string
  status: DayStatus
  workedHours: number
  workMode: WorkMode | "OVERTIME" | null
}

export function useAttendanceMonth(userId: string, month: string) {
  return useQuery({
    queryKey: ["attendance", userId, "month", month],
    queryFn: async ({ signal }) => {
      const { data } = await api.get<{ days: DaySummary[] }>(
        `/attendance/me/months/${month}`,
        { signal }
      )
      return data.days
    },
    retry: false,
    refetchOnWindowFocus: false,
    gcTime: 0,
  })
}
