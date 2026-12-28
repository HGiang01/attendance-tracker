import { useTranslation } from "react-i18next"
import { useLocation, useParams } from "react-router"
import { useUserStore } from "@/features/auth"
import { ApprovalDetail } from "@/features/request"
import { ManagerPageHeader } from "./manager-page-header"

export function RequestDetailPage() {
  const managerId = useUserStore((state) => state.user?.id ?? "")
  const { id } = useParams()
  const { state } = useLocation()
  const { t } = useTranslation("common")
  const title = t("manager.inbox.detailTitle")
  const backTo = state?.from ?? "/manager"
  return (
    <main className="site-page pt-0 sm:pt-0">
      <title>{`${title} | DiG Trần Vương`}</title>
      <ManagerPageHeader title={title} backTo={backTo} />
      <section className="employee-content">
        <ApprovalDetail managerId={managerId} requestId={id} backTo={backTo} />
      </section>
    </main>
  )
}
