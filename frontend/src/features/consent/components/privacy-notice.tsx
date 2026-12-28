import { ShieldCheck } from "lucide-react"
import { useTranslation } from "react-i18next"
import { PrivacyLink } from "./privacy-link"

export function PrivacyNotice() {
  const { t } = useTranslation("consent")
  return (
    <section className="flex flex-wrap items-center justify-between gap-x-4 gap-y-2 border bg-card px-4 py-3 text-sm sm:px-6">
      <p className="flex items-center gap-2">
        <ShieldCheck
          aria-hidden
          className="size-5 shrink-0 text-sidebar-primary"
        />
        {t("account.agreed")}
      </p>
      <PrivacyLink />
    </section>
  )
}
