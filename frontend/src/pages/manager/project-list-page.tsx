import { ArrowLeft } from "lucide-react"
import { useTranslation } from "react-i18next"
import { Link } from "react-router"
import { SiteMenu } from "@/components/shared/site-menu"
import { Button } from "@/components/ui/button"
import { useUserStore } from "@/features/auth"
import { ProjectList } from "@/features/manager"

export function ProjectListPage() {
  const { t } = useTranslation("common")
  const user = useUserStore((state) => state.user)
  return (
    <main className="site-page mx-auto max-w-screen-2xl pt-0 sm:pt-0">
      <title>{t("manager.projects")} | DiG Trần Vương</title>
      <header className="sticky top-0 z-20 flex items-center gap-3 border-b bg-background py-3">
        <Button
          nativeButton={false}
          render={<Link to="/manager" />}
          variant="outline"
          size="icon"
          aria-label={t("back")}
        >
          <ArrowLeft />
        </Button>
        <h1 className="flex-1 text-lg font-bold sm:text-xl">
          {t("manager.projects")}
        </h1>
        <SiteMenu />
      </header>
      <ProjectList managerId={user?.role === "MANAGER" ? user.id : undefined} />
    </main>
  )
}
