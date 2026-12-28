import { useTranslation } from "react-i18next"
import { consentVersions } from "../api/consents"
import { PrivacyLink } from "./privacy-link"

export function SignupConsent() {
  const { t } = useTranslation("consent")
  return (
    <div className="flex items-start gap-3 text-sm leading-relaxed">
      <input
        type="checkbox"
        id="consent_version"
        name="consent_version"
        value={consentVersions.ACCOUNT}
        required
        className="mt-0.5 size-5 shrink-0 accent-primary"
      />
      <p>
        <label htmlFor="consent_version">{t("account.text")}</label>{" "}
        <PrivacyLink />
      </p>
    </div>
  )
}
