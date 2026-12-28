import { useTranslation } from "react-i18next"
import { SiteHeader } from "@/components/shared/site-header"

const phone = import.meta.env.VITE_COMPANY_HOTLINE
const email = import.meta.env.VITE_COMPANY_EMAIL
const rows = ["account", "location", "photo"] as const
const columns = ["purpose", "viewers", "retention"] as const
const cell = "p-3 text-left align-top max-sm:block max-sm:px-4 max-sm:py-1.5"
const linkStyle = "font-semibold underline underline-offset-4"

export function PrivacyPage() {
  const { t } = useTranslation("consent", { keyPrefix: "privacy" })
  return (
    <main className="site-page">
      <title>{`${t("title")} | DiG Trần Vương`}</title>
      <SiteHeader />
      <div className="employee-content grid gap-5 text-sm leading-relaxed sm:text-base">
        <h1 className="text-xl font-bold sm:text-2xl">{t("title")}</h1>
        <table className="w-full border bg-card text-card-foreground max-sm:block">
          <thead className="border-b max-sm:sr-only">
            <tr>
              <th scope="col" className={cell}>
                {t("data")}
              </th>
              {columns.map((column) => (
                <th key={column} scope="col" className={cell}>
                  {t(column)}
                </th>
              ))}
            </tr>
          </thead>
          <tbody className="divide-y max-sm:block">
            {rows.map((row) => (
              <tr key={row} className="max-sm:block max-sm:py-3">
                <th scope="row" className={cell}>
                  {t(`${row}.data`)}
                </th>
                {columns.map((column) => (
                  <td key={column} className={cell}>
                    <span className="block text-xs text-muted-foreground sm:hidden">
                      {t(column)}
                    </span>
                    {t(`${row}.${column}`)}
                  </td>
                ))}
              </tr>
            ))}
          </tbody>
          <tfoot className="border-t max-sm:block">
            <tr className="max-sm:block max-sm:py-3">
              <th scope="row" className={cell}>
                {t("contact")}
              </th>
              <td colSpan={3} className={cell}>
                <span className="flex flex-wrap gap-x-5 gap-y-1">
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
                </span>
              </td>
            </tr>
          </tfoot>
        </table>
        {(["withdraw", "storage"] as const).map((section) => (
          <section key={section} className="grid gap-1">
            <h2 className="font-semibold">{t(`${section}Title`)}</h2>
            <p>{t(`${section}Text`)}</p>
          </section>
        ))}
      </div>
    </main>
  )
}
