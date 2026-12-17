import { useTranslation } from "react-i18next"
import { SiteMenu } from "./site-menu"
import { Link } from "react-router"
import { cn } from "@/lib/utils"
import { HistoryNavigation } from "./history-navigation"
import { CompanyLogo } from "./company-logo"

type SiteHeaderProps = {
  subtitle?: string
}

export function SiteHeader({ subtitle }: SiteHeaderProps) {
  const { t } = useTranslation("common")

  return (
    <header className="sticky top-0 z-20 grid grid-cols-[1fr_auto_1fr] items-center gap-1 border-b bg-background py-2 [&>button]:justify-self-end">
      {!subtitle && <HistoryNavigation />}
      <Link
        to={subtitle ? "." : "/"}
        aria-label="DiG Trần Vương"
        className="col-start-2 flex items-center gap-1"
      >
        <CompanyLogo className="size-9 -translate-y-1 max-[359px]:hidden sm:size-11" />
        <span>
          <span className="block text-sm font-bold tracking-tight max-[359px]:text-xs sm:text-base">
            DiG Trần Vương
          </span>
          <span
            className={cn(
              "block text-xs text-muted-foreground",
              !subtitle && "hidden sm:block"
            )}
          >
            {subtitle ?? t("attendance")}
          </span>
        </span>
      </Link>
      <SiteMenu />
    </header>
  )
}
