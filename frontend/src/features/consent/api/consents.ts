import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query"
import { toast } from "@/components/ui/sonner"
import { useTranslation } from "react-i18next"
import { api, isAxiosError } from "@/lib/axios"

export type ConsentPurpose = "ACCOUNT" | "LOCATION_PHOTO"
export type Consent = {
  id: string
  purpose: ConsentPurpose
  version: number
  grantedAt: string
  withdrawnAt: string | null
  active: boolean
}

// Raise with ConsentPurpose in the backend whenever the consent text changes.
export const consentVersions = { ACCOUNT: 1, LOCATION_PHOTO: 1 } as const

const path = "/consents/me"
const consentsKey = (userId: string) => ["consents", userId]

export function useConsents(userId: string) {
  return useQuery({
    queryKey: consentsKey(userId),
    queryFn: async ({ signal }) =>
      (await api.get<Consent[]>(path, { signal })).data,
    retry: false,
  })
}

function useConsentMutation(
  userId: string,
  send: () => Promise<{ data: Consent[] }>
) {
  const client = useQueryClient()
  const { t } = useTranslation("consent")
  const queryKey = consentsKey(userId)
  return useMutation({
    mutationFn: async () => (await send()).data,
    onSuccess: async (consents) => {
      // An older response must not bring back a withdrawn consent.
      await client.cancelQueries({ queryKey })
      client.setQueryData(queryKey, consents)
    },
    onError: (error) => {
      const outdated =
        isAxiosError(error) &&
        error.response?.data?.errorCode === "CONSENT_VERSION_OUTDATED"
      toast.error(t(outdated ? "outdated" : "failed"))
    },
  })
}

export function useGrantConsent(userId: string, purpose: ConsentPurpose) {
  return useConsentMutation(userId, () =>
    api.post<Consent[]>(path, { purpose, version: consentVersions[purpose] })
  )
}

export function useWithdrawConsent(userId: string) {
  return useConsentMutation(userId, () =>
    api.patch<Consent[]>(`${path}/location-photo/withdraw`)
  )
}
