import { useQuery } from "@tanstack/react-query"
import type { Form } from "@/lib/form-categories"
export type { Form } from "@/lib/form-categories"
import { api } from "@/lib/axios"

export function useForms(enabled = true, search = "") {
  return useQuery({
    enabled,
    queryKey: ["forms", search],
    queryFn: async ({ signal }) =>
      (
        await api.get<Form[]>("/forms", {
          signal,
          params: search ? { search } : undefined,
        })
      ).data,
  })
}
