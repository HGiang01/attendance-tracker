import { useTranslation } from "react-i18next"

// Opens a new tab so a half-filled signup form is not lost.
export function PrivacyLink() {
  const { t } = useTranslation("consent")
  return (
    <a
      href="/privacy"
      target="_blank"
      rel="noopener"
      className="font-semibold whitespace-nowrap underline underline-offset-4"
    >
      {t("details")}
    </a>
  )
}
