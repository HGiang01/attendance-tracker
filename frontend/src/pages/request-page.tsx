import { useForms } from "@/features/form"
import { Navigate } from "react-router"
import { useTranslation } from "react-i18next"
import { SiteHeader } from "@/components/shared/site-header"
import { useUserStore, useSignupOptions } from "@/features/auth"
import { RequestForm } from "@/features/request"

export function RequestPage() {
  const user = useUserStore((state) => state.user)
  const forms = useForms(user?.positionLevel !== 2)
  const projects = useSignupOptions().data?.projects
  const { t } = useTranslation("common")
  if (!user || user.positionLevel === 2) return <Navigate to="/" replace />
  return (
    <main className="site-page">
      <SiteHeader subtitle={t("submission.section")} />
      <section className="employee-content">
        <RequestForm
          key={user.id}
          forms={forms.data ?? []}
          loading={forms.isPending}
          loadFailed={forms.isError}
          projectId={user.projectId}
          canTravel={user.role === "EMPLOYEE"}
          projects={projects ?? []}
        />
      </section>
    </main>
  )
}
