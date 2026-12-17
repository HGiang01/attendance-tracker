import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query"
import { api, isAxiosError } from "@/lib/axios"
import type { ProjectDetails } from "./get-projects"
import type { buildProjectRequest } from "./create-project"

type EditResponse = { project: ProjectDetails; hasAttendance: boolean }

export function useEditableProject(id: string) {
  return useQuery({
    queryKey: ["project-edit", id],
    queryFn: async ({ signal }) => {
      const { data } = await api.get<EditResponse>(
        "/projects/" + id + "/edit",
        { signal }
      )
      return data
    },
    retry: false,
    gcTime: 0,
    refetchOnWindowFocus: false,
  })
}

export async function updateProject(
  id: string,
  request: ReturnType<typeof buildProjectRequest>
) {
  await api.put("/projects/" + id, request)
}

export function useDeleteProject(id: string) {
  const client = useQueryClient()
  return useMutation({
    mutationFn: async () => {
      await api.delete("/projects/" + id)
    },
    retry: false,
    onSuccess: () => {
      void client.invalidateQueries({ queryKey: ["projects"] })
    },
  })
}

export function projectError(error: unknown) {
  if (!isAxiosError(error)) return "failed"
  const response = error.response
  if (response?.data?.errorCode === "PROJECT_HAS_ATTENDANCE")
    return "attendance"
  switch (response?.status) {
    case 400:
      return "invalid"
    case 401:
    case 403:
      return "forbidden"
    case 404:
      return "missing"
    case 409:
      return "conflict"
    default:
      return "failed"
  }
}
