import { Camera, Cookie, MapPin, Phone, UserRound } from "lucide-react"
import { useTranslation } from "react-i18next"
import { SiteHeader } from "@/components/shared/site-header"
import { SurveyIllustration } from "@/features/consent"

const phone = import.meta.env.VITE_COMPANY_HOTLINE
const email = import.meta.env.VITE_COMPANY_EMAIL
const groups = [
  ["account", UserRound],
  ["location", MapPin],
  ["photo", Camera],
] as const
const details = ["data", "purpose", "viewers", "retention"] as const
const card = "min-w-0 border bg-card px-4 text-card-foreground sm:px-5"
const heading = "flex items-center gap-2 border-b py-3 font-semibold"
const icon = "size-5 shrink-0 text-sidebar-primary"
const linkStyle = "font-medium underline-offset-4 hover:underline"

export function PrivacyPage() {
  const { t } = useTranslation("consent", { keyPrefix: "privacy" })
  return (
    <main className="site-page">
      <title>{`${t("title")} | DiG Trần Vương`}</title>
      <SiteHeader />
      <div className="employee-content grid gap-4 text-sm sm:grid-cols-2 lg:grid-cols-3">
        <header className="flex min-w-0 flex-col justify-between gap-4 py-2">
          <div className="grid gap-2">
            <h1 className="text-2xl font-bold">{t("title")}</h1>
            <p className="text-pretty text-muted-foreground sm:text-base">
              {t("intro")}
            </p>
          </div>
          <SurveyIllustration className="w-full max-w-96" />
        </header>
        {groups.map(([group, Icon]) => (
          <section key={group} className={card}>
            <h2 className={heading}>
              <Icon aria-hidden className={icon} />
              {t(`${group}.title`)}
            </h2>
            <dl className="grid gap-2.5 py-3">
              {details.map((detail) => (
                <div key={detail}>
                  <dt className="text-xs text-muted-foreground">{t(detail)}</dt>
                  <dd>{t(`${group}.${detail}`)}</dd>
                </div>
              ))}
            </dl>
          </section>
        ))}
        <section className={card}>
          <h2 className={heading}>
            <Cookie aria-hidden className={icon} />
            {t("storageTitle")}
          </h2>
          <p className="py-3">{t("storageText")}</p>
        </section>
        {(phone || email) && (
          <section className={card}>
            <h2 className={heading}>
              <Phone aria-hidden className={icon} />
              {t("contact")}
            </h2>
            <p className="grid justify-items-start gap-1 py-3 wrap-anywhere">
              {phone && (
                <a href={"tel:" + phone} className={linkStyle}>
                  {phone}
                </a>
              )}
              {email && (
                <a href={"mailto:" + email} className={linkStyle}>
                  {email}
                </a>
              )}
            </p>
          </section>
        )}
      </div>
    </main>
  )
}
