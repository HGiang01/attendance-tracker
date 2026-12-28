import { useTranslation } from "react-i18next"
import { Link, useLocation } from "react-router"
import { Button } from "@/components/ui/button"
import { formTypeKey } from "@/lib/form-categories"
import { cn } from "@/lib/utils"
import type { Approval } from "../request-categories"
import { currentLevel, requestPeriod, waitingStyle } from "../request-display"
import { DecisionButton } from "./decision-button"

export function ApprovalCard({
  item,
  disabled,
  onDecide,
}: {
  item: Approval
  disabled: boolean
  onDecide: (action: "approve" | "reject") => void
}) {
  const { t } = useTranslation("common", { keyPrefix: "manager.inbox" })
  const { pathname, search } = useLocation()
  const level = currentLevel(item.approvals)
  const place = [item.project, item.location].filter(Boolean).join(" • ")

  return (
    <article className="flex min-w-0 flex-col gap-4 border bg-card p-4">
      <div className="grid grow content-start gap-1 text-sm">
        <div className="flex items-start justify-between gap-3">
          <h3 className="min-w-0 text-base font-semibold wrap-anywhere">
            {item.requester}
          </h3>
          <span
            className={cn(
              "shrink-0 px-2 py-0.5 text-xs font-medium",
              waitingStyle(level)
            )}
          >
            {t("waiting", { level })}
          </span>
        </div>
        <p className="text-muted-foreground">{item.position}</p>
        <p className="mt-2 font-medium">{t(formTypeKey(item.type))}</p>
        <p className="tabular-nums">
          {requestPeriod(item.startAt, item.endAt)}
        </p>
        {place && (
          <p className="wrap-anywhere text-muted-foreground">{place}</p>
        )}
      </div>
      <footer className="grid grid-cols-3 gap-2">
        <Button
          nativeButton={false}
          render={
            <Link
              to={`/manager/requests/${item.id}`}
              state={{ from: pathname + search }}
            />
          }
          variant="outline"
          className="h-10"
        >
          {t("details")}
        </Button>
        <DecisionButton
          item={item}
          action="reject"
          label={t("reject")}
          disabled={disabled}
          onDecide={onDecide}
        />
        <DecisionButton
          item={item}
          action="approve"
          label={t("review")}
          disabled={disabled}
          onDecide={onDecide}
        />
      </footer>
    </article>
  )
}
