import { useTranslation } from "react-i18next"
import { useLocation } from "react-router"
import { SiteHeader } from "@/components/shared/site-header"
import { ForgotPasswordForm } from "@/features/auth"

export function ForgotPasswordPage() {
  const { t } = useTranslation("auth")
  const { state } = useLocation()
  return (
    <main className="site-page">
      <title>{`${t("reset.title")} | DiG Trần Vương`}</title>
      <SiteHeader />
      <ForgotPasswordForm defaultEmail={state?.email ?? ""} />
    </main>
  )
}
