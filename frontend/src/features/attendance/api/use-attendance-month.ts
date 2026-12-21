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

export type SummaryDay = {
  date: string
  status: DayStatus | null
  workMode: DaySummary["workMode"]
  earlyArrivalHours: number
  lateArrivalHours: number
  regularHours: number
  breakHours: number
  earlyDepartureHours: number
  lateDepartureHours: number
  overtimeHours: number
}

export function useAttendanceMonthSummary(userId: string, month: string) {
  return useQuery({
    queryKey: ["attendance", userId, "summary", month],
    queryFn: async ({ signal }) => {
      const { data } = await api.get<{ days: SummaryDay[] }>(
        `/attendance/me/months/${month}/summary`,
        { signal }
      )
      return data.days
    },
    retry: false,
    gcTime: 0,
  })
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
