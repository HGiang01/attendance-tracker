import type { ReactNode } from "react"
import { useTranslation } from "react-i18next"
import { LanguageMenu } from "./language-menu"
import { Link } from "react-router"
import { cn } from "@/lib/utils"
import { HistoryNavigation } from "./history-navigation"
import logo from "@/assets/logo-dig-tran-vuong.png"

type SiteHeaderProps = {
  subtitle?: string
  actions?: ReactNode
}

export function SiteHeader({ subtitle, actions }: SiteHeaderProps) {
  const { t } = useTranslation("common")

  return (
    <header className="flex items-center gap-2 border-b pb-2">
      {!actions && <HistoryNavigation />}
      <Link
        to={actions ? "." : "/"}
        aria-label="DiG Trần Vương"
        className={cn("mr-auto flex items-center gap-1", !actions && "ml-auto")}
      >
        <img
          src={logo}
          alt=""
          className="size-9 shrink-0 -translate-y-1 object-contain mix-blend-multiply max-[370px]:hidden sm:size-11 dark:mix-blend-screen dark:filter-[invert(1)_grayscale(1)_brightness(1.7)]"
        />
        <span>
          <span className="block text-sm font-bold tracking-tight sm:text-base">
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
      {!actions && (
        <span className="mr-2 ml-auto hidden font-mono text-xs text-muted-foreground sm:inline">
          v{import.meta.env.VITE_APP_VERSION}
        </span>
      )}
      <LanguageMenu />
      {actions}
    </header>
  )
}
