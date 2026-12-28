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
import { formCategories, type Form } from "@/lib/form-categories"
import { useQuery } from "@tanstack/react-query"
import type { Decision } from "./request-display"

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

export type Approval = {
  id: string
  type: Form["type"]
  requester: string
  position: string
  category: string
  startAt: string
  endAt: string
  reason: string | null
  project: string | null
  location: string | null
  attachmentUrls: string[]
  approvals: Decision[]
}

export function useApprovals(managerId: string) {
  return useQuery({
    queryKey: ["approvals", managerId],
    queryFn: async () =>
      (await api.get<Approval[]>("/requests/approvals")).data,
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
