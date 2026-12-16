import { useTranslation } from "react-i18next"
import { SiteHeader } from "@/components/shared/site-header"
import { LoginForm } from "@/features/auth"

export function LoginPage() {
  const { t } = useTranslation("auth")
  return (
    <main className="site-page">
      <title>{`${t("login.title")} | DiG Trần Vương`}</title>
      <SiteHeader />
      <LoginForm />
    </main>
  )
}
