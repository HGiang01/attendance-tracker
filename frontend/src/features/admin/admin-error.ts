import { isAxiosError } from "@/lib/axios"

const errorCodes = [
  "ADMIN_NOT_EDITABLE",
  "USER_HAS_SUBORDINATES",
  "USER_HAS_PENDING_APPROVALS",
  "CANNOT_LOCK_SELF",
  "USER_STATUS_CHANGED",
  "USER_NOT_FOUND",
  "ACCOUNT_EXISTS",
  "DATA_CONFLICT",
  "INVALID_ASSIGNMENT",
  "POSITION_NOT_FOUND",
  "POSITION_ALREADY_EXISTS",
  "POSITION_IN_USE",
  "MONTH_NOT_ENDED",
  "MONTH_CONFIRMATION_MISMATCH",
  "ACCESS_DENIED",
] as const

export function adminErrorKey(error: unknown) {
  const code = isAxiosError(error) ? error.response?.data?.errorCode : undefined
  return `errors.${errorCodes.find((item) => item === code) ?? "failed"}` as const
}
