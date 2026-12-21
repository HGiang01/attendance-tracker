import {
  CalendarOff,
  ClockAlert,
  FilePenLine,
  MapPin,
  Plane,
  Timer,
  UserCheck,
} from "lucide-react"

import { useQueryClient } from "@tanstack/react-query"
import { pendingCountKey } from "./api/pending-users"

// Other request types still use preview counts.
const attendance = [
  { key: "leave", icon: CalendarOff, count: 4 },
  { key: "lateEarly", icon: ClockAlert, count: 3 },
  { key: "correction", icon: FilePenLine, count: 2 },
  { key: "overtime", icon: Timer, count: 1 },
] as const

const assignments = [
  { key: "field", icon: MapPin, count: 2 },
  { key: "travel", icon: Plane, count: 1 },
] as const

const previewTotal = [...attendance, ...assignments].reduce(
  (total, category) => total + category.count,
  0
)

export function useRequestCategories(managerId: string) {
  const count = useQueryClient().getQueryData<number>(pendingCountKey(managerId))
  return {
    groups: [
      { name: "attendance", categories: attendance },
      {
        name: "assignments",
        categories: [...assignments, { key: "activation", icon: UserCheck, count }],
      },
    ] as const,
    requestTotal: count === undefined ? "—" : previewTotal + count,
    count,
  }
}
