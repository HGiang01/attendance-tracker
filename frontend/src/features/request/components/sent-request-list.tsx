import { useState } from "react"
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query"
import { FilePlus } from "lucide-react"
import { useTranslation } from "react-i18next"
import { Link } from "react-router"
import { Button } from "@/components/ui/button"
import { toast } from "@/components/ui/sonner"
import { api } from "@/lib/axios"
import { formTypeKey, type Form } from "@/lib/form-categories"
import { cn } from "@/lib/utils"
import {
  approvedStyle,
  currentLevel,
  rejectedStyle,
  requestCode,
  requestPeriod,
  vietnamDate,
  waitingStyle,
  type Decision,
} from "../request-display"
import { ConfirmDialog } from "@/components/shared/confirm-dialog"
import { RequestAttachments } from "./request-attachments"

type SentRequest = {
  attachmentUrls: string[]
  id: string
  type: Form["type"]
  category: string
  startAt: string
  endAt: string
  project: string | null
  location: string | null
  status: Decision["status"]
  approvals: Decision[]
  createdAt: string
}

const filters = ["ALL", "PENDING", "APPROVED", "REJECTED"] as const

export function SentRequestList({ userId }: { userId: string }) {
  const { t } = useTranslation("common", { keyPrefix: "submission.sent" })
  const { t: submission } = useTranslation("common", {
    keyPrefix: "submission",
  })
  const { t: inbox } = useTranslation("common", { keyPrefix: "manager.inbox" })
  const client = useQueryClient()
  const [filter, setFilter] = useState<(typeof filters)[number]>("ALL")
  const queryKey = ["sent-requests", userId]
  const { data, isError, refetch } = useQuery({
    queryKey,
    queryFn: async () => (await api.get<SentRequest[]>("/requests")).data,
  })
  const remove = useMutation({
    mutationFn: (id: string) => api.delete(`/requests/${id}`),
    onSuccess: () => toast.success(t("deleted")),
    onError: () => toast.error(t("deleteFailed")),
    onSettled: () => client.invalidateQueries({ queryKey }),
  })

  const items = data?.filter(({ status }) =>
    filter === "ALL" ? true : status === filter
  )
  return (
    <div className="grid grid-cols-1 gap-3">
      <div className="flex items-center justify-between gap-2">
        {/* The filters scroll on narrow screens so the button stays on their row. */}
        <div className="flex min-w-0 [scrollbar-width:none] gap-2 overflow-x-auto">
          {filters.map((value) => (
            <Button
              key={value}
              variant={filter === value ? "default" : "outline"}
              className="h-10"
              aria-pressed={filter === value}
              onClick={() => setFilter(value)}
            >
              {t(value)}
            </Button>
          ))}
        </div>
        <Button
          nativeButton={false}
          render={<Link to="/requests/new" />}
          className="h-10 max-md:w-10"
          aria-label={submission("title")}
        >
          <FilePlus />
          <span className="max-md:hidden">{submission("title")}</span>
        </Button>
      </div>
      {isError ? (
        <div role="alert" className="grid justify-items-start gap-3">
          <p>{t("loadFailed")}</p>
          <Button variant="outline" className="h-10" onClick={() => refetch()}>
            {t("retry")}
          </Button>
        </div>
      ) : (
        !items && <p role="status">{t("loading")}</p>
      )}
      {items?.length === 0 && (
        <p className="border bg-card p-4">{t("empty")}</p>
      )}
      {!isError &&
        items?.map((item) => {
          const pending = item.status === "PENDING"
          const level = currentLevel(item.approvals)
          return (
            <article
              key={item.id}
              className="grid min-w-0 gap-2 border bg-card p-4"
            >
              <header className="flex items-start justify-between gap-3">
                <h2 className="min-w-0 font-semibold wrap-anywhere">
                  {inbox(formTypeKey(item.type))}
                </h2>
                <span
                  className={cn(
                    "shrink-0 px-2 py-1 text-xs font-semibold",
                    pending
                      ? waitingStyle(level)
                      : item.status === "APPROVED"
                        ? approvedStyle
                        : rejectedStyle
                  )}
                >
                  {pending ? t("waiting", { level }) : t(item.status)}
                </span>
              </header>
              <p className="text-sm wrap-anywhere text-muted-foreground">
                {[
                  requestPeriod(item.startAt, item.endAt),
                  item.location,
                  item.project,
                  item.category,
                ]
                  .filter(Boolean)
                  .join(" • ")}
              </p>
              {item.attachmentUrls.length > 0 && (
                <div className="max-w-md">
                  <RequestAttachments
                    urls={item.attachmentUrls}
                    retry={() => refetch()}
                  />
                </div>
              )}
              <footer className="flex flex-wrap items-center justify-between gap-2 border-t pt-2 font-mono text-xs text-muted-foreground">
                <span>
                  {t("sentAt", { date: vietnamDate(item.createdAt) })}
                </span>
                <span className="flex items-center gap-3">
                  {pending && (
                    <ConfirmDialog
                      trigger={
                        <Button
                          variant="ghost"
                          className="h-10 font-sans text-destructive"
                          disabled={remove.isPending}
                        >
                          {t("delete")}
                        </Button>
                      }
                      title={t("delete")}
                      description={t("confirmDelete")}
                      destructive
                      onConfirm={() => remove.mutate(item.id)}
                    />
                  )}
                  {requestCode(item.type, item.id)}
                </span>
              </footer>
            </article>
          )
        })}
    </div>
  )
}
