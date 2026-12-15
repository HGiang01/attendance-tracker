import { useTranslation } from "react-i18next"
import { SiteHeader } from "@/components/shared/site-header"
import { LoginForm } from "@/features/auth"

export function LoginPage() {
  const { t } = useTranslation("auth")
  return (
    <main className="mx-auto flex min-h-dvh w-full max-w-lg flex-col gap-3 px-3 py-3 sm:gap-5 sm:px-6 sm:py-5">
      <title>{`${t("login.title")} | DiG Trần Vương`}</title>
      <SiteHeader />
      <LoginForm />
    </main>
  )
}
