import {
  keepPreviousData,
  useMutation,
  useQuery,
  useQueryClient,
} from "@tanstack/react-query"
import { api } from "@/lib/axios"
import type { AssignmentOptions } from "../assignment"
import type { Page } from "./page"

type Reference = { id: string; name: string }

export const userStatuses = ["ACTIVE", "PENDING", "LOCKED"] as const

export type ManagedUser = {
  id: string
  fullName: string
  email: string
  phoneNumber: string | null
  role: "EMPLOYEE" | "FIELD_WORKER" | "MANAGER" | "ADMIN"
  status: (typeof userStatuses)[number]
  position: Reference
  positionLevel: number
  manager: Reference | null
  project: Reference
  shift: Reference
  workMode: "OFFICE" | "FIELD"
  pendingApprovals: number
  createdAt: string
}

export type UserFilters = {
  search: string
  projectId: string
  positionId: string
  status: string
  page: number
}

type UserChange =
  | { action: "lock" | "unlock" | "activate" | "reject"; id: string }
  | {
      action: "assignment"
      id: string
      data: {
        positionId: string
        managerId: string | null
        projectId: string
        shiftId: string
        workMode: string
      }
    }

const path = "/admin/users"

export function useManagedUsers(filters: UserFilters) {
  return useQuery({
    queryKey: ["admin", "users", filters],
    queryFn: async ({ signal }) => {
      const { data } = await api.get<Page<ManagedUser>>(path, {
        signal,
        params: {
          ...filters,
          projectId: filters.projectId || undefined,
          positionId: filters.positionId || undefined,
          status: filters.status || undefined,
        },
      })
      return data
    },
    placeholderData: keepPreviousData,
    retry: false,
  })
}

// Signup needs the same positions, active managers, projects and shifts.
export function useAssignmentOptions() {
  return useQuery({
    queryKey: ["signup-options"],
    queryFn: async ({ signal }) =>
      (await api.get<AssignmentOptions>("/auth/signup-options", { signal }))
        .data,
    retry: false,
  })
}

export function useChangeUser() {
  const client = useQueryClient()
  return useMutation({
    mutationFn: async (change: UserChange) => {
      const url = `${path}/${change.id}/${change.action}`
      if (change.action === "assignment") await api.put(url, change.data)
      else await api.patch(url)
    },
    retry: false,
    onSettled: () =>
      Promise.all([
        client.invalidateQueries({ queryKey: ["admin", "users"] }),
        client.invalidateQueries({ queryKey: ["signup-options"] }),
      ]),
  })
}
