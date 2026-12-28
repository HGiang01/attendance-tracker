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

export function useGrantConsent(userId: string, purpose: ConsentPurpose) {
  const client = useQueryClient()
  const { t } = useTranslation("consent")
  const queryKey = consentsKey(userId)
  return useMutation({
    mutationFn: async () =>
      (
        await api.post<Consent[]>(path, {
          purpose,
          version: consentVersions[purpose],
        })
      ).data,
    onSuccess: async (consents) => {
      // An older response must not undo the agreement just saved.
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
