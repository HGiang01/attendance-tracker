import { useTranslation } from "react-i18next"
import { SiteHeader } from "@/components/shared/SiteHeader"
import { SignupForm } from "@/features/auth"

export function SignupPage() {
  const { t } = useTranslation("auth", { keyPrefix: "signup" })
  return (
    <main className="mx-auto flex min-h-svh w-full max-w-2xl flex-col justify-center gap-4 px-3 py-5 sm:px-6 sm:py-8">
      <title>{`${t("title")} | DiG Trần Vương`}</title>
      <SiteHeader />
      <h1 className="sr-only">{t("title")}</h1>
      <SignupForm />
    </main>
  )
}
