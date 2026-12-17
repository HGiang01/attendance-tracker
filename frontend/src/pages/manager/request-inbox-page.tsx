import { useTranslation } from "react-i18next"
import { RequestInbox } from "@/features/manager"
import { ManagerPageHeader } from "./manager-page-header"

export function RequestInboxPage() {
  const { t } = useTranslation("common")
  return (
    <main className="site-page mx-auto max-w-screen-2xl pt-0 sm:pt-0">
      <title>{t("manager.requests")} | DiG Trần Vương</title>
      <ManagerPageHeader title={t("manager.requests")} />
      <RequestInbox />
    </main>
  )
}
