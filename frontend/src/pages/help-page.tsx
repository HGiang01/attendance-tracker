import {
  Copy,
  ExternalLink,
  Globe,
  Mail,
  MessageCircle,
  Phone,
  Video,
} from "lucide-react"
import { useTranslation } from "react-i18next"
import { SiteHeader } from "@/components/shared/site-header"
import { CompanyLogo } from "@/components/shared/company-logo"
import { Button } from "@/components/ui/button"
import { toast } from "@/components/ui/sonner"
import { cn } from "@/lib/utils"

const env = import.meta.env
const phone = env.VITE_COMPANY_HOTLINE
const email = env.VITE_COMPANY_EMAIL
const updated = env.VITE_APP_LASTEST_UPDATE?.replace(
  /^(\d{4})\/(\d{2})\/(\d{2})$/,
  "$3/$2/$1"
)

function Details({
  rows,
  version = false,
}: {
  rows: string[][]
  version?: boolean
}) {
  return (
    <dl className="flex flex-col gap-2.5 lg:flex-1 lg:justify-evenly lg:gap-4">
      {rows.map(([label, value]) => (
        <div key={label} className="flex justify-between gap-3">
          <dt className="shrink-0 text-muted-foreground">{label}</dt>
          <dd
            className={cn(
              "text-right font-medium wrap-anywhere",
              version && "font-mono text-sm font-semibold lg:text-base"
            )}
          >
            {value || "—"}
          </dd>
        </div>
      ))}
    </dl>
  )
}

export function HelpPage() {
  const { t } = useTranslation("help")
  const contacts = [
    {
      label: t("phone"),
      icon: Phone,
      value: phone,
      href: "tel:" + phone,
      display: phone?.replace(/^(\d{4})(\d{3})(\d{3})$/, "$1.$2.$3"),
    },
    {
      label: "Email",
      icon: Mail,
      value: email,
      href: "mailto:" + email,
      display: email,
    },
    { label: t("youtube"), icon: Video, href: env.VITE_COMPANY_YOUTUBE },
    { label: "Facebook", icon: MessageCircle, href: env.VITE_COMPANY_FACEBOOK },
    { label: t("website"), icon: Globe, href: env.VITE_COMPANY_WEBSITE },
  ]

  async function copyContact(value: string) {
    try {
      await navigator.clipboard.writeText(value)
      toast.success(t("copied"))
    } catch {
      toast.error(t("failed"))
    }
  }

  return (
    <main className="site-page">
      <title>{`${t("title")} | DiG Trần Vương`}</title>
      <SiteHeader />
      <h1 className="sr-only">{t("title")}</h1>
      <div className="grid w-full gap-6 text-xs sm:text-sm lg:flex-1 lg:grid-cols-2 lg:grid-rows-[1fr_auto] lg:text-base">
        <section className="flex min-w-0 flex-col">
          <h2 className="mb-1.5 text-muted-foreground lg:mb-3 lg:font-semibold lg:text-foreground">
            {t("company")}
          </h2>
          <div className="flex flex-1 flex-col justify-center border bg-card p-3.5 text-card-foreground lg:p-6">
            <div className="mb-2.5 flex items-center gap-3 border-b pb-2.5 lg:mb-5 lg:pb-5">
              <CompanyLogo className="size-11 -translate-y-1 lg:size-14" />
              <div>
                <p className="text-base font-bold">DiG Trần Vương</p>
                <p className="text-xs text-muted-foreground lg:text-sm">
                  CÔNG TY TNHH DIG TRẦN VƯƠNG
                </p>
              </div>
            </div>
            <Details
              rows={[
                [t("tax"), "0319765395"],
                [t("mission"), t("purpose")],
                [t("fields"), t("services")],
                [t("office"), t("address")],
              ]}
            />
          </div>
        </section>
        <section className="flex min-w-0 flex-col">
          <h2 className="mb-1.5 text-muted-foreground lg:mb-3 lg:font-semibold lg:text-foreground">
            {t("support")}
          </h2>
          <ul className="flex flex-1 flex-col divide-y border bg-card text-card-foreground">
            {contacts.map(({ label, icon: Icon, href, value, display }) => {
              const external =
                !href?.startsWith("tel:") && !href?.startsWith("mailto:")
              if (external ? !href : !value) return null
              return (
                <li
                  key={label}
                  className="flex flex-1 items-center gap-2 px-2.5 hover:bg-muted lg:px-6"
                >
                  <a
                    href={href}
                    target={external ? "_blank" : undefined}
                    rel={external ? "noopener noreferrer" : undefined}
                    className="flex min-h-[52px] min-w-0 flex-1 items-center gap-2 py-2 lg:min-h-18 lg:gap-3"
                  >
                    <span
                      className={cn(
                        "grid size-7 shrink-0 place-items-center border bg-muted lg:size-9",
                        Icon === Phone && "bg-primary text-primary-foreground"
                      )}
                    >
                      <Icon className="size-3.5 lg:size-4" />
                    </span>
                    <span className="min-w-0">
                      <span className="block font-semibold">{label}</span>
                      <span className="block truncate text-muted-foreground lg:text-sm">
                        {display ??
                          href.replace(/^https?:\/\//, "").replace(/\/$/, "")}
                      </span>
                    </span>
                    {external && (
                      <ExternalLink className="mr-1 ml-auto size-3.5 shrink-0 text-muted-foreground lg:size-4" />
                    )}
                  </a>
                  {value && (
                    <Button
                      variant="outline"
                      size="icon-sm"
                      className="lg:size-9"
                      aria-label={t("copy", { label })}
                      onClick={() => void copyContact(value)}
                    >
                      <Copy className="size-3.5 lg:size-4" />
                    </Button>
                  )}
                </li>
              )
            })}
          </ul>
        </section>
        <section className="lg:col-span-2">
          <h2 className="mb-1.5 text-muted-foreground lg:mb-3 lg:font-semibold lg:text-foreground">
            {t("app")}
          </h2>
          <div className="border bg-card p-3.5 text-card-foreground lg:p-6 lg:py-8 lg:[&>dl]:grid lg:[&>dl]:grid-cols-3 lg:[&>dl]:gap-10">
            <Details
              version
              rows={[
                [
                  t("version"),
                  env.VITE_APP_VERSION && "v" + env.VITE_APP_VERSION,
                ],
                [t("id"), env.VITE_APP_ID],
                [t("updated"), updated],
              ]}
            />
          </div>
        </section>
      </div>
    </main>
  )
}
