import { useForms } from "@/features/form"
import { Navigate, useSearchParams } from "react-router"
import { useUserStore } from "@/features/auth"
import { useTranslation } from "react-i18next"
import { WorkflowEditor } from "@/features/workflow"
import { ManagerPageHeader } from "./manager-page-header"

export function WorkflowPage() {
  const { t } = useTranslation("common")
  const [params] = useSearchParams()
  const level = useUserStore((state) => state.user?.positionLevel)
  const forms = useForms(level === 2)
  if (level !== 2) return <Navigate to="/manager" replace />
  const title = t("manager.workflows")
  return (
    <main className="site-page pt-0 pb-0 sm:pt-0 sm:pb-0">
      <title>{title} | DiG Trần Vương</title>
      <ManagerPageHeader title={title} />
      <WorkflowEditor
        initialFormId={params.get("formId")}
        forms={forms.data ?? []}
        loadFailed={forms.isError}
      />
    </main>
  )
}
