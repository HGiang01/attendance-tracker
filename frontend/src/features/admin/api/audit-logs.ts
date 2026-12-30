import { keepPreviousData, useQuery } from "@tanstack/react-query"
import { api } from "@/lib/axios"
import type { Page } from "./page"

export const auditActions = [
  "USER_APPROVED",
  "USER_REJECTED",
  "USER_LOCKED",
  "USER_UNLOCKED",
  "USER_ASSIGNMENT_UPDATED",
  "POSITION_CREATED",
  "POSITION_UPDATED",
  "POSITION_DELETED",
  "REQUEST_APPROVED",
  "REQUEST_REJECTED",
  "REQUEST_DELETED",
  "FORM_CREATED",
  "FORM_UPDATED",
  "FORM_DELETED",
  "WORKFLOW_UPDATED",
  "PROJECT_CREATED",
  "PROJECT_UPDATED",
  "PROJECT_DELETED",
  "SETTINGS_UPDATED",
  "MONTH_DATA_DELETED",
] as const

type AuditLog = {
  id: string
  createdAt: string
  actorName: string
  action: (typeof auditActions)[number]
  targetName: string
  oldValues: Record<string, string>
  newValues: Record<string, string>
}

export type AuditFilters = {
  search: string
  action: string
  from?: string
  to?: string
  page: number
}

export function useAuditLogs(filters: AuditFilters) {
  return useQuery({
    queryKey: ["admin", "audit-logs", filters],
    queryFn: async ({ signal }) => {
      const { data } = await api.get<Page<AuditLog>>("/admin/audit-logs", {
        signal,
        params: { ...filters, action: filters.action || undefined },
      })
      return data
    },
    placeholderData: keepPreviousData,
    refetchOnMount: "always",
    retry: false,
  })
}
