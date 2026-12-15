import axios from "axios"

export { isAxiosError } from "axios"

export const api = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || "/api/v1",
  timeout: 35_000,
  withCredentials: true,
})

api.interceptors.request.use((config) => {
  const token = globalThis.sessionStorage?.getItem("access_token")
  if (token && !config.headers.has("Authorization"))
    config.headers.set("Authorization", `Bearer ${token}`)
  return config
})
