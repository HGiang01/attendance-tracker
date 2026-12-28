import { useTranslation } from "react-i18next"
import { SiteHeader } from "@/components/shared/site-header"
import { SignupForm } from "@/features/auth"
import { SignupConsent } from "@/features/consent"

export function SignupPage() {
  const { t } = useTranslation("auth", { keyPrefix: "signup" })
  return (
    <main className="site-page">
      <title>{`${t("title")} | DiG Trần Vương`}</title>
      <SiteHeader />
      <SignupForm consent={<SignupConsent />} />
    </main>
  )
}
