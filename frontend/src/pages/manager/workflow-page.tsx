import { useTranslation } from "react-i18next"
import { WorkflowEditor } from "@/features/manager"
import { ManagerPageHeader } from "./manager-page-header"

export function WorkflowPage() {
  const { t } = useTranslation("common")
  const title = t("manager.workflows")
  return (
    <main className="site-page mx-auto max-w-7xl pt-0 pb-0 sm:pt-0 sm:pb-0">
      <title>{title} | DiG Trần Vương</title>
      <ManagerPageHeader title={title} />
      <WorkflowEditor />
    </main>
  )
}
