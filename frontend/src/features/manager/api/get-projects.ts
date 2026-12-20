import { useQuery } from "@tanstack/react-query"
import { api } from "@/lib/axios"

export type ProjectTag = "all" | "active" | "upcoming" | "ended"

export type Project = ProjectDetails & {
  createdById: string | null
  createdByFullName: string | null
  createdAt: string | null
  updatedAt: string | null
}

export type ProjectDetails = {
  id: string
  name: string
  location: string
  startDate: string
  endDate: string | null
  shifts: {
    id: string
    name: string
    workingDays: number[]
    startTime: string
    endTime: string
    breakStartTime: string | null
    breakEndTime: string | null
  }[]
}

export function useProjects(search: string, tag: ProjectTag) {
  return useQuery({
    queryKey: ["projects", search, tag],
    queryFn: async ({ signal }) => {
      const { data } = await api.get<Project[]>("/projects", {
        signal,
        params: { search, tag: tag.toUpperCase() },
      })
      return data
    },
    retry: false,
    refetchOnMount: "always",
  })
}
