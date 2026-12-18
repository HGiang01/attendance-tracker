export function locationDeniedKey(
  device: Pick<Navigator, "userAgent" | "maxTouchPoints">
): "deniedMobile" | "deniedDesktop" {
  const mobile = /Android|iPhone|iPad|iPod|Mobile/i.test(device.userAgent)
  // iPadOS can identify itself as a Mac when requesting desktop sites.
  const ipad = /Macintosh/i.test(device.userAgent) && device.maxTouchPoints > 1
  return mobile || ipad ? "deniedMobile" : "deniedDesktop"
}

export function locationBlocker(
  secure: boolean,
  supported: boolean
): "insecure" | "unsupported" | null {
  if (!secure) return "insecure"
  if (!supported) return "unsupported"
  return null
}

// A manual retry must call the browser API within the user's click handler.
export function locationRequests(
  gps: Pick<Geolocation, "getCurrentPosition">,
  success: PositionCallback,
  failure: (error: GeolocationPositionError, manual: boolean) => void
) {
  let stopped = false
  let pending = false
  let denied = false
  let latest = 0

  function request(manual = false) {
    if (stopped || (!manual && (pending || denied))) return
    const id = ++latest
    pending = true
    denied = false
    gps.getCurrentPosition(
      (position) => {
        if (stopped || id !== latest) return
        pending = false
        success(position)
      },
      (error) => {
        if (stopped || id !== latest) return
        pending = false
        denied = error.code === 1
        failure(error, manual)
      },
      { enableHighAccuracy: true, maximumAge: 0, timeout: 8000 }
    )
  }

  return {
    poll: () => request(),
    permissionChanged: (permission: PermissionState) => {
      if (permission !== "denied" && denied) {
        denied = false
        request()
      }
    },
    retry: () => request(true),
    stop: () => {
      stopped = true
    },
  }
}
