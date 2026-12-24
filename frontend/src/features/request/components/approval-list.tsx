import { vietnamTime } from "../vietnam-time"
import { useMutation, useQueryClient } from "@tanstack/react-query"
import { useTranslation } from "react-i18next"
import { Button } from "@/components/ui/button"
import { toast } from "@/components/ui/sonner"
import { api } from "@/lib/axios"
import { useApprovals } from "../request-categories"

export function ApprovalList({
  managerId,
  type,
}: {
  managerId: string
  type: string
}) {
  const { t } = useTranslation("common")
  const client = useQueryClient()
  const query = useApprovals(managerId)
  const decision = useMutation({
    mutationFn: ({
      id,
      action,
    }: {
      id: string
      action: "approve" | "reject"
    }) => api.patch(`/approvals/${id}/${action}`),
    onSettled: () =>
      client.invalidateQueries({ queryKey: ["approvals", managerId] }),
    onError: () => toast.error(t("manager.inbox.failed")),
  })
  if (query.isError) return <p role="alert">{t("manager.inbox.failed")}</p>
  if (!query.data) return <p>…</p>
  const items = query.data.filter((a) => a.type === type)
  if (!items.length) return <p>{t("manager.inbox.empty")}</p>
  return (
    <section className="grid gap-3">
      {items.map((item) => (
        <article key={item.id} className="grid gap-2 border bg-card p-4">
          <h2 className="font-semibold">
            {item.requester} · {item.category}
          </h2>
          <p>
            {vietnamTime(item.startAt)} – {vietnamTime(item.endAt)}
          </p>
          {item.reason && <p className="break-words">{item.reason}</p>}
          {item.evidenceUrls?.map((url) => (
            <a
              key={url}
              href={url}
              target="_blank"
              rel="noopener noreferrer"
              className="w-fit text-sm underline underline-offset-4"
            >
              {t("submission.download")}
            </a>
          ))}
          <div className="flex gap-2">
            {(["approve", "reject"] as const).map((action) => (
              <Button
                key={action}
                disabled={decision.isPending}
                variant={action === "approve" ? "default" : "outline"}
                onClick={() => {
                  if (
                    window.confirm(
                      `${t(`manager.inbox.${action}`)} · ${item.requester} (${vietnamTime(item.startAt)})?`
                    )
                  )
                    decision.mutate({ id: item.id, action })
                }}
              >
                {t(`manager.inbox.${action}`)}
              </Button>
            ))}
          </div>
        </article>
      ))}
    </section>
  )
}
