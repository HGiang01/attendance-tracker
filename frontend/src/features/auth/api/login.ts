import { api, isAxiosError } from "@/lib/axios"

export async function login(data: FormData) {
  const account = String(data.get("account") ?? "").trim()
  const password = data.get("password")
  const response = await api.post<{ access_token?: unknown }>(
    "/auth/login",
    { account, password },
    { withCredentials: true }
  )

  const token = response.data?.access_token
  if (typeof token !== "string" || !token.trim())
    throw new Error("Missing access token")

  sessionStorage.setItem("access_token", token)
}

export function loginErrorKey(error: unknown) {
  if (isAxiosError(error)) {
    if (error.response?.status === 401) return "login.invalid"
    if (error.response?.data?.errorCode === "USER_INACTIVE")
      return "login.inactive"
    if (error.response?.data?.errorCode === "USER_LOCKED") return "login.locked"
    if (!error.response) return "login.connection"
  }
  return "login.failed"
}
