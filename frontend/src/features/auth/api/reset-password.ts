import { api, clearSession, isAxiosError } from "@/lib/axios"
import { useUserStore } from "../user-store"

export async function sendResetCode(email: string) {
  await api.post("/auth/forgot-password", { email }, { timeout: 10000 })
}

/** The server revokes every session, so a signed-in user has to sign in again. */
export async function resetPassword(
  email: string,
  code: string,
  password: string
) {
  await api.post(
    "/auth/reset-password",
    { email, code, new_password: password },
    { timeout: 10000 }
  )
  clearSession()
  useUserStore.setState({ user: null })
}

export function resetErrorKey(error: unknown) {
  if (!isAxiosError(error)) return "failed"
  if (!error.response) return "connection"
  switch (error.response.data?.errorCode) {
    case "INVALID_RESET_CODE":
      return "invalidCode"
    case "INVALID_PASSWORD":
      return "longPassword"
    case "TOO_MANY_RESET_REQUESTS":
      return "tooMany"
    default:
      return "failed"
  }
}
