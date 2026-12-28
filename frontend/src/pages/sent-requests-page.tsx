import { useTranslation } from "react-i18next"
import { Navigate } from "react-router"
import { SiteHeader } from "@/components/shared/site-header"
import { useUserStore } from "@/features/auth"
import { SentRequestList } from "@/features/request"

export function SentRequestsPage() {
  const user = useUserStore((state) => state.user)
  const { t } = useTranslation("common")
  if (!user || user.positionLevel === 2) return <Navigate to="/" replace />
  return (
    <main className="site-page">
      <title>{`${t("submission.sent.title")} | DiG Trần Vương`}</title>
      <SiteHeader subtitle={t("submission.section")} />
      <section className="employee-content grid gap-4">
        <h1 className="text-2xl font-bold tracking-tight">
          {t("submission.sent.title")}
        </h1>
        <SentRequestList userId={user.id} />
      </section>
    </main>
  )
}
