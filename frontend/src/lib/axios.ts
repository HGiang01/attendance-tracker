import axios from "axios"
import { devApiBaseUrl } from "./api-base-url"

export { isAxiosError } from "axios"

const baseUrl = import.meta.env.VITE_API_BASE_URL || "/api/v1"

export const api = axios.create({
  baseURL:
    import.meta.env.DEV && typeof window !== "undefined"
      ? devApiBaseUrl(baseUrl, window.location.hostname)
      : baseUrl,
  // timeout: 35_000,
  withCredentials: true,
})

api.interceptors.request.use((config) => {
  const path = new URL(config.url ?? "", "http://localhost").pathname
  if (/^\/(?:api\/v1\/)?auth\/(login|signup|signup-options|refresh|logout)\/?$/.test(path)) {
    config.headers.delete("Authorization")
    return config
  }

  const token = globalThis.sessionStorage?.getItem("access_token")
  if (token && !config.headers.has("Authorization"))
    config.headers.set("Authorization", `Bearer ${token}`)
  return config
})

let refreshing: Promise<string> | undefined
let sessionVersion = 0

export function clearSession() {
  sessionVersion++
  sessionStorage.removeItem("access_token")
}

// A different tab may have signed in as another user with the shared cookie.
function subject(token: string) {
  try {
    const payload = token.split(".")[1].replace(/-/g, "+").replace(/_/g, "/")
    return JSON.parse(atob(payload)).sub
  } catch {
    return null
  }
}

export function refreshAccessToken() {
  if (refreshing) return refreshing

  const version = sessionVersion
  const previous = sessionStorage.getItem("access_token")?.trim()
  refreshing = api
    .post("/auth/refresh", null, { timeout: 10000 })
    .then(({ data }) => {
      const token = data?.access_token
      if (typeof token !== "string" || !token.trim())
        throw new Error("Missing access token")
      if (version !== sessionVersion) throw new Error("Session ended")
      if (previous && subject(previous) !== subject(token)) {
        clearSession()
        window.location.replace("/login")
        throw new Error("Session changed")
      }
      sessionStorage.setItem("access_token", token)
      return token
    })
    .finally(() => {
      refreshing = undefined
    })
  return refreshing
}

api.interceptors.response.use(undefined, async (error) => {
  const config = error.config
  const authorization = config?.headers?.Authorization
  if (error.response?.status !== 401 || !authorization || config.retried)
    throw error

  const current = sessionStorage.getItem("access_token")
  if (!current) throw error

  // A late 401 can arrive after another request already refreshed the token.
  try {
    const token = authorization === `Bearer ${current}`
      ? await refreshAccessToken()
      : current
    config.retried = true
    config.headers.set("Authorization", `Bearer ${token}`)
    return api.request(config)
  } catch (failure) {
    if (axios.isAxiosError(failure) && failure.response?.status === 401 &&
        sessionStorage.getItem("access_token") === current) {
      clearSession()
      window.location.replace("/login")
    }
    throw failure
  }
})
