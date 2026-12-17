import { useTranslation } from "react-i18next"
import { useUserStore } from "@/features/auth"
import { ProjectList } from "@/features/manager"
import { ManagerPageHeader } from "./manager-page-header"

export function ProjectListPage() {
  const { t } = useTranslation("common")
  const user = useUserStore((state) => state.user)
  return (
    <main className="site-page mx-auto max-w-screen-2xl pt-0 sm:pt-0">
      <title>{t("manager.projects")} | DiG Trần Vương</title>
      <ManagerPageHeader title={t("manager.projects")} />
      <ProjectList managerId={user?.role === "MANAGER" ? user.id : undefined} />
    </main>
  )
}
