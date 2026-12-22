export function formatAttendanceHours(hours: number) {
  const minutes = Math.floor(Math.round(hours * 3600) / 60)
  const remainder = minutes % 60
  return (
    Math.floor(minutes / 60) +
    "h" +
    (remainder ? String(remainder).padStart(2, "0") : "")
  )
}

export function getWorkDayAxisTicks(maximum: number) {
  const step = Math.max(1, Math.ceil(maximum / 6))
  const intervals = Math.max(1, Math.ceil(maximum / step))
  return Array.from({ length: intervals + 1 }, (_, index) => index * step)
}
