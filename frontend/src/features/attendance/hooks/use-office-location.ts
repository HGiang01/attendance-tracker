import { useEffect, useRef, useState } from "react"
import {
  locationBlocker,
  locationDeniedKey,
  locationRequests,
} from "../location-request"
import { useQuery } from "@tanstack/react-query"
import { meters, type Point } from "../location"
import { toast } from "@/components/ui/sonner"
import { useTranslation } from "react-i18next"

type Fix = Point & { accuracy: number; timestamp: number }
type State = {
  fix?: Fix
  error?: ReturnType<typeof locationDeniedKey> | "unavailable"
  lookup?: Point
}

export function useOfficeLocation(lookupEnabled: boolean, language: string) {
  const [state, setState] = useState<State>({})
  const { t } = useTranslation("attendance")
  const [requesting, setRequesting] = useState(false)
  const requests = useRef<ReturnType<typeof locationRequests> | null>(null)
  const blocker = locationBlocker(
    window.isSecureContext,
    !!navigator.geolocation
  )
  useEffect(() => {
    if (blocker) return
    let last: Point | undefined,
      lastLookup = 0
    const session = locationRequests(
      navigator.geolocation,
      ({ coords, timestamp }) => {
        const { latitude, longitude, accuracy } = coords
        const fix = { latitude, longitude, accuracy, timestamp }
        // Keep GPS jitter from generating new address requests.
        if (
          !last ||
          (meters(last, fix) > 50 && Date.now() - lastLookup >= 60000)
        ) {
          last = { latitude, longitude }
          lastLookup = Date.now()
        }
        setState({ fix, lookup: last })
        setRequesting(false)
      },
      (error, manual) => {
        const reason =
          error.code === 1 ? locationDeniedKey(navigator) : "unavailable"
        setRequesting(false)
        setState({ error: reason })
        if (manual) toast.error(t(reason), { id: "location-error" })
      }
    )
    requests.current = session
    let permission: PermissionStatus | undefined
    const onChange = () => {
      if (permission) session.permissionChanged(permission.state)
    }
    // Some browsers only expose permission changes through the next GPS request.
    navigator.permissions
      ?.query({ name: "geolocation" })
      .then((result) => {
        if (requests.current !== session) return
        permission = result
        result.addEventListener("change", onChange)
      })
      .catch(() => {})
    const poll = () => {
      if (!document.hidden) session.poll()
    }
    queueMicrotask(poll)
    const timer = setInterval(poll, 1000)
    return () => {
      session.stop()
      permission?.removeEventListener("change", onChange)
      requests.current = null
      clearInterval(timer)
    }
  }, [blocker, t])
  const { lookup, fix } = state
  const lat = lookup?.latitude.toFixed(4),
    lon = lookup?.longitude.toFixed(4)
  const address = useQuery({
    queryKey: ["reverse", lat, lon, language],
    enabled: lookupEnabled && !!lookup,
    queryFn: async () => {
      const url = new URL(
        import.meta.env.VITE_NOMINATIM_URL ||
          "https://nominatim.openstreetmap.org/reverse"
      )
      url.search = new URLSearchParams({
        format: "jsonv2",
        lat: lat!,
        lon: lon!,
        "accept-language": language,
      }).toString()
      const response = await fetch(url, { signal: AbortSignal.timeout(10000) })
      if (!response.ok) throw new Error("Reverse geocoding failed")
      const data = await response.json()
      return typeof data.display_name === "string"
        ? (data.display_name as string)
        : null
    },
    staleTime: Infinity,
    retry: false,
    refetchOnWindowFocus: false,
  })
  return {
    fix,
    error: blocker ?? state.error,
    canRequest: !blocker,
    requesting,
    retry: () => {
      if (!requests.current || requesting) return
      setRequesting(true)
      requests.current.retry()
    },
    address: fix && lookup && meters(fix, lookup) <= 50 ? address.data : null,
    loading: address.isFetching,
  }
}
