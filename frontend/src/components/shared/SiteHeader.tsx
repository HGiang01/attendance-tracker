import { useTranslation } from "react-i18next"
import { LanguageMenu } from "./LanguageMenu"
import { Link } from "react-router"
import logo from "@/assets/logo-dig-tran-vuong.png"

export function SiteHeader() {
  const { t } = useTranslation("common")
  return (
    <header className="flex items-center justify-between gap-2 border-b pb-4">
      <Link to="/" className="flex items-center gap-2 sm:gap-3">
        <img
          src={logo}
          alt=""
          className="size-16 shrink-0 -translate-y-1.5 object-contain mix-blend-multiply sm:size-18 dark:mix-blend-screen dark:filter-[invert(1)_grayscale(1)_brightness(1.7)]"
        />
        <span>
          <span className="block text-lg font-bold tracking-tight sm:text-xl">
            DiG Trần Vương
          </span>
          <span className="block text-sm text-muted-foreground">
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
