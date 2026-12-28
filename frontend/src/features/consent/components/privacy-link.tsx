import { ArrowRight } from "lucide-react"
import { useTranslation } from "react-i18next"

// Opens a new tab so a half-filled signup form is not lost.
export function PrivacyLink() {
  const { t } = useTranslation("consent")
  return (
    <a
      href="/privacy"
      target="_blank"
      rel="noopener"
      className="inline-flex items-center gap-1 text-xs font-medium text-sidebar-primary underline-offset-4 hover:underline"
    >
      {t("details")}
      <ArrowRight aria-hidden className="size-3.5" />
    </a>
  )
}
