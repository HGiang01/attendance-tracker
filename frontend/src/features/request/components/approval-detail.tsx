import { X } from "lucide-react"
import { useTranslation } from "react-i18next"
import { Link, useNavigate } from "react-router"
import { Button } from "@/components/ui/button"
import { formTypeKey } from "@/lib/form-categories"
import { cn } from "@/lib/utils"
import { useApprovals } from "../request-categories"
import {
  approvedStyle,
  currentLevel,
  requestCode,
  waitingStyle,
} from "../request-display"
import { useRequestDecision } from "../use-request-decision"
import { vietnamTime } from "../vietnam-time"
import { DecisionButton } from "./decision-button"
import { RequestAttachments } from "./request-attachments"

export function ApprovalDetail({
  managerId,
  requestId,
  backTo,
}: {
  managerId: string
  requestId?: string
  backTo: string
}) {
  const { t } = useTranslation("common", { keyPrefix: "manager.inbox" })
  const { t: submission } = useTranslation("common", {
    keyPrefix: "submission",
  })
  const navigate = useNavigate()
  const query = useApprovals(managerId)
  const { decide, deciding } = useRequestDecision(managerId, () =>
    navigate(backTo)
  )
  if (query.isError) return <p role="alert">{t("failed")}</p>
  if (!query.data) return <p role="status">…</p>
  const item = query.data.find(({ id }) => id === requestId)
  if (!item) return <p className="border bg-card p-4">{t("notFound")}</p>

  const level = currentLevel(item.approvals)
  const rows = [
    [t("type"), t(formTypeKey(item.type))],
    [submission("type"), item.category],
    [t("period"), `${vietnamTime(item.startAt)} – ${vietnamTime(item.endAt)}`],
    [submission("project"), item.project],
    [t("location"), item.location],
    [submission("reason"), item.reason],
  ]
  return (
    <article className="grid gap-5 border bg-card p-4 sm:p-6">
      <header className="flex items-start justify-between gap-3 border-b pb-4">
        <div className="min-w-0">
          <h2 className="text-lg font-semibold wrap-anywhere">
            {item.requester}
          </h2>
          <p className="text-sm text-muted-foreground">
            {item.position} •{" "}
            <span className="font-mono text-xs">
              {requestCode(item.type, item.id)}
            </span>
          </p>
        </div>
        <Button
          nativeButton={false}
          render={<Link to={backTo} />}
          variant="outline"
          size="icon"
          className="size-10"
          aria-label={t("close")}
        >
          <X />
        </Button>
      </header>
      <dl className="grid gap-3 text-sm sm:grid-cols-[10rem_1fr] [&_dd]:min-w-0 [&_dd]:wrap-anywhere [&_dt]:text-muted-foreground">
        {rows.map(([label, value]) => (
          <div key={label} className="contents">
            <dt>{label}</dt>
            <dd className="whitespace-pre-wrap max-sm:-mt-2">{value || "—"}</dd>
          </div>
        ))}
        <dt>{t("approvers")}</dt>
        <dd>
          <ul className="grid gap-2">
            {item.approvals.map((approval, index) => (
              <li key={index} className="flex flex-wrap items-center gap-2">
                {t("level", { level: approval.level })} · {approval.approver}
                <span
                  className={cn(
                    "px-2 py-0.5 text-xs font-medium",
                    approval.status === "APPROVED"
                      ? approvedStyle
                      : approval.level === level
                        ? waitingStyle(level)
                        : "bg-muted text-muted-foreground"
                  )}
                >
                  {t(approval.status === "APPROVED" ? "approved" : "undecided")}
                </span>
              </li>
            ))}
          </ul>
        </dd>
        <dt>{submission("attachment")}</dt>
        <dd>
          {item.attachmentUrls.length ? (
            <RequestAttachments
              urls={item.attachmentUrls}
              retry={() => query.refetch()}
            />
          ) : (
            "—"
          )}
        </dd>
      </dl>
      <footer className="grid grid-cols-2 gap-2 border-t pt-4">
        <DecisionButton
          item={item}
          action="reject"
          label={t("reject")}
          disabled={deciding}
          onDecide={(action) => decide(item, action)}
        />
        <DecisionButton
          item={item}
          action="approve"
          label={t("approve")}
          disabled={deciding}
          onDecide={(action) => decide(item, action)}
        />
      </footer>
    </article>
  )
}
