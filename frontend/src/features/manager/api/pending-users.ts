import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query"
import { api } from "@/lib/axios"

type PendingUser = {
  id: string
  createdAt: string
  personal: {
    fullName: string
    email: string
    phoneNumber: string | null
    citizenId: string
  }
  position: { id: string; name: string; level: number | null }
  manager: { id: string; fullName: string }
  work: {
    role: "EMPLOYEE" | "FIELD_WORKER" | "MANAGER" | "ADMIN"
    mode: "OFFICE" | "FIELD"
    isAttendanceRequired: boolean
  }
  project: {
    id: string
    name: string
    location: string | null
    startDate: string | null
    endDate: string | null
  }
  shift: {
    id: string
    name: string
    workingDays?: number[]
    startTime: string | null
    endTime: string | null
    breakStartTime: string | null
    breakEndTime: string | null
  }
}

type LegacyPendingUser = {
  positionId: string
  managerId: string
  projectId: string
  shiftId: string
  id: string
  fullName: string
  positionName: string
  positionLevel?: number | null
  managerName?: string | null
  defaultWorkMode: "OFFICE" | "FIELD"
  projectName?: string | null
  projectLocation?: string | null
  projectStartDate?: string | null
  projectEndDate?: string | null
  shiftName?: string | null
  shiftStartTime?: string | null
  shiftEndTime?: string | null
  shiftBreakStartTime?: string | null
  shiftBreakEndTime?: string | null
  isAttendanceRequired: boolean
  role: "EMPLOYEE" | "FIELD_WORKER" | "MANAGER" | "ADMIN"
  email: string
  citizenId: string
  phoneNumber: string | null
  createdAt: string
}

// Keep older servers usable while the grouped response rolls out.
function normalizePendingUser(
  user: PendingUser | LegacyPendingUser
): PendingUser {
  if ("personal" in user) return user
  return {
    id: user.id,
    createdAt: user.createdAt,
    personal: {
      fullName: user.fullName,
      email: user.email,
      phoneNumber: user.phoneNumber,
      citizenId: user.citizenId,
    },
    position: {
      id: user.positionId,
      name: user.positionName,
      level: user.positionLevel ?? null,
    },
    manager: { id: user.managerId, fullName: user.managerName ?? "—" },
    work: {
      role: user.role,
      mode: user.defaultWorkMode,
      isAttendanceRequired: user.isAttendanceRequired,
    },
    project: {
      id: user.projectId,
      name: user.projectName ?? "—",
      location: user.projectLocation ?? null,
      startDate: user.projectStartDate ?? null,
      endDate: user.projectEndDate ?? null,
    },
    shift: {
      id: user.shiftId,
      name: user.shiftName ?? "—",
      startTime: user.shiftStartTime ?? null,
      endTime: user.shiftEndTime ?? null,
      breakStartTime: user.shiftBreakStartTime ?? null,
      breakEndTime: user.shiftBreakEndTime ?? null,
    },
  }
}

const queryKey = ["users", "pending"] as const

export const pendingCountKey = (managerId: string) =>
  ["pending-count", managerId] as const

export function usePendingUsers(managerId: string) {
  const client = useQueryClient()
  return useQuery({
    queryKey: [...queryKey, managerId],
    queryFn: async ({ signal }) => {
      const { data } = await api.get<(PendingUser | LegacyPendingUser)[]>(
        "/users/pending",
        {
          signal,
        }
      )
      client.setQueryData(pendingCountKey(managerId), data.length)
      return data.map(normalizePendingUser)
    },
    refetchOnMount: "always",
    gcTime: 0,
    retry: false,
  })
}

export function useReviewUser() {
  const client = useQueryClient()
  return useMutation({
    mutationFn: async ({
      id,
      action,
    }: {
      id: string
      action: "activate" | "reject"
    }) => {
      await api.patch(`/users/${id}/${action}`)
    },
    retry: false,
    onSettled: () => client.invalidateQueries({ queryKey }),
  })
}
