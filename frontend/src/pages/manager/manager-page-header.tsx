import { ArrowLeft } from "lucide-react"
import { useTranslation } from "react-i18next"
import { Link } from "react-router"
import { SiteMenu } from "@/components/shared/site-menu"
import { Button } from "@/components/ui/button"

export function ManagerPageHeader({
  title,
  backTo = "/manager",
}: {
  title: string
  backTo?: string
}) {
  const { t } = useTranslation("common")
  return (
    <header className="sticky top-0 z-20 flex items-center gap-3 border-b bg-background py-3">
      <Button
        nativeButton={false}
        render={<Link to={backTo} />}
        variant="outline"
        size="icon"
        aria-label={t("back")}
      >
        <ArrowLeft />
      </Button>
      <h1 className="flex-1 text-lg font-bold sm:text-xl">{title}</h1>
      <SiteMenu />
    </header>
  )
}
