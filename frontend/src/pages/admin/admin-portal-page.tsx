import {
  BriefcaseBusiness,
  HardDrive,
  ScrollText,
  Settings,
  Trash2,
  UsersRound,
} from "lucide-react"
import { useTranslation } from "react-i18next"
import { useNavigate } from "react-router"
import { SiteHeader } from "@/components/shared/site-header"
import { Button } from "@/components/ui/button"

const tools = [
  { key: "users", icon: UsersRound },
  { key: "positions", icon: BriefcaseBusiness },
  { key: "settings", icon: Settings },
  { key: "storage", icon: HardDrive },
  { key: "deletion", icon: Trash2 },
  { key: "audit", icon: ScrollText },
] as const

export function AdminPortalPage() {
  const navigate = useNavigate()
  const { t } = useTranslation("admin")
  return (
    <main className="site-page">
      <title>{`${t("title")} | DiG Trần Vương`}</title>
      <SiteHeader subtitle={t("title")} />
      <section
        aria-label={t("title")}
        className="grid flex-1 auto-rows-fr grid-cols-2 gap-3 sm:gap-5 lg:grid-cols-3"
      >
        {tools.map(({ key, icon: Icon }) => (
          <Button
            key={key}
            variant="outline"
            className="h-auto min-h-36 flex-col gap-3 rounded-none bg-card p-4 whitespace-normal hover:border-primary sm:gap-4 dark:bg-card"
            onClick={() => navigate("/admin/" + key)}
          >
            <span className="grid size-11 shrink-0 place-items-center bg-primary text-primary-foreground sm:size-14">
              <Icon aria-hidden className="size-5 sm:size-7" />
            </span>
            <span className="w-full text-center text-sm leading-5 font-semibold text-balance min-[400px]:text-base sm:text-lg">
              {t(`${key}.title`)}
            </span>
            <span className="max-w-72 text-center text-xs leading-5 font-normal text-balance text-muted-foreground sm:text-sm">
              {t(`${key}.summary`)}
            </span>
          </Button>
        ))}
      </section>
    </main>
  )
}
