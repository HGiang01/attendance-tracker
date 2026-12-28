import { useMutation, useQueryClient } from "@tanstack/react-query"
import { format, parseISO } from "date-fns"
import { useTranslation } from "react-i18next"
import { toast } from "@/components/ui/sonner"
import { api } from "@/lib/axios"
import type { Approval } from "./request-categories"

export function useRequestDecision(managerId: string, onDecided?: () => void) {
  const { t } = useTranslation("common", { keyPrefix: "manager.inbox" })
  const client = useQueryClient()
  const decision = useMutation({
    mutationFn: ({
      id,
      action,
    }: {
      id: string
      action: "approve" | "reject"
    }) => api.patch<{ unchangedDates?: string[] }>(`/requests/${id}/${action}`),
    onSuccess: ({ data }) => {
      if (data?.unchangedDates?.length)
        toast.warning(
          t("unchangedDates", {
            dates: data.unchangedDates
              .map((date) => format(parseISO(date), "dd/MM/yyyy"))
              .join(", "),
          })
        )
      onDecided?.()
    },
    onSettled: (_data, error) =>
      client.invalidateQueries({
        queryKey: ["approvals", managerId],
        // The list opened by onDecided already refetches when it mounts.
        refetchType: onDecided && !error ? "none" : "active",
      }),
    onError: () => toast.error(t("failed")),
  })

  function decide(item: Approval, action: "approve" | "reject") {
    decision.mutate({ id: item.id, action })
  }
  return { decide, deciding: decision.isPending }
}
