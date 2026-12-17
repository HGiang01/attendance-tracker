import axios from "axios"
import { devApiBaseUrl } from "./api-base-url"

export { isAxiosError } from "axios"

const baseUrl = import.meta.env.VITE_API_BASE_URL || "/api/v1"

export const api = axios.create({
  baseURL:
    import.meta.env.DEV && typeof window !== "undefined"
      ? devApiBaseUrl(baseUrl, window.location.hostname)
      : baseUrl,
  timeout: 35_000,
  withCredentials: true,
})

api.interceptors.request.use((config) => {
  const path = new URL(config.url ?? "", "http://localhost").pathname
  if (/^\/(?:api\/v1\/)?auth\/(login|signup|signup-options)\/?$/.test(path)) {
    config.headers.delete("Authorization")
    return config
  }

  const token = globalThis.sessionStorage?.getItem("access_token")
  if (token && !config.headers.has("Authorization"))
    config.headers.set("Authorization", `Bearer ${token}`)
  return config
})
