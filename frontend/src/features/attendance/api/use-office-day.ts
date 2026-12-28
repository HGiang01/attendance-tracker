import {
  queryOptions,
  useMutation,
  useQuery,
  useQueryClient,
} from "@tanstack/react-query"
import { api, isAxiosError } from "@/lib/axios"
import type { Point } from "../location"
import type { ShiftTimes } from "../shift-phase"
import type { Schedule, WorkMode } from "../office-status"

export type DayStatus =
  "PENDING" | "IN_PROGRESS" | "INCOMPLETE" | "COMPLETED" | "LEAVE"

type Day = ShiftTimes & {
  status: DayStatus
  workedMinutes: number
  date: string
  workMode: WorkMode
  project: string
  shift: string
  workingDays: number[]
  schedules: Schedule[]
}
const path = "/attendance/me"

export function consentRequired(error: unknown) {
  return (
    isAxiosError(error) &&
    error.response?.data?.errorCode === "LOCATION_PHOTO_CONSENT_REQUIRED"
  )
}

export function attendanceDayOptions(userId: string, date: string) {
  return queryOptions({
    queryKey: ["attendance", userId, date],
    queryFn: async ({ signal }) =>
      (await api.get<Day>(`${path}/days/${date}`, { signal })).data,
    retry: false,
    refetchOnWindowFocus: false,
    gcTime: 0,
  })
}

export function useOfficeDay(userId: string, date: string) {
  const client = useQueryClient()
  const options = attendanceDayOptions(userId, date)
  const { queryKey } = options
  const day = useQuery(options)
  const recordAttendance = useMutation({
    gcTime: 0,
    mutationFn: async ({
      latitude,
      longitude,
      photo,
    }: Point & { photo?: Blob }) => {
      const body = new FormData()
      body.set("latitude", String(latitude))
      body.set("longitude", String(longitude))
      if (photo) body.set("file", photo, "attendance.jpg")
      return (await api.post<Day>(path, body)).data
    },
    onMutate: () => client.cancelQueries({ queryKey }),
    onSuccess: async (data) => {
      await client.cancelQueries({ queryKey })
      client.setQueryData(queryKey, data)
    },
    onError: (error) => {
      // The consent version may have been raised since this page loaded.
      if (consentRequired(error))
        void client.invalidateQueries({ queryKey: ["consents"] })
      return client.invalidateQueries({ queryKey })
    },
  })
  return { day, recordAttendance }
}
