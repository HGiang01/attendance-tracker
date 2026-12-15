import { useTranslation } from "react-i18next"
import { SiteHeader } from "@/components/shared/site-header"
import { SignupForm } from "@/features/auth"

export function SignupPage() {
  const { t } = useTranslation("auth", { keyPrefix: "signup" })
  return (
    <main className="mx-auto flex min-h-dvh w-full max-w-2xl flex-col gap-3 px-3 py-3 sm:gap-5 sm:px-6 sm:py-5">
      <title>{`${t("title")} | DiG Trần Vương`}</title>
      <SiteHeader />
      <SignupForm />
    </main>
  )
}
