import { queryOptions } from "@tanstack/react-query"
import { api } from "@/lib/axios"
import type { User } from "../user-store"

export function currentUserOptions() {
  return queryOptions({
    queryKey: ["users", "me"],
    queryFn: async ({ signal }) => {
      const { data } = await api.get<User>("/users/me", { signal })
      return data
    },
    enabled: Boolean(sessionStorage.getItem("access_token")?.trim()),
    retry: false,
    gcTime: 0,
    refetchOnWindowFocus: false,
  })
}
