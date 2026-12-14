import { api, isAxiosError } from "@/lib/axios"

export async function signup(data: FormData) {
  const response = await api.post("/auth/signup", Object.fromEntries(data))
  if (response.status !== 201) throw new Error("Unexpected signup response")
}

export function signupErrorKey(error: unknown) {
  if (!isAxiosError(error)) return "invalid"
  if (error.code === "ECONNABORTED") return "timeout"
  if (!error.response) return "offline"
  const { status } = error.response
  if (status >= 500) return "server"
  if (status === 409) return "duplicate"
  return "check"
}
