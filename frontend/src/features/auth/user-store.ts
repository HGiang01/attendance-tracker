import { create } from "zustand"

export type User = {
  id: string
  fullName: string
  email: string
  citizenId: string
  phoneNumber: string
  positionId: string | null
  managerId: string | null
  projectId: string
  role: string
  defaultWorkMode: string
  isAttendanceRequired: boolean
  createdAt: string
  updatedAt: string
}

export const useUserStore = create<{ user: User | null }>(() => ({
  user: null,
}))
