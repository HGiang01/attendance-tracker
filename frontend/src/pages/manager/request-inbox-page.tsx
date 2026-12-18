import { useTranslation } from "react-i18next"
import { useSearchParams } from "react-router"
import { useUserStore } from "@/features/auth"
import { PendingUsers, RequestInbox } from "@/features/manager"
import { ManagerPageHeader } from "./manager-page-header"

export function RequestInboxPage() {
  const managerId = useUserStore((state) => state.user?.id ?? "")
  const { t } = useTranslation("common")
  const [params] = useSearchParams()
  const activation = params.get("category") === "activation"
  const title = t(activation ? "manager.inbox.activation" : "manager.requests")
  return (
    <main className="site-page mx-auto max-w-screen-2xl pt-0 sm:pt-0">
      <title>{title} | DiG Trần Vương</title>
      <ManagerPageHeader
        title={title}
        backTo={activation ? "/manager/requests" : "/manager"}
      />
      {activation ? (
        <PendingUsers managerId={managerId} />
      ) : (
        <RequestInbox managerId={managerId} />
      )}
    </main>
  )
}
