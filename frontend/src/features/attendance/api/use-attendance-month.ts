import { useMutation, useQuery } from "@tanstack/react-query"
import { api } from "@/lib/axios"
import type { DayStatus } from "./use-office-day"
import type { Schedule, WorkMode } from "../office-status"

export type AttendanceMonthTotals = {
  id: string
  fullName: string
  workDays: number
  overtimeHours: number
}

export type AttendanceFilters = {
  projectId?: string
  userId?: string
  dates?: string[]
  from?: string
  to?: string
}

type AttendanceOverview = {
  projects: { id: string; name: string }[]
  users: { id: string; fullName: string }[]
  totals: { userId: string; workDays: number; overtimeHours: number }[]
}

export function useAttendanceMonthTotals(
  managerId: string,
  month: string,
  filters: AttendanceFilters
) {
  return useQuery({
    queryKey: ["attendance", managerId, "overview", month, filters],
    queryFn: async ({ signal }) => {
      const params = new URLSearchParams()
      for (const date of filters.dates ?? []) params.append("dates", date)
      for (const key of ["from", "to", "projectId", "userId"] as const) {
        if (filters[key]) params.set(key, filters[key])
      }
      const { data } = await api.get<AttendanceOverview>(
        `/attendance/months/${month}`,
        { signal, params }
      )
      const names = new Map(data.users.map((user) => [user.id, user.fullName]))
      return {
        projects: data.projects,
        users: data.users,
        totals: data.totals.map(({ userId, workDays, overtimeHours }) => ({
          id: userId,
          fullName: names.get(userId) ?? userId,
          workDays,
          overtimeHours,
        })),
      }
    },
    placeholderData: (previous) => previous,
    retry: false,
    gcTime: 0,
  })
}

export function useExportAttendanceMonth() {
  return useMutation({
    mutationFn: async (month: string) => {
      const { data } = await api.get<Blob>(
        `/attendance/months/${month}/export`,
        { responseType: "blob" }
      )
      const url = URL.createObjectURL(data)
      const link = document.createElement("a")
      link.href = url
      link.download = `DiGTranVuong_BangChamCong_${month.replace("-", "_Thang")}.xlsx`
      link.click()
      // Some browsers start reading the file after the click returns.
      setTimeout(() => URL.revokeObjectURL(url), 60_000)
    },
  })
}

export type DaySummary = {
  date: string
  status: DayStatus
  workedHours: number
  workMode: WorkMode | "OVERTIME" | null
}

export type SummaryDay = {
  date: string
  status: DayStatus | null
  checkInStatus: Schedule["status"] | null
  checkOutStatus: Schedule["status"] | null
  workMode: DaySummary["workMode"]
  ranges: {
    category:
      | "earlyArrivalHours"
      | "lateArrivalHours"
      | "regularHours"
      | "breakHours"
      | "earlyDepartureHours"
      | "dedicatedHours"
      | "lateDepartureHours"
      | "overtimeHours"
    startSecond: number | null
    durationSeconds: number
  }[]
}

export type MonthSummary = {
  completedDays: number
  incompleteDays: number
  leaveDays: number
  days: SummaryDay[]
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
      const { data } = await api.get<
        Omit<MonthSummary, "days"> & { days: SummaryResponseDay[] }
      >(`/attendance/me/months/${month}/summary`, { signal })
      return {
        ...data,
        days: data.days.map((day) => ({
          ...day,
          ranges: day.ranges.map(toSeconds),
        })),
      }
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
