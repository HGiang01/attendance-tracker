import type { WorkMode } from "./office-status"

export type Point = { latitude: number; longitude: number }

export function accuracyAllowed(accuracy: number, limit: number) {
  return Number.isFinite(limit) && accuracy > 0 && accuracy < limit
}

export function locationAllowed(
  mode: WorkMode,
  point: Point,
  office: ReturnType<typeof officeConfig>
) {
  if (!(Math.abs(point.latitude) <= 90 && Math.abs(point.longitude) <= 180))
    return false
  if (mode === "FIELD" || mode === "BUSINESS_TRIP") return true
  return mode === "OFFICE" && !!office && meters(office, point) <= office.radius
}

export function officeConfig(lat?: string, lng?: string, buffer?: string) {
  if (!lat?.trim() || !lng?.trim() || !buffer?.trim()) return null
  const latitude = Number(lat),
    longitude = Number(lng),
    radius = Number(buffer)
  if (!(
    Math.abs(latitude) <= 90 &&
    Math.abs(longitude) <= 180 &&
    Number.isFinite(radius) &&
    radius > 0
  ))
    return null
  return { latitude, longitude, radius }
}

export function meters(a: Point, b: Point) {
  const rad = Math.PI / 180
  const dy = Math.sin(((a.latitude - b.latitude) * rad) / 2)
  const dx = Math.sin(((a.longitude - b.longitude) * rad) / 2)
  const h =
    dy * dy + Math.cos(a.latitude * rad) * Math.cos(b.latitude * rad) * dx * dx
  return 12742000 * Math.asin(Math.sqrt(Math.min(1, h)))
}

export function fresh(timestamp: number, now: number) {
  return now - timestamp <= 5000 && timestamp <= now
}
