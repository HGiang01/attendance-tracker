import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query"
import { api } from "@/lib/axios"

type Usage = { files: number; bytes: number }
type StorageUsage = {
  months: { month: string; attendance: Usage; requests: Usage }[]
  unknown: Usage
}
type MonthData = {
  workDays: number
  schedules: number
  events: number
  requests: number
  pendingRequests: number
  approvals: number
  files: number
}
type RemainingFiles = {
  remaining: number
  failed: { objectKey: string; error: string }[]
}

const path = "/admin/month-data"
const filesKey = ["admin", "files"]

export function useStorageUsage() {
  return useQuery({
    queryKey: ["admin", "storage"],
    queryFn: async ({ signal }) =>
      (await api.get<StorageUsage>(path + "/storage", { signal })).data,
    // Every call lists the whole storage bucket.
    refetchOnWindowFocus: false,
    retry: false,
  })
}

export function useMonthData(month: string) {
  return useQuery({
    queryKey: ["admin", "month-data", month],
    queryFn: async ({ signal }) =>
      (await api.get<MonthData>(`${path}/months/${month}`, { signal })).data,
    refetchOnMount: "always",
    retry: false,
  })
}

export function useDeleteMonthData() {
  const client = useQueryClient()
  return useMutation({
    mutationFn: async (change: { month: string; confirmation: string }) => {
      await api.delete(`${path}/months/${change.month}`, {
        params: { confirmation: change.confirmation },
      })
    },
    retry: false,
    onSettled: () => client.invalidateQueries({ queryKey: ["admin"] }),
  })
}

export function useRemainingFiles() {
  return useQuery({
    queryKey: filesKey,
    queryFn: async ({ signal }) =>
      (await api.get<RemainingFiles>(path + "/files", { signal })).data,
    // Files are deleted in the background. Failed ones wait for a retry.
    refetchInterval: ({ state: { data } }) =>
      data && data.remaining > data.failed.length ? 3000 : false,
    retry: false,
  })
}

export function useRetryFiles() {
  const client = useQueryClient()
  return useMutation({
    mutationFn: async () => {
      await api.post(path + "/files/retry")
      // Give the background run a moment before reading its result.
      await new Promise((resolve) => setTimeout(resolve, 2000))
    },
    retry: false,
    onSettled: () => client.invalidateQueries({ queryKey: filesKey }),
  })
}
