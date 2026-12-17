import {
  CalendarOff,
  ClockAlert,
  FilePenLine,
  MapPin,
  Plane,
  Timer,
  UserCheck,
} from "lucide-react"

// Preview counts for the manager portal and inbox.
export const requestCategories = [
  { key: "activation", icon: UserCheck, count: 2 },
  { key: "leave", icon: CalendarOff, count: 4 },
  { key: "lateEarly", icon: ClockAlert, count: 3 },
  { key: "correction", icon: FilePenLine, count: 2 },
  { key: "travel", icon: Plane, count: 1 },
  { key: "field", icon: MapPin, count: 2 },
  { key: "overtime", icon: Timer, count: 1 },
] as const

export const requestTotal = requestCategories.reduce(
  (total, category) => total + category.count,
  0
)
