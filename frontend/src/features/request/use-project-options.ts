import { useQuery } from "@tanstack/react-query"
import { api } from "@/lib/axios"

type ProjectOption = {
  id: string
  name: string
  shifts: { id: string; name: string; startTime: string; endTime: string }[]
}

export function useProjectOptions(enabled: boolean) {
  return useQuery({
    queryKey: ["project-options"],
    queryFn: async ({ signal }) =>
      (await api.get<ProjectOption[]>("/projects/options", { signal })).data,
    enabled,
  })
}
