import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query"
import { api } from "@/lib/axios"

export const positionLevels = [2, 1, 0] as const

export type Position = {
  id: string
  name: string
  level: (typeof positionLevels)[number]
  userCount: number
}

type PositionChange =
  | { action: "create"; name: string; level: number }
  | { action: "rename"; id: string; name: string }
  | { action: "delete"; id: string }

const path = "/admin/positions"

export function usePositions() {
  return useQuery({
    queryKey: ["admin", "positions"],
    queryFn: async ({ signal }) =>
      (await api.get<Position[]>(path, { signal })).data,
    refetchOnMount: "always",
    retry: false,
  })
}

export function useChangePosition() {
  const client = useQueryClient()
  return useMutation({
    mutationFn: async (change: PositionChange) => {
      if (change.action === "create")
        await api.post(path, { name: change.name, level: change.level })
      else if (change.action === "rename")
        await api.put(`${path}/${change.id}`, { name: change.name })
      else await api.delete(`${path}/${change.id}`)
    },
    retry: false,
    onSettled: () =>
      Promise.all([
        client.invalidateQueries({ queryKey: ["admin"] }),
        client.invalidateQueries({ queryKey: ["signup-options"] }),
      ]),
  })
}
