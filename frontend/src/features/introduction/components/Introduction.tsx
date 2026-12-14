import { useTranslation } from "react-i18next"
import { ArrowRight } from "lucide-react"
import { Link } from "react-router"
import { Button } from "@/components/ui/button"
import { TerrainIllustration } from "./TerrainIllustration"

export function Introduction() {
  const { t } = useTranslation("introduction")
  return (
    <main className="grid flex-1 content-center items-center gap-8 py-10 lg:grid-cols-2">
      <div className="flex max-w-xl flex-col items-start gap-5">
        <h1 className="text-4xl font-bold tracking-tight sm:text-6xl">
          DiG Trần Vương
        </h1>
        <p className="text-base leading-relaxed text-muted-foreground sm:text-lg">
          {t("description")}
        </p>
        <Button
          render={<Link to="/signup" />}
          nativeButton={false}
          size="lg"
          className="mt-2 h-11 px-5"
        >
          {t("createAccount")} <ArrowRight data-icon="inline-end" />
        </Button>
      </div>
      <TerrainIllustration />
    </main>
  )
}
