import { useQuery } from "@tanstack/react-query"
import { useEffect } from "react"
import { currentUserOptions } from "../api/get-me"
import { useUserStore } from "../user-store"

export function useCurrentUser() {
  const { data, isEnabled, isPending, isSuccess, isFetchedAfterMount } =
    useQuery(currentUserOptions())
  const user = useUserStore((state) => state.user)
  const profile = isEnabled && isSuccess && isFetchedAfterMount ? data : null

  useEffect(() => {
    useUserStore.setState({ user: profile })
  }, [profile])

  return { user, checking: (isEnabled && isPending) || user !== profile }
}
