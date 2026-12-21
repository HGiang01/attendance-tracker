import { useQuery } from "@tanstack/react-query"
import { useEffect, useState } from "react"
import { refreshAccessToken } from "@/lib/axios"
import { currentUserOptions } from "../api/get-me"
import { useUserStore } from "../user-store"

export function useCurrentUser() {
  const [restoring, setRestoring] = useState(
    () => !sessionStorage.getItem("access_token")?.trim()
  )
  useEffect(() => {
    if (!restoring) return
    const done = () => setRestoring(false)
    void refreshAccessToken().then(done, done)
  }, [restoring])

  const { data, isEnabled, isPending, isSuccess, isFetchedAfterMount } =
    useQuery(currentUserOptions())
  const user = useUserStore((state) => state.user)
  const profile = isEnabled && isSuccess && isFetchedAfterMount ? data : null

  useEffect(() => {
    useUserStore.setState({ user: profile })
  }, [profile])

  return { user, checking: restoring || (isEnabled && isPending) || user !== profile }
}
