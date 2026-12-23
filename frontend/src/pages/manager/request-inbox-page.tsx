import { useQueryClient } from "@tanstack/react-query"
import { ApprovalList, RequestInbox } from "@/features/request"
import { formCategories } from "@/lib/form-categories"
import { useTranslation } from "react-i18next"
import { useSearchParams } from "react-router"
import { useUserStore } from "@/features/auth"
import { PendingUsers, pendingCountKey } from "@/features/manager"
import { ManagerPageHeader } from "./manager-page-header"

export function RequestInboxPage() {
  const managerId = useUserStore((state) => state.user?.id ?? "")
  const pendingCount = useQueryClient().getQueryData<number>(
    pendingCountKey(managerId)
  )
  const { t } = useTranslation("common")
  const [params] = useSearchParams()
  const activation = params.get("category") === "activation"
  const type = formCategories.find((t) => t.key === params.get("category"))
  const title = type
    ? t(`manager.inbox.${type.key}`)
    : t(activation ? "manager.inbox.activation" : "manager.requests")
  return (
    <main className="site-page pt-0 sm:pt-0">
      <title>{title} | DiG Trần Vương</title>
      <ManagerPageHeader
        title={title}
        backTo={activation || type ? "/manager/requests" : "/manager"}
      />
      {type ? (
        <ApprovalList managerId={managerId} code={type.code} />
      ) : activation ? (
        <PendingUsers managerId={managerId} />
      ) : (
        <RequestInbox managerId={managerId} pendingCount={pendingCount} />
      )}
    </main>
  )
}
