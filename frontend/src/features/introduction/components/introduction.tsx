import { useTranslation } from "react-i18next"
import { ArrowRight } from "lucide-react"
import { Link } from "react-router"
import { Button } from "@/components/ui/button"
import { CompanyLogo } from "@/components/shared/company-logo"
import { TerrainIllustration } from "./terrain-illustration"

export function Introduction() {
  const { t } = useTranslation("introduction")
  return (
    <main className="grid min-h-0 flex-1 grid-rows-[auto_minmax(0,1fr)] items-center justify-items-center gap-[3dvh] max-[500px]:gap-2 lg:grid-cols-2 lg:grid-rows-1 [@media(max-height:500px)]:grid-rows-1">
      <div className="flex max-w-xl flex-col items-start gap-[clamp(0.5rem,2.5dvh,1.25rem)]">
        <CompanyLogo className="size-[clamp(4rem,18dvh,10.5rem)]" />
        <h1 className="text-2xl leading-tight font-bold tracking-tight sm:text-3xl">
          {t("title")}
        </h1>
        <p className="text-sm leading-relaxed text-muted-foreground sm:text-base lg:text-lg [@media(max-height:500px)]:text-sm">
          {t("description")}
        </p>
        <Button
          render={<Link to="/login" />}
          nativeButton={false}
          size="lg"
          className="h-11 px-5"
        >
          {t("login")} <ArrowRight data-icon="inline-end" />
        </Button>
      </div>
      <TerrainIllustration />
    </main>
  )
}
