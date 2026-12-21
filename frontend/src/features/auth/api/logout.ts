import { api, clearSession } from "@/lib/axios"
import { useUserStore } from "../user-store"

export async function logout() {
  await api.post("/auth/logout", null, { timeout: 10000 })
  clearSession()
  useUserStore.setState({ user: null })
  window.location.replace("/login")
}
