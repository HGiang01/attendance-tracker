import { useTranslation } from "react-i18next"
import { useApprovals } from "../request-categories"
import { useRequestDecision } from "../use-request-decision"
import { ApprovalCard } from "./approval-card"

export function ApprovalList({
  managerId,
  type,
}: {
  managerId: string
  type?: string
}) {
  const { t } = useTranslation("common")
  const query = useApprovals(managerId)
  const { decide, deciding } = useRequestDecision(managerId)
  if (query.isError) return <p role="alert">{t("manager.inbox.failed")}</p>
  if (!query.data) return <p>…</p>
  const items = query.data.filter((a) => !type || a.type === type)
  if (!items.length)
    return <p className="border bg-card p-4">{t("manager.inbox.empty")}</p>
  return (
    <div className="grid gap-3 md:grid-cols-2 xl:grid-cols-3">
      {items.map((item) => (
        <ApprovalCard
          key={item.id}
          item={item}
          disabled={deciding}
          onDecide={(action) => decide(item, action)}
        />
      ))}
    </div>
  )
}
