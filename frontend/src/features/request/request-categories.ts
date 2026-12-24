import {
  CalendarOff,
  ClockAlert,
  FilePenLine,
  MapPin,
  Plane,
  Timer,
  UserCheck,
} from "lucide-react"

import { api } from "@/lib/axios"
import { formCategories } from "@/lib/form-categories"
import { useQuery, useQueryClient } from "@tanstack/react-query"

const attendance = [
  { key: "leave", icon: CalendarOff },
  { key: "lateEarly", icon: ClockAlert },
  { key: "correction", icon: FilePenLine },
  { key: "overtime", icon: Timer },
] as const

const assignments = [
  { key: "field", icon: MapPin },
  { key: "travel", icon: Plane },
] as const

type Approval = {
  id: string
  type: string
  requester: string
  category: string
  startAt: string
  endAt: string
  reason: string | null
  evidenceUrls: string[]
}

export function useCachedApprovalCount(managerId: string) {
  return useQueryClient().getQueryData<Approval[]>(["approvals", managerId])
    ?.length
}

export function useApprovals(managerId: string) {
  return useQuery({
    queryKey: ["approvals", managerId],
    queryFn: async () => (await api.get<Approval[]>("/approvals")).data,
    enabled: !!managerId,
  })
}

export function useRequestCategories(managerId: string, count?: number) {
  const { data } = useApprovals(managerId)
  function withCount<T extends { key: string }>(item: T) {
    const type = formCategories.find((t) => t.key === item.key)?.type
    return { ...item, count: data?.filter((a) => a.type === type).length }
  }
  return {
    groups: [
      { name: "attendance", categories: attendance.map(withCount) },
      {
        name: "assignments",
        categories: [
          ...assignments.map(withCount),
          { key: "activation", icon: UserCheck, count },
        ],
      },
    ] as const,
  }
}
