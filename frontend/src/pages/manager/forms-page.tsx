import { useTranslation } from "react-i18next"
import { useUserStore } from "@/features/auth"
import { FormCatalog } from "@/features/form"
import { ManagerPageHeader } from "./manager-page-header"

export function FormsPage() {
  const { t } = useTranslation("common")
  const user = useUserStore((state) => state.user)
  const title = t("manager.requestTypes")
  return (
    <main className="site-page pt-0 sm:pt-0">
      <title>{title} | DiG Trần Vương</title>
      <ManagerPageHeader title={title} />
      <FormCatalog
        key={user?.id}
        canEdit={user?.role === "MANAGER" && user.positionLevel === 2}
      />
    </main>
  )
}
