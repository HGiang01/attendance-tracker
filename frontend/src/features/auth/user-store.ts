import { create } from "zustand"

export type User = {
  id: string
  fullName: string
  email: string
  citizenId: string
  phoneNumber: string | null
  positionId: string | null
  positionLevel: 0 | 1 | 2 | null
  positionName: string | null
  managerId: string | null
  managerName: string | null
  projectId: string
  projectName: string
  shiftId: string
  shiftName: string
  shiftStartTime: string
  shiftEndTime: string
  role: "EMPLOYEE" | "FIELD_WORKER" | "MANAGER" | "ADMIN"
  defaultWorkMode: string
  isAttendanceRequired: boolean
  createdAt: string
  updatedAt: string
}

export const useUserStore = create<{ user: User | null }>(() => ({
  user: null,
}))
