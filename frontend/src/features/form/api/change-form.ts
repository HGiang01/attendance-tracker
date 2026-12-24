import { useMutation, useQueryClient } from "@tanstack/react-query"
import type { Form, FormPolicy } from "./get-forms"
import { api } from "@/lib/axios"

type Payload = Pick<Form, "type" | "name"> & { policy?: FormPolicy }
type Change =
  | { action: "create"; data: Payload }
  | { action: "edit"; id: string; data: Payload }
  | { action: "remove"; id: string }

export function useChangeForm() {
  const client = useQueryClient()
  return useMutation({
    mutationFn: async (change: Change) => {
      const path = "/forms"
      if (change.action === "remove") {
        await api.delete(path + "/" + change.id)
        return null
      }
      if (change.action === "edit")
        return (await api.put<Form>(path + "/" + change.id, change.data)).data
      return (await api.post<Form>(path, change.data)).data
    },
    onSuccess: async (saved, change) => {
      if (change.action === "edit") {
        client.setQueryData(["form", change.id], saved)
      } else if (change.action === "remove") {
        client.removeQueries({ queryKey: ["form", change.id] })
      }
      if (change.action !== "create") {
        void client.invalidateQueries({ queryKey: ["workflow", change.id] })
      }
      await client.invalidateQueries({ queryKey: ["forms"] })
    },
  })
}
