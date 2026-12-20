import { api, isAxiosError } from "@/lib/axios"

export function buildProjectRequest(
  data: FormData,
  shiftIds: number[],
  existingShifts?: { id: string }[]
) {
  const value = (name: string) => String(data.get(name) ?? "").trim()
  return {
    name: value("name"),
    location: value("location"),
    startDate: value("start"),
    endDate: value("end") || null,
    shifts: shiftIds.map((id) => ({
      id: existingShifts?.[id]?.id,
      name: value("shift" + id),
      workingDays: data.getAll("workingDays" + id).map(Number),
      startTime: value("from" + id),
      endTime: value("to" + id),
      breakStartTime: value("pause" + id) || null,
      breakEndTime: value("resume" + id) || null,
    })),
  }
}

export async function createProject(
  project: ReturnType<typeof buildProjectRequest>
) {
  const response = await api.post("/projects", project)
  if (response.status !== 201)
    throw new Error("Unexpected create project response")
}

export function createProjectErrorKey(error: unknown) {
  if (!isAxiosError(error)) return "failed"
  if (!error.response) return "connection"
  switch (error.response.status) {
    case 400:
      return "invalidProject"
    case 401:
      return "expired"
    case 403:
      return "forbidden"
    case 409:
      return "conflict"
    default:
      return "failed"
  }
}
