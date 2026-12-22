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
  ranges: {
    category:
      | "earlyArrivalHours"
      | "lateArrivalHours"
      | "regularHours"
      | "breakHours"
      | "earlyDepartureHours"
      | "lateDepartureHours"
      | "overtimeHours"
    startSecond: number | null
    durationSeconds: number
  }[]
}

type SummaryRange = SummaryDay["ranges"][number]
type MinuteRange = Pick<SummaryRange, "category"> & {
  startMinute: number
  endMinute: number
}
type SummaryResponseDay = Omit<SummaryDay, "ranges"> & {
  ranges: (SummaryRange | MinuteRange)[]
}

function toSeconds(range: SummaryRange | MinuteRange): SummaryRange {
  if ("durationSeconds" in range) return range
  return {
    category: range.category,
    startSecond: range.startMinute * 60,
    durationSeconds: (range.endMinute - range.startMinute) * 60,
  }
}

export function useAttendanceMonthSummary(userId: string, month: string) {
  return useQuery({
    queryKey: ["attendance", userId, "summary", month],
    queryFn: async ({ signal }) => {
      const { data } = await api.get<{ days: SummaryResponseDay[] }>(
        `/attendance/me/months/${month}/summary`,
        { signal }
      )
      return data.days.map((day) => ({
        ...day,
        ranges: day.ranges.map(toSeconds),
      }))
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
