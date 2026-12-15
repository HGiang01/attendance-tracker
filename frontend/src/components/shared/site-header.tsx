import { useTranslation } from "react-i18next"
import { LanguageMenu } from "./language-menu"
import { Link } from "react-router"
import { HistoryNavigation } from "./history-navigation"
import logo from "@/assets/logo-dig-tran-vuong.png"

export function SiteHeader() {
  const { t } = useTranslation("common")

  return (
    <header className="flex items-center gap-2 border-b pb-2">
      <HistoryNavigation />
      <Link
        to="/"
        aria-label="DiG Trần Vương"
        className="mx-auto flex items-center gap-1"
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
          <span className="hidden text-xs text-muted-foreground sm:block">
            {t("attendance")}
          </span>
        </span>
      </Link>
      <span className="mr-2 ml-auto hidden font-mono text-xs text-muted-foreground sm:inline">
        v{import.meta.env.VITE_APP_VERSION}
      </span>
      <LanguageMenu />
    </header>
  )
}
