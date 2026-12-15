import { isAxiosError } from "axios"

function message(value: unknown) {
  return typeof value === "string" ? value.trim() : ""
}

export function apiErrorToast(error: unknown, fallback: string) {
  const data = isAxiosError(error) ? error.response?.data : undefined
  const title = message(data?.title)
  const detail = message(data?.detail)

  return {
    message: title || fallback,
    description: detail && detail !== title ? detail : undefined,
  }
}
