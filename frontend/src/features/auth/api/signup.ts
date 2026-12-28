import { useQuery } from "@tanstack/react-query"
import { api, isAxiosError } from "@/lib/axios"

type SignupOption = { id: string; name: string }
type SignupOptions = {
  managers: (SignupOption & { level: 1 | 2 })[]
  positions: (SignupOption & { level: 0 | 1 | 2 })[]
  projects: (SignupOption & {
    shifts: (SignupOption & {
      workingDays: number[]
      startTime: string
      endTime: string
    })[]
  })[]
}

export function useSignupOptions() {
  return useQuery({
    queryKey: ["signup-options"],
    queryFn: async ({ signal }) => {
      const { data } = await api.get<SignupOptions>("/auth/signup-options", {
        signal,
      })
      return data
    },
    retry: false,
  })
}

export async function signup(data: FormData) {
  if (!data.get("manager_id")) data.delete("manager_id")
  const response = await api.post("/auth/signup", Object.fromEntries(data))
  if (response.status !== 201) throw new Error("Unexpected signup response")
}

export function signupErrorKey(error: unknown) {
  if (!isAxiosError(error)) return "invalid"
  if (error.code === "ECONNABORTED") return "timeout"
  if (!error.response) return "offline"
  const { status, data } = error.response
  if (data?.errorCode === "CONSENT_VERSION_OUTDATED") return "consentOutdated"
  if (status >= 500) return "server"
  if (status === 409) return "duplicate"
  return "check"
}
